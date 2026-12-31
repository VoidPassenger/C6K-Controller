package io.github.voidpassenger.controllerc6k;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.BitmapShader;
import android.graphics.Matrix;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.net.Uri;
import android.util.AtomicFile;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

final class AppArtwork {
    private static final ExecutorService files = Executors.newSingleThreadExecutor();
    private static final ExecutorService network = Executors.newFixedThreadPool(2);
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    private static AtomicFile logo(Context context, String brand) {
        return new AtomicFile(new File(context.getFilesDir(), "custom-logo-" + brand + ".png"));
    }

    static int background(String brand) {
        return switch (brand) {
            case "netflix" -> 0xff100d0d;
            case "disney" -> 0xff052a3d;
            case "prime" -> 0xff006aa7;
            case "globo" -> 0xffe74216;
            case "youtube" -> 0xffffffff;
            case "tcl" -> 0xffa91b24;
            default -> 0xff272b36;
        };
    }

    static void show(ImageView target, Remote.App app, String tvIp) {
        String brand = app.logo();
        Context context = target.getContext().getApplicationContext();
        int resource = switch (brand) {
            case "netflix" -> R.drawable.app_netflix;
            case "youtube" -> R.drawable.app_youtube;
            case "prime" -> R.drawable.app_prime;
            case "disney" -> R.drawable.app_disney;
            case "globo" -> R.drawable.app_globo;
            case "tcl" -> R.drawable.app_tcl;
            default -> 0;
        };
        target.setTag(app);
        if (resource != 0) target.setImageResource(resource);
        else target.setImageBitmap(fallback(app.name()));
        AtomicFile custom = logo(context, brand);
        files.execute(() -> {
            Bitmap picked = read(custom);
            if (picked != null) { post(target, app, picked); return; }
            if (resource != 0) return;

            // Earlier versions stored a square icon padded into a transparent 640x360 PNG.
            // Keep that offline fallback separate from the original pixels received now.
            String key = "tv-source-" + brand + "-" + Integer.toHexString(app.artwork().hashCode());
            AtomicFile cache = new AtomicFile(new File(context.getCacheDir(), key + ".png"));
            Bitmap source = read(cache);
            if (source == null || !wide(source.getWidth(), source.getHeight())) {
                Bitmap local = localBanner(context, app.id());
                if (local != null) { post(target, app, fit(local)); return; }
            }
            if (source != null) post(target, app, fit(source));
            else {
                Bitmap old = read(new AtomicFile(new File(context.getCacheDir(), "tv-" + brand + ".png")));
                if (old != null) post(target, app, fit(trimPadding(old)));
            }
            long age = System.currentTimeMillis() - cache.getBaseFile().lastModified();
            if (source != null && age >= 0 && age < TimeUnit.DAYS.toMillis(1)) return;
            if (tvIp.isEmpty() || app.artwork().isEmpty()) return;
            boolean haveWide = source != null && wide(source.getWidth(), source.getHeight());
            network.execute(() -> {
                Bitmap remote = download(tvIp, app.artwork());
                if (remote == null || haveWide && !wide(remote.getWidth(), remote.getHeight())) return;
                files.execute(() -> {
                    write(cache, remote);
                    if (!custom.getBaseFile().exists()) post(target, app, fit(remote));
                });
            });
        });
    }

    static boolean wide(int width, int height) {
        return height > 0 && width >= height * 1.3f;
    }

    // The TCL catalog exports loadIcon(). A matching Android TV package on this
    // device can also provide the separate Leanback activity or application banner.
    private static Bitmap localBanner(Context context, String id) {
        PackageManager pm = context.getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            .setPackage(id);
        try {
            for (ResolveInfo match : pm.queryIntentActivities(launcher, 0)) {
                if (match.activityInfo == null || !id.equals(match.activityInfo.packageName)) continue;
                Bitmap candidate = raster(match.activityInfo.loadBanner(pm));
                if (candidate != null) return candidate;
            }
            return raster(pm.getApplicationBanner(id));
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return null;
        }
    }

    private static Bitmap raster(Drawable banner) {
        if (banner == null) return null;
        int width = banner.getIntrinsicWidth(), height = banner.getIntrinsicHeight();
        if (!wide(width, height)) return null;
        int w = Math.min(720, width), h = Math.max(1, Math.round(w * (float) height / width));
        Bitmap result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Rect bounds = banner.copyBounds();
        banner.setBounds(0, 0, w, h);
        banner.draw(new Canvas(result));
        banner.setBounds(bounds);
        return result;
    }

