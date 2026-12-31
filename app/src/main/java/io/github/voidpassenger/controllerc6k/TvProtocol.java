package io.github.voidpassenger.controllerc6k;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;

/** Android TV Remote v2. Length-delimited protobuf messages on an authenticated TLS stream. */
final class TvProtocol {
    static final String CLIENT = "C6K Controller";
    static final int PAIR = 6467, CONTROL = 6466;
    private static final int MAX_PACKET = 256 * 1024;
    private static final int KEY = 2, APP_LINK = 512;
    // Match androidtvremote2's default capabilities. Voice capture stays on the television.
    private static final int FEATURES = 1 | KEY | 4 | 32 | 64 | APP_LINK;
    private final InputStream in;
    private final OutputStream out;
    private volatile int features;
    private volatile boolean configured, active, ready;

    TvProtocol(InputStream in, OutputStream out) {
        this.in = in;
        this.out = out;
    }

    static String link(Remote.App app) {
        if (app == null) return null;
        if (app.key() != null) {
            switch (app.key()) {
                case YOUTUBE: return "https://www.youtube.com";
                case NETFLIX: return "netflix://";
                case DISNEY: return "https://www.disneyplus.com";
                case PRIME: return "https://app.primevideo.com";
                default: break;
            }
        }
        return switch (app.id()) {
            case "com.plexapp.android" -> "plex://";
            case "tv.twitch.android.app", "tv.twitch.android.viewer" -> "twitch://home";
            default -> null;
        };
    }

    static final class Rejected extends IOException {}
    static final class WrongCode extends IOException {}
    static final class Unsupported extends IOException {}

    void requestCode() throws IOException {
        Msg encoding = new Msg().number(1, 3).number(2, 6);
        pair(10, new Msg().text(1, "atvremote").text(2, CLIENT), 11);
        pair(20, new Msg().message(1, encoding).number(3, 1), 20);
        pair(30, new Msg().message(1, encoding).number(2, 1), 31);
    }

    private void pair(int field, Msg payload, int expect) throws IOException {
        send(new Msg().number(1, 2).number(2, 200).message(field, payload));
        Msg reply = receive();
        if (reply.value(1) != 2 || reply.value(2) != 200 || !reply.has(expect)) throw new Rejected();
    }

    // Standard POLO proof for the code entered by the user. Never store the code.
    void confirm(RSAPublicKey phone, RSAPublicKey tv, String code) throws Exception {
        if (!code.matches("[0-9A-Fa-f]{6}")) throw new WrongCode();
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (RSAPublicKey key : new RSAPublicKey[]{phone, tv}) {
            unsigned(digest, key.getModulus());
            unsigned(digest, key.getPublicExponent());
        }
        digest.update((byte) Integer.parseInt(code.substring(2, 4), 16));
        digest.update((byte) Integer.parseInt(code.substring(4), 16));
        byte[] proof = digest.digest();
        if ((proof[0] & 255) != Integer.parseInt(code.substring(0, 2), 16)) throw new WrongCode();
        pair(40, new Msg().bytes(1, proof), 41);
    }

    private static void unsigned(MessageDigest hash, BigInteger number) {
        byte[] bytes = number.toByteArray();
        int offset = bytes[0] == 0 ? 1 : 0;
        hash.update(bytes, offset, bytes.length - offset);
    }

    void start() throws IOException {
        for (int i = 0; i < 64 && !(ready && configured && active); i++) handle();
        if (!ready || !configured || !active) throw new IOException("TV not ready");
    }

    void handle() throws IOException {
        Msg message = receive();
        if (message.has(3)) throw new Rejected();
        if (message.has(1)) {
            features = message.child(1).value(1) & FEATURES;
            Msg info = new Msg().text(1, CLIENT).number(3, 1).text(4, "1")
                .text(5, "atvremote").text(6, "1.0.0");
            send(new Msg().message(1, new Msg().number(1, features).message(2, info)));
            configured = true;
        }
        if (message.has(2)) {
            send(new Msg().message(2, new Msg().number(1, features)));
            active = true;
        }
        if (message.has(8)) send(new Msg().message(9, new Msg().number(1, message.child(8).value(1))));
        if (message.has(40)) ready = true;
    }

