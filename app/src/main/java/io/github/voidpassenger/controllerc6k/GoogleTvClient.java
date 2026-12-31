package io.github.voidpassenger.controllerc6k;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.io.Closeable;
import java.io.IOException;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.Date;
import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509ExtendedKeyManager;
import javax.net.ssl.X509TrustManager;
import javax.security.auth.x500.X500Principal;

/** One pairing or control connection. Only a successful code exchange authorizes a TV key. */
final class GoogleTvClient implements Closeable, TvSession.Transport {
    private static final String ALIAS = "C6K.GoogleTV";
    private final Socket transport = new Socket();
    private volatile SSLSocket tls;
    private TvProtocol protocol;
    private RSAPublicKey phone, tv;
    private volatile boolean closed;
    static final class TvChanged extends CertificateException {}

    static InetAddress address(String ip) {
        if (ip == null || !ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return null;
        String[] parts = ip.split("\\.");
        byte[] octets = new byte[4];
        for (int i = 0; i < 4; i++) {
            int part = Integer.parseInt(parts[i]);
            if (part > 255 || !Integer.toString(part).equals(parts[i])) return null;
            octets[i] = (byte)part;
        }
        try {
            InetAddress host = InetAddress.getByAddress(octets);
            return (host.isSiteLocalAddress() || host.isLinkLocalAddress()) ? host : null;
        } catch (IOException invalid) { return null; }
    }

    private static synchronized ClientKey identity() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (!store.containsAlias(ALIAS)) {
            KeyPairGenerator rsa = KeyPairGenerator.getInstance("RSA", "AndroidKeyStore");
            rsa.initialize(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                .setCertificateSubject(new X500Principal("CN=" + TvProtocol.CLIENT))
                .setCertificateSerialNumber(BigInteger.ONE)
                .setCertificateNotBefore(new Date(System.currentTimeMillis() - 86400000L))
                .setCertificateNotAfter(new Date(System.currentTimeMillis() + 315576000000L))
                .setKeySize(2048)
                .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256,
                    KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                // Conscrypt encodes the TLS client signature before calling Android Keystore.
                // The key stays signing-only. The app never processes raw TLS signatures.
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1, KeyProperties.SIGNATURE_PADDING_RSA_PSS)
                .build());
            rsa.generateKeyPair();
        }
        return new ClientKey((PrivateKey)store.getKey(ALIAS, null), (X509Certificate)store.getCertificate(ALIAS));
    }

    private static final class ClientKey extends X509ExtendedKeyManager {
        final PrivateKey key;
        final X509Certificate cert;
        ClientKey(PrivateKey key, X509Certificate cert) { this.key = key; this.cert = cert; }
        @Override public String chooseClientAlias(String[] types, Principal[] authorities, Socket socket) { return ALIAS; }
        @Override public String[] getClientAliases(String type, Principal[] issuers) { return new String[]{ALIAS}; }
        @Override public PrivateKey getPrivateKey(String alias) { return ALIAS.equals(alias) ? key : null; }
        @Override public X509Certificate[] getCertificateChain(String alias) {
            return ALIAS.equals(alias) ? new X509Certificate[]{cert} : null;
        }
        @Override public String[] getServerAliases(String type, Principal[] issuers) { return null; }
        @Override public String chooseServerAlias(String type, Principal[] issuers, Socket socket) { return null; }
    }

    // Android TV Remote Service uses a self-signed certificate. POLO authenticates
    // the first connection using the on-screen code. Require its key on port 6466.
    private static final class TvTrust implements X509TrustManager {
        private final String expected;
        TvTrust(String expected) { this.expected = expected; }
        @Override public void checkServerTrusted(X509Certificate[] chain, String type) throws CertificateException {
            if (chain == null || chain.length == 0 || !(chain[0].getPublicKey() instanceof RSAPublicKey key))
                throw new CertificateException();
            if (expected != null && !expected.equals(pin(key))) throw new TvChanged();
        }
        @Override public void checkClientTrusted(X509Certificate[] chain, String type) throws CertificateException {
            throw new CertificateException();
        }
        @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
    }

    private static String pin(RSAPublicKey key) {
        try {
            return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(key.getEncoded()));
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private void connect(String ip, int port, String expected) throws Exception {
        InetAddress address = address(ip);
        if (address == null || closed || (port == TvProtocol.CONTROL && (expected == null || expected.isEmpty())))
            throw new IOException();
        ClientKey key = identity();
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(new KeyManager[]{key}, new TrustManager[]{new TvTrust(expected)}, null);
        transport.connect(new InetSocketAddress(address, port), expected == null ? 4000 : 2100);
        transport.setTcpNoDelay(true);
        tls = (SSLSocket)context.getSocketFactory().createSocket(transport, ip, port, true);
        tls.setSoTimeout(7000);
        tls.startHandshake();
        phone = (RSAPublicKey)key.cert.getPublicKey();
        tv = (RSAPublicKey)tls.getSession().getPeerCertificates()[0].getPublicKey();
        if (expected != null && !pin(tv).equals(expected)) throw new TvChanged();
        protocol = new TvProtocol(tls.getInputStream(), tls.getOutputStream());
    }

    void request(String ip) throws Exception {
        connect(ip, TvProtocol.PAIR, null);
        protocol.requestCode();
    }

    String confirm(String code) throws Exception {
        protocol.confirm(phone, tv, code);
        return pin(tv);
    }

    @Override public void open(String ip, String expected) throws Exception {
        connect(ip, TvProtocol.CONTROL, expected);
        protocol.start();
        tls.setSoTimeout(25000);
    }

    @Override public void command(String link) throws IOException { protocol.command(link); }
    @Override public boolean closed() { return closed; }

    @Override public void listen() {
        try {
            while (!closed) protocol.handle();
        } catch (IOException disconnected) {
            // A sleeping TV drops idle connections. The next tap opens a new one.
        } finally { close(); }
    }

    // Abort pending reads right away. TLS shutdown may write a close alert, so
    // never run it from a sheet dismissal or the activity lifecycle thread.
    @Override public void cancel() {
        closed = true;
        new Thread(this::close, "C6K TV shutdown").start();
    }

    @Override public synchronized void close() {
        closed = true;
        try { transport.close(); } catch (IOException ignored) {}
        try { if (tls != null) tls.close(); } catch (IOException ignored) {}
    }
}
