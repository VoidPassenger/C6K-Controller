package io.github.voidpassenger.controllerc6k;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class UpdatePanel {
    static final String AUTO = "update_alerts";
    private static final String LAST = "last_release_check";
    private static final String PENDING = "pending_release";
    private static final String CHECKED_FOR = "release_check_install";
    private static final String AVAILABLE = "available_release", DIGEST = "available_digest";
    private static final String SHOWN = "shown_release", SHOWN_AT = "shown_release_at";
    static final int STORAGE = 24, SOURCES = 25;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    private final MainActivity app;
    private final SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private ReleaseInfo pending;
    private Uri saved;
    private ReleaseInfo available;
    private final String installed;
    private boolean checking, active;
    private int failures;
    private String shownThisVisit = "";
    private long retryAfter;
    private boolean disposed;
    private int request;
    private final Runnable scheduled = () -> checkIfDue(false);
    private final Runnable entering = () -> checkIfDue(true);
    private final Runnable prompt = this::promptIfReady;

    UpdatePanel(MainActivity activity, Bundle state) {
        app = activity;
        prefs = Remote.prefs(app);
        installed = app.versionName();
        String version = prefs.getString(AVAILABLE, "");
        if (ReleaseInfo.newer(version, installed)) {
            try { available = new ReleaseInfo(version, prefs.getString(DIGEST, "")); }
            catch (IllegalArgumentException invalid) { /* Refresh incomplete metadata. */ }
        }
        if (!version.isEmpty() && available == null)
            prefs.edit().remove(AVAILABLE).remove(DIGEST).remove(LAST).apply();
        if (state != null && state.containsKey(PENDING)) {
            pending = new ReleaseInfo(state.getString(PENDING), state.getString("pending_digest"));
            if (state.containsKey("pending_apk")) saved = Uri.parse(state.getString("pending_apk"));
        }
    }

    void saveState(Bundle state) {
        if (pending == null) return;
        state.putString(PENDING, pending.version());
        state.putString("pending_digest", pending.digest());
        if (saved != null) state.putString("pending_apk", saved.toString());
    }

    void dispose() {
        disposed = true;
        main.removeCallbacksAndMessages(null);
    }

    boolean enabled() { return prefs.getBoolean(AUTO, true); }
    ReleaseInfo available() { return enabled() ? available : null; }

    void automatic() {
        if (disposed || !enabled()) return;
        active = true;
        main.removeCallbacks(entering);
        main.postDelayed(entering, 200);
    }

    void pause() {
        active = false;
        main.removeCallbacks(entering);
        main.removeCallbacks(scheduled);
        main.removeCallbacks(prompt);
        shownThisVisit = "";
    }

    void preferenceChanged() {
        pause();
        app.updateIndicators();
        if (enabled()) {
            retryAfter = 0;
            prefs.edit().remove(LAST).apply();
            automatic();
        }
    }

    private void schedule(long delay) {
        main.removeCallbacks(scheduled);
        if (active && !disposed && enabled()) main.postDelayed(scheduled, delay);
    }

    private void checkIfDue(boolean foreground) {
        if (disposed || !active || !enabled() || checking) return;
        long last = installed.equals(prefs.getString(CHECKED_FOR, "")) ? prefs.getLong(LAST, 0) : 0;
        long delay = Math.max(retryAfter - SystemClock.elapsedRealtime(),
            UpdateSchedule.untilCheck(System.currentTimeMillis(), last, foreground));
        if (delay <= 0 && pending == null) check(false);
        else {
            schedule(delay > 0 ? delay : 60000);
            screenReady();
        }
    }

    // A dialog, the keyboard, or a permission screen may have covered the remote
    // when GitHub replied. Retry presentation independently of network requests.
    void screenReady() {
        main.removeCallbacks(prompt);
        if (active && !disposed && available() != null) main.postDelayed(prompt, 400);
    }

    private void promptIfReady() {
        // Prefer the fresh result over yesterday's cached offer on a cold start.
        if (disposed || !active || checking || pending != null || available() == null || !app.canPromptUpdate()) return;
        String version = available.version();
        if (!version.equals(shownThisVisit) && UpdateSchedule.show(version, prefs.getString(SHOWN, ""),
                prefs.getLong(SHOWN_AT, 0), System.currentTimeMillis())) offer(available, true);
    }

    void showAvailable() {
        if (available() != null) offer(available, false);
    }

    void manual() { check(true); }

    private void check(boolean manual) {
        int token = ++request;
        LinearLayout panel = manual ? app.openSheet(app.getString(R.string.check_updates), "updates") : null;
        if (manual) busy(panel, R.string.checking_update);
        checking = true;
        WORKER.execute(() -> {
            try {
                ReleaseInfo release = UpdateClient.latest(installed);
                main.post(() -> {
                    if (disposed || request != token) return;
                    checking = false;
                    failures = 0;
                    retryAfter = 0;
                    available = release;
                    SharedPreferences.Editor edit = prefs.edit().putLong(LAST, System.currentTimeMillis())
                        .putString(CHECKED_FOR, installed);
                    if (release == null) edit.remove(AVAILABLE).remove(DIGEST);
                    else edit.putString(AVAILABLE, release.version()).putString(DIGEST, release.digest());
                    edit.apply();
                    app.updateIndicators();
                    schedule(UpdateSchedule.ACTIVE);
                    if (manual && app.sheetBodyVisible(panel)) {
                        if (release == null) message(panel, R.string.up_to_date, false);
                        else offer(release, false);
                    } else screenReady();
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (disposed || token != request) return;
                    checking = false;
                    prefs.edit().remove(LAST).apply();
                    long delay = UpdateSchedule.failureDelay(++failures);
                    retryAfter = SystemClock.elapsedRealtime() + delay;
                    schedule(delay);
                    if (manual && app.sheetBodyVisible(panel))
                        message(panel, e instanceof UpdateClient.NoRelease ? R.string.no_releases : R.string.check_failed, true);
                    else screenReady();
                });
            }
        });
    }

    private void offer(ReleaseInfo release, boolean automatic) {
        shownThisVisit = release.version();
        prefs.edit().putString(SHOWN, release.version()).putLong(SHOWN_AT, System.currentTimeMillis()).apply();
        BottomSheet sheet = app.openUpdateOffer();
        LinearLayout body = sheet.body;
        Palette palette = app.palette();
        LinearLayout card = app.row();
        card.setPadding(app.dp(14), app.dp(15), app.dp(14), app.dp(15));
        card.setBackground(app.shape(palette.highlightSurface(), 20, 0));
        ImageView icon = new ImageView(app);
        icon.setImageResource(LauncherIcon.selected(prefs).image(app, palette));
        card.addView(icon, new LinearLayout.LayoutParams(app.dp(54), app.dp(54)));
        LinearLayout description = app.column();
        description.setPaddingRelative(app.dp(14), 0, 0, 0);
        description.addView(app.label("C6K Controller", 17, palette.text(), true));
        TextView versions = app.label(installed + "   →   " + release.version(), 17, palette.highlight(), true);
        versions.setContentDescription(app.getString(R.string.update_detail, installed) + ", "
            + app.getString(R.string.update_available) + ", " + release.version());
        versions.setPadding(0, app.dp(4), 0, 0);
        description.addView(versions);
        card.addView(description, new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(card, new LinearLayout.LayoutParams(-1, -2));
        app.spacer(body, 10);
        app.primary(body, R.string.download_apk, () -> {
            sheet.releaseDismissal();
            download(body, release);
        });
        app.link(body, app.getString(R.string.release_page), () -> browse(release.page()));
        TextView later = app.link(body, app.getString(R.string.later), sheet::dismiss);
        later.setBackground(app.button(android.graphics.Color.TRANSPARENT, 25, 0));
        later.setTextColor(palette.text());
        if (automatic) sheet.protectDismissal(later);
    }

    private void busy(LinearLayout body, int text) {
        body.removeAllViews();
        LinearLayout row = app.row();
        ProgressBar spinner = new ProgressBar(app);
        spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(app.palette().highlight()));
        row.addView(spinner, new LinearLayout.LayoutParams(app.dp(26), app.dp(26)));
        TextView status = app.label(app.getString(text), 15, app.palette().text(), false);
        status.setPaddingRelative(app.dp(16), app.dp(12), 0, app.dp(12));
        row.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(row);
    }

    private void message(LinearLayout body, int id, boolean retry) {
        body.removeAllViews();
        app.paragraph(body, app.getString(id));
        if (retry) app.primary(body, R.string.retry, this::manual);
        app.link(body, app.getString(R.string.release_page), () -> browse(ReleaseInfo.REPO + "/releases"));
        app.link(body, app.getString(R.string.got_it), app::closeSheet);
    }

    void browse(String link) {
        try { app.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link))); }
        catch (ActivityNotFoundException | SecurityException e) { app.toast(app.getString(R.string.no_browser)); }
    }

    private void download(LinearLayout body, ReleaseInfo release) {
        if (Build.VERSION.SDK_INT == 28 && app.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            pending = release;
            saved = null;
            app.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, STORAGE);
            return;
        }
        busy(body, R.string.downloading);
        Context context = app.getApplicationContext();
        WORKER.execute(() -> {
            File verified = null;
            try {
                verified = UpdateClient.download(context, release);
                Uri uri = UpdateDownloads.save(context, verified, release);
                main.post(() -> {
                    Toast.makeText(Languages.context(context), R.string.apk_saved, Toast.LENGTH_LONG).show();
                    if (disposed || !app.sheetBodyVisible(body)) return;
                    ready(release, uri, app.hasWindowFocus());
                });
            } catch (Exception e) {
                int error = verified != null ? R.string.save_apk_error :
                    e instanceof UpdateClient.SignatureMismatch ? R.string.signature_error : R.string.download_error;
                main.post(() -> {
                    if (!disposed && app.sheetBodyVisible(body))
                        message(body, error, error != R.string.signature_error);
                });
            } finally {
                if (verified != null) verified.delete();
            }
        });
    }

    void storageResult(boolean granted) {
        ReleaseInfo release = pending;
        pending = null;
        if (release == null || disposed) return;
        LinearLayout body = app.openSheet(app.getString(R.string.update_available), "updates");
        if (granted) download(body, release);
        else message(body, R.string.storage_required, true);
    }

    private void ready(ReleaseInfo release, Uri uri, boolean autoOpen) {
        boolean permitted = app.getPackageManager().canRequestPackageInstalls();
        LinearLayout body = app.openSheet(app.getString(R.string.verified), "updates");
        app.paragraph(body, app.getString(permitted ? R.string.apk_saved : R.string.install_explain));
        app.primary(body, permitted ? R.string.open_apk : R.string.allow_install, () -> {
            if (app.getPackageManager().canRequestPackageInstalls()) open(body, release, uri);
            else requestSources(body, release, uri);
        });
        app.link(body, app.getString(R.string.later), app::closeSheet);
        if (permitted && autoOpen && !app.isFinishing()) open(body, release, uri);
    }

    private void requestSources(LinearLayout body, ReleaseInfo release, Uri uri) {
        pending = release;
        saved = uri;
        try {
            app.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.fromParts("package", app.getPackageName(), null)), SOURCES);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            pending = null;
            saved = null;
            message(body, R.string.open_apk_error, false);
        }
    }

    void sourcesResult() {
        ReleaseInfo release = pending;
        Uri uri = saved;
        pending = null;
        saved = null;
        if (!disposed && release != null && uri != null) ready(release, uri, true);
    }

    private void open(LinearLayout body, ReleaseInfo release, Uri uri) {
        busy(body, R.string.open_apk);
        WORKER.execute(() -> {
            boolean valid;
            try { valid = UpdateDownloads.matches(app.getApplicationContext(), uri, release); }
            catch (Exception missing) { valid = false; }
            boolean matches = valid;
            main.post(() -> {
                if (disposed || !app.sheetBodyVisible(body)) return;
                if (!matches) { message(body, R.string.download_error, true); return; }
                if (!app.getPackageManager().canRequestPackageInstalls()) { ready(release, uri, false); return; }
                try {
                    Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, UpdateDownloads.MIME)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    app.startActivity(view);
                    app.closeSheet();
                } catch (ActivityNotFoundException | SecurityException unavailable) {
                    message(body, R.string.open_apk_error, false);
                }
            });
        });
    }
}