    private static Bitmap trimPadding(Bitmap source) {
        int w = source.getWidth(), h = source.getHeight();
        if (w != 640 || h != 360) return source;
        int[] pixels = new int[w * h];
        source.getPixels(pixels, 0, w, 0, 0, w, h);
        int left = w, right = -1, top = h, bottom = -1;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if ((pixels[y * w + x] >>> 24) == 0) continue;
            left = Math.min(left, x); right = Math.max(right, x);
            top = Math.min(top, y); bottom = Math.max(bottom, y);
        }
        if (right < left) return source;
        return Bitmap.createBitmap(source, left, top, right - left + 1, bottom - top + 1);
    }

    // Preserve the entire logo at its original ratio. Extend only its outermost
    // pixels to fill any unused space in the same 16:9 frame as the six defaults.
    static Bitmap fit(Bitmap source) {
        Bitmap result = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888);
        float scale = Math.min(640f / source.getWidth(), 360f / source.getHeight());
        Matrix transform = new Matrix();
        transform.setScale(scale, scale);
        transform.postTranslate((640 - source.getWidth() * scale) / 2f,
            (360 - source.getHeight() * scale) / 2f);
        BitmapShader fill = new BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        fill.setLocalMatrix(transform);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        paint.setShader(fill);
        new Canvas(result).drawRect(0, 0, 640, 360, paint);
        return result;
    }

    private static void post(ImageView view, Remote.App app, Bitmap image) {
        view.post(() -> { if (view.getTag() == app) view.setImageBitmap(image); });
    }

    private static Bitmap fallback(String name) {
        Bitmap result = Bitmap.createBitmap(320,180,Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(40);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xfff8faff);
        if (p.measureText(name) > 285) p.setTextSize(Math.max(22, 40*285/p.measureText(name)));
        String text = android.text.TextUtils.ellipsize(name, new android.text.TextPaint(p), 286,
            android.text.TextUtils.TruncateAt.END).toString();
        new Canvas(result).drawText(text,160,90-(p.ascent()+p.descent())/2,p);
        return result;
    }

    private static Bitmap read(AtomicFile file) {
        try (InputStream input = file.openRead()) { return BitmapFactory.decodeStream(input); }
        catch (IOException ignored) { return null; }
    }

    // Only use the icon endpoint on the TV selected by the user. Never follow redirects.
    private static Bitmap download(String host, String path) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(new URL("http://" + host + "/"), path);
            if (!host.equals(url.getHost()) || url.getUserInfo() != null
                    || !(url.getProtocol().equals("http") || url.getProtocol().equals("https"))) return null;
            connection = (HttpURLConnection) url.openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(2000);
            connection.setReadTimeout(2500);
            if (connection.getResponseCode()!=200 || connection.getContentLength() > MAX_BYTES) return null;
            try (InputStream in = connection.getInputStream()) {
                java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n=in.read(buffer))!=-1) {
                    if (data.size()+n > MAX_BYTES) return null;
                    data.write(buffer,0,n);
                }
                return decode(ImageDecoder.createSource(ByteBuffer.wrap(data.toByteArray())), 720);
            }
        } catch (IOException | RuntimeException invalid) { return null; }
        finally { if (connection != null) connection.disconnect(); }
    }

    static void reset(Context context, String brand) {
        AtomicFile file = logo(context, brand);
        files.execute(file::delete);
    }

    static void choose(Context app, Uri uri, Consumer<Bitmap> done) {
        files.execute(() -> {
            try {
                Bitmap source = decode(ImageDecoder.createSource(app.getContentResolver(), uri), 1920);
                app.getMainExecutor().execute(() -> done.accept(source));
            } catch (IOException | RuntimeException invalid) {
                app.getMainExecutor().execute(() -> done.accept(null));
            }
        });
    }

    private static Bitmap decode(ImageDecoder.Source source, int max) throws IOException {
        return ImageDecoder.decodeBitmap(source, (decoder, info, src) -> {
            int w = info.getSize().getWidth(), h = info.getSize().getHeight();
            int longest = Math.max(w,h);
            if (longest > max) decoder.setTargetSize(Math.max(1,w*max/longest), Math.max(1,h*max/longest));
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
    }

    static void save(Context app, String brand, Bitmap image, Consumer<Boolean> done) {
        AtomicFile file = logo(app, brand);
        files.execute(() -> {
            boolean ok = write(file, image);
            app.getMainExecutor().execute(() -> done.accept(ok));
        });
    }

    private static boolean write(AtomicFile file, Bitmap image) {
        FileOutputStream output = null;
        try {
            output = file.startWrite();
            if (!image.compress(Bitmap.CompressFormat.PNG, 100, output)) throw new IOException();
            file.finishWrite(output);
            return true;
        } catch (IOException | RuntimeException e) {
            if (output != null) file.failWrite(output);
            return false;
        }
    }

    private AppArtwork() {}
}