    void command(String appLink) throws IOException {
        if (!(ready && configured && active)) throw new IOException();
        if (appLink == null) {
            if ((features & KEY) == 0) throw new Unsupported();
            // Option 2 in testar_assistente.py: KEYCODE_SEARCH (84), SHORT (3).
            send(new Msg().message(10, new Msg().number(1, 84).number(2, 3)));
        } else {
            if ((features & APP_LINK) == 0) throw new Unsupported();
            send(new Msg().message(90, new Msg().text(1, appLink)));
        }
    }

    private synchronized void send(Msg msg) throws IOException {
        byte[] body = msg.data.toByteArray();
        // Keep the length and payload together for receivers that expect one TLS write.
        ByteArrayOutputStream frame = new ByteArrayOutputStream(body.length + 5);
        Msg.varint(frame, body.length);
        frame.write(body);
        frame.writeTo(out);
        out.flush();
    }

    private Msg receive() throws IOException {
        int length = Msg.varint(in);
        if (length < 1 || length > MAX_PACKET) throw new IOException("Invalid TV frame");
        byte[] data = new byte[length];
        new java.io.DataInputStream(in).readFully(data);
        return new Msg(data);
    }

    /** Only the fields used by pairing and control are decoded. Skip unknown fields. */
    private static final class Msg {
        final ByteArrayOutputStream data = new ByteArrayOutputStream();
        private final byte[] buffer;
        Msg() { buffer = null; }
        Msg(byte[] buffer) { this.buffer = buffer; }

        private static void varint(OutputStream out, int value) throws IOException {
            while ((value & ~127) != 0) {
                out.write((value & 127) | 128);
                value >>>= 7;
            }
            out.write(value);
        }
        private static int varint(InputStream input) throws IOException {
            int value = 0;
            for (int shift = 0; shift < 35; shift += 7) {
                int b = input.read();
                if (b < 0) throw new EOFException();
                if (shift == 28 && b > 15) throw new IOException("Invalid varint");
                value |= (b & 127) << shift;
                if (b < 128) return value;
            }
            throw new IOException("Invalid varint");
        }
        Msg number(int id, int value) throws IOException {
            varint(data, id << 3);
            varint(data, value);
            return this;
        }
        Msg text(int id, String value) throws IOException { return bytes(id, value.getBytes(StandardCharsets.UTF_8)); }
        Msg message(int id, Msg value) throws IOException { return bytes(id, value.data.toByteArray()); }
        Msg bytes(int id, byte[] value) throws IOException {
            varint(data, (id << 3) | 2);
            varint(data, value.length);
            data.write(value);
            return this;
        }
        boolean has(int id) throws IOException { return find(id, false) != null; }
        int value(int id) throws IOException {
            byte[] field = find(id, true);
            return field == null ? 0 : varint(new java.io.ByteArrayInputStream(field));
        }
        Msg child(int id) throws IOException {
            byte[] field = find(id, false);
            if (field == null) throw new IOException();
            return new Msg(field);
        }
        private byte[] find(int id, boolean numeric) throws IOException {
            java.io.ByteArrayInputStream stream = new java.io.ByteArrayInputStream(buffer);
            while (stream.available() > 0) {
                int tag = varint(stream), kind = tag & 7;
                if ((tag >>> 3) == 0) throw new IOException();
                int start = buffer.length - stream.available();
                if (kind == 0) varint(stream);
                else {
                    int length = switch (kind) {
                        case 1 -> 8;
                        case 2 -> varint(stream);
                        case 5 -> 4;
                        default -> throw new IOException();
                    };
                    start = buffer.length - stream.available();
                    if (length < 0 || stream.skip(length) != length) throw new IOException();
                }
                if ((tag >>> 3) == id) {
                    if (kind != (numeric ? 0 : 2)) throw new IOException();
                    return Arrays.copyOfRange(buffer, start, buffer.length - stream.available());
                }
            }
            return null;
        }
    }
}
