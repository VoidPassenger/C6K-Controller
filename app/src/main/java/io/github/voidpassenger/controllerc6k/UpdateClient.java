package io.github.voidpassenger.controllerc6k;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.net.ssl.HttpsURLConnection;

final class UpdateClient {
    static final int MAX_BYTES = 64 * 1024 * 1024;
    static final class SignatureMismatch extends IOException {}
    static final class NoRelease extends IOException {}

    private UpdateClient() {}

    static ReleaseInfo latest(String installed) throws Exception {
        JSONObject release = new JSONObject(text(ReleaseInfo.API, 1024 * 1024));
        if (release.getBoolean("draft") || release.getBoolean("prerelease")) throw new NoRelease();
        String tag = release.getString("tag_name");
        if (!tag.startsWith("v")) throw new IOException();
        String version = tag.substring(1);
        if (!ReleaseInfo.newer(version, installed)) {
            if (ReleaseInfo.newer(installed, version) || version.equals(installed)) return null;
            throw new IOException();
        }
        String filename = ReleaseInfo.filename(version);
        String asset = ReleaseInfo.asset(version, filename);
        JSONArray assets = release.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject file = assets.getJSONObject(i);
            if (!filename.equals(file.optString("name")) || !"uploaded".equals(file.optString("state"))
                    || !asset.equals(file.optString("browser_download_url"))) continue;
            String digest = file.optString("digest", "");
            if (digest.startsWith("sha256:")) return new ReleaseInfo(version, digest.substring(7));
            String sums = text(ReleaseInfo.asset(version, "SHA256SUMS"), 16384);
            return new ReleaseInfo(version, ReleaseInfo.checksum(sums, version));
        }
        throw new IOException("Missing release APK");
    }

    private static String text(String url, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        fetch(url, out, limit);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void fetch(String url, OutputStream out, int limit) throws IOException {
        URL target = new URL(url);
        for (int i = 0; i < 5; i++) {
            if (!"https".equals(target.getProtocol()) || !ReleaseInfo.allowed(target.getHost())
                    || target.getUserInfo() != null || (target.getPort() != -1 && target.getPort() != 443))
                throw new IOException("Unexpected release host");
            HttpsURLConnection conn = (HttpsURLConnection) target.openConnection();
            try {
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(18000);
                conn.setInstanceFollowRedirects(false);
                conn.setUseCaches(false);
                conn.setRequestProperty("User-Agent", "C6K-Controller-Android");
                if (url.equals(ReleaseInfo.API)) conn.setRequestProperty("Accept", "application/vnd.github+json");
                int code = conn.getResponseCode();
                if (code == 404 && url.equals(ReleaseInfo.API)) throw new NoRelease();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String location = conn.getHeaderField("Location");
                    if (location == null) throw new IOException();
                    target = new URL(target, location);
                    continue;
                }
                if (code != 200 || conn.getContentLengthLong() > limit) throw new IOException();
                try (InputStream in = conn.getInputStream()) { copy(in, out, limit); }
                return;
            } finally { conn.disconnect(); }
        }
        throw new IOException("Too many redirects");
    }

    private static void copy(InputStream in, OutputStream out, int limit) throws IOException {
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) != -1) {
            if (Thread.currentThread().isInterrupted() || (limit -= n) < 0) throw new IOException();
            out.write(buf, 0, n);
        }
    }

    private static File cached(Context app) { return new File(app.getCacheDir(), "update.apk"); }

    static File download(Context app, ReleaseInfo release) throws Exception {
        AtomicFile file = new AtomicFile(cached(app));
        FileOutputStream out = file.startWrite();
        try {
            fetch(ReleaseInfo.asset(release.version(), ReleaseInfo.filename(release.version())), out, MAX_BYTES);
            file.finishWrite(out);
        } catch (Exception e) {
            file.failWrite(out);
            throw e;
        }
        try { verify(app, release); }
        catch (Exception e) { file.delete(); throw e; }
        return cached(app);
    }

    static void verify(Context app, ReleaseInfo release) throws Exception {
        File file = cached(app);
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) sha.update(buf, 0, n);
        }
        if (!release.matches(sha.digest())) throw new IOException("SHA-256 mismatch");
        PackageManager pm = app.getPackageManager();
        PackageInfo local = pm.getPackageInfo(app.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
        PackageInfo next = pm.getPackageArchiveInfo(file.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
        if (next == null || !local.packageName.equals(next.packageName) || !release.version().equals(next.versionName)
                || next.getLongVersionCode() <= local.getLongVersionCode()) throw new IOException("Wrong package or version");
        if (next.signingInfo == null || local.signingInfo == null) throw new SignatureMismatch();
        Signature[] signers = local.signingInfo.getApkContentsSigners();
        if (signers == null || signers.length == 0 || !Arrays.equals(signers, next.signingInfo.getApkContentsSigners()))
            throw new SignatureMismatch();
    }
}
