package io.github.voidpassenger.controllerc6k;

import android.app.DownloadManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.security.MessageDigest;

final class UpdateDownloads {
    static final String MIME = "application/vnd.android.package-archive";

    private UpdateDownloads() {}

    // Only a package that has passed UpdateClient.verify can reach Downloads.
    static Uri save(Context app, File verified, ReleaseInfo release) throws IOException {
        String name = ReleaseInfo.filename(release.version());
        if (Build.VERSION.SDK_INT < 29) return legacy(app, verified, name);
        ContentResolver resolver = app.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        values.put(MediaStore.MediaColumns.MIME_TYPE, MIME);
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri entry = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (entry == null) throw new IOException("Could not create download");
        try {
            try (OutputStream out = resolver.openOutputStream(entry, "w")) {
                if (out == null) throw new IOException("Cannot write download");
                Files.copy(verified.toPath(), out);
            }
            values.clear();
            values.put(MediaStore.MediaColumns.IS_PENDING, 0);
            if (resolver.update(entry, values, null, null) != 1) throw new IOException("Cannot publish download");
            return entry;
        } catch (IOException | RuntimeException failure) {
            resolver.delete(entry, null, null);
            throw failure;
        }
    }

    @SuppressWarnings("deprecation")
    private static Uri legacy(Context app, File verified, String name) throws IOException {
        File directory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Downloads unavailable");
        File target = new File(directory, name);
        for (int i = 1; !target.createNewFile(); i++) {
            if (i > 999) throw new IOException("Too many duplicates");
            target = new File(directory, name.substring(0, name.length() - 4) + " (" + i + ").apk");
        }
        try (OutputStream out = new FileOutputStream(target)) {
            Files.copy(verified.toPath(), out);
        } catch (IOException failure) {
            target.delete();
            throw failure;
        }
        DownloadManager downloads = app.getSystemService(DownloadManager.class);
        long id = downloads.addCompletedDownload(target.getName(), target.getName(), false, MIME,
            target.getAbsolutePath(), target.length(), false);
        Uri uri = downloads.getUriForDownloadedFile(id);
        if (uri == null) throw new IOException("Cannot open download");
        return uri;
    }

    // Downloads is shared. Recheck the saved copy, including after a trip to Settings.
    static boolean matches(Context context, Uri uri, ReleaseInfo release) throws Exception {
        MessageDigest hash = MessageDigest.getInstance("SHA-256");
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) return false;
            byte[] buffer = new byte[16384];
            int count, total = 0;
            while ((count = in.read(buffer)) != -1) {
                total += count;
                if (total > UpdateClient.MAX_BYTES) return false;
                hash.update(buffer, 0, count);
            }
        }
        return release.matches(hash.digest());
    }
}
