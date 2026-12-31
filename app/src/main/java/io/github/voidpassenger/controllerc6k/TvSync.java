package io.github.voidpassenger.controllerc6k;

import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Optional Google TV pairing, independent of the remote's IR/MagiConnect selection. */
final class TvSync {
    private static final String HOST = "gtv_ip", PIN = "gtv_public_key", NAME = "gtv_name";
    private final MainActivity app;
    private final MagiConnect wifi;
    private final SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private GoogleTvClient pairing;
    private TvSession control;
    private LinearLayout pairingSheet;
    private boolean sending;
    private String preparing;
    private final Runnable expire = this::expireCode;
    private void expireCode() {
        if (pairingSheet != null && app.sheetBodyVisible(pairingSheet)) problem(R.string.sync_expired, this::choose);
        stopPairing();
    }
    private final Runnable idle = this::disconnect;
    private final Runnable waiting = this::showProgress;
    private void showProgress() {
        if (sending && !app.isDestroyed() && !app.isFinishing()) app.toast(text(R.string.sync_connecting));
    }

    TvSync(MainActivity app, MagiConnect wifi, SharedPreferences prefs) {
        this.app = app;
        this.wifi = wifi;
        this.prefs = prefs;
    }

    private String text(int id) { return app.getString(id); }
    private int dp(int value) { return app.dp(value); }
    private String host() { return prefs.getString(HOST, ""); }
    private boolean paired() { return !host().isEmpty() && !prefs.getString(PIN, "").isEmpty(); }
    String description() {
        return paired() ? prefs.getString(NAME, "TCL C6K") + " · " + host() : text(R.string.sync_summary);
    }

    void intro(LinearLayout page, boolean small) {
        Palette p = app.palette();
        app.welcomeGap(page, 12, .8f);
        ImageView scene = new ImageView(app);
        scene.setImageResource(R.drawable.sync_scene);
        scene.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        page.addView(scene, new LinearLayout.LayoutParams(-1, dp(Math.min(small ? 135 : 208, (app.maxWidth()-44)*228/360))));
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            scene.setAlpha(.4f);
            scene.setTranslationY(dp(12));
            scene.animate().translationY(0).alpha(1f).setDuration(360).start();
        }
        app.welcomeGap(page, 13, .5f);
        TextView title = app.label(text(paired() ? R.string.sync_done : R.string.sync_title),
            app.maxWidth() < 355 ? 25 : 29, p.text(), true);
        title.setTypeface(Typeface.create(Typeface.DEFAULT, 750, false));
        title.setAccessibilityHeading(true);
        title.setLetterSpacing(-.04f);
        title.setGravity(Gravity.CENTER);
        page.addView(title);
        app.spacer(page, 6);
        TextView info = app.paragraph(page, text(paired() ? R.string.sync_ready : R.string.sync_intro));
        info.setGravity(Gravity.CENTER);
        info.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED);
        app.welcomeGap(page, 3, .35f);
        LinearLayout steps = app.column();
        steps.setBackground(app.shape(p.panel(), 22, 0));
        steps.setPadding(dp(14), dp(6), dp(14), dp(6));
        if (!paired()) {
            step(steps, "wifi", text(R.string.sync_step_network));
            step(steps, "tv", text(R.string.sync_step_select));
            step(steps, "keyboard", text(R.string.sync_step_code));
        } else step(steps, "check", description());
        page.addView(steps, new LinearLayout.LayoutParams(-1, -2));
        app.welcomeGap(page, 14, 1);
        if (paired()) {
            app.primary(page, R.string.start_remote, app::enterRemote);
        } else {
            app.primary(page, R.string.sync_find, this::choose);
            TextView later = app.link(page, text(R.string.later), app::enterRemote);
            later.setBackground(app.button(p.background(), 22, 0));
            later.setTextColor(p.muted());
        }
    }

    private void step(LinearLayout parent, String icon, String message) {
        LinearLayout row = app.row();
        row.setPadding(0, dp(8), 0, dp(8));
        View glyph = app.symbol(icon, app.palette().highlight(), 18);
        glyph.setBackground(app.shape(app.palette().highlightSurface(), 12, 0));
        row.addView(glyph, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView caption = app.label(message, 14, app.palette().text(), false);
        caption.setPaddingRelative(dp(12), 0, 0, 0);
        row.addView(caption, new LinearLayout.LayoutParams(0, -2, 1));
        parent.addView(row);
    }

    private boolean onLan() {
        ConnectivityManager cm = app.getSystemService(ConnectivityManager.class);
        if (cm == null) return false;
        for (Network network : cm.getAllNetworks()) {
            NetworkCapabilities c = cm.getNetworkCapabilities(network);
            if (c != null && (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    || c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) return true;
        }
        return false;
    }

    void manage() {
        if (!paired()) { choose(); return; }
        LinearLayout body = app.openSheet(text(R.string.sync_title), "sync_manage");
        app.item(body, description(), text(R.string.sync_done), "tv", true, () -> app.closeSheet());
        app.paragraph(body, text(R.string.sync_ready));
        app.primary(body, R.string.sync_change, this::choose);
        app.link(body, text(R.string.sync_forget), () -> {
            disconnect();
            prefs.edit().remove(HOST).remove(PIN).remove(NAME).apply();
            app.syncChanged();
        });
    }

    private void choose() {
        if (!onLan()) { problem(R.string.sync_network, this::choose); return; }
        LinearLayout body = app.openSheet(text(R.string.sync_title), "sync_tvs");
        app.paragraph(body, text(R.string.sync_step_select));
        MagiConnect.Device saved = wifi.device();
        String ip = saved != null ? saved.ip() : host();
        if (!ip.isEmpty()) device(body, ip, saved != null ? saved.name() : prefs.getString(NAME, "TCL C6K"));
        LinearLayout found = app.column();
        body.addView(found);
        TextView status = app.paragraph(body, text(R.string.scanning));
        app.link(body, text(R.string.enter_ip), this::manual);
        wifi.scan((devices, error) -> {
            if (!app.sheetBodyVisible(body)) return;
            if (devices != null) for (MagiConnect.Device d : devices)
                if (!d.ip().equals(ip)) device(found, d.ip(), d.name());
            if (found.getChildCount() == 0 && ip.isEmpty()) {
                status.setText(R.string.sync_no_tv);
                app.link(body, text(R.string.scan_again), this::choose);
            } else status.setVisibility(View.GONE);
        });
    }

    private void device(LinearLayout body, String ip, String name) {
        app.item(body, name, ip, "tv", false, () -> start(ip, name));
    }

    private void manual() {
        LinearLayout body = app.openSheet(text(R.string.tv_ip), "sync_ip");
        app.paragraph(body, text(R.string.ip_help));
        EditText input = app.field("192.168.1.100", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setContentDescription(text(R.string.tv_ip));
        body.addView(input, new LinearLayout.LayoutParams(-1, dp(56)));
        Runnable start = () -> {
            if (!app.sheetBodyVisible(body)) return;
            String ip = input.getText().toString().trim();
            if (GoogleTvClient.address(ip) == null) { input.setError(text(R.string.enter_ipv4)); return; }
            app.hideKeyboard(input);
            start(ip, "TCL C6K");
        };
        app.primary(body, R.string.sync_get, start);
        input.setOnEditorActionListener((v, action, e) -> { start.run(); return true; });
        app.showKeyboard(input);
    }

    private void start(String ip, String name) {
        stopPairing();
        disconnect();
        LinearLayout body = app.openSheet(name, "sync_code");
        app.paragraph(body, text(R.string.sync_wait));
        app.link(body, text(R.string.cancel), app::closeSheet);
        pairingSheet = body;
        ui.postDelayed(expire, 120000);
        if (!paired() || ip.equals(host())) {
            requestCode(body, ip, name);
            return;
        }
        // On a manual address change, first try the existing authorization.
        String key = prefs.getString(PIN, "");
        GoogleTvClient probe = pairing = new GoogleTvClient();
        io.execute(() -> {
            try (probe) {
                probe.open(ip, key);
                ui.post(() -> {
                    if (pairing != probe || !app.sheetBodyVisible(body)) return;
                    prefs.edit().putString(HOST, ip).putString(NAME, name).apply();
                    app.syncChanged();
                    resume();
                    app.toast(text(R.string.sync_done));
                });
            } catch (Exception unconfirmed) {
                ui.post(() -> {
                    if (pairing == probe && app.sheetBodyVisible(body)) requestCode(body, ip, name);
                });
            }
        });
    }

    private void requestCode(LinearLayout body, String ip, String name) {
        GoogleTvClient client = pairing = new GoogleTvClient();
        io.execute(() -> {
            try {
                client.request(ip);
                ui.post(() -> {
                    if (client == pairing && app.sheetBodyVisible(body)) enterCode(body, client, ip, name);
                });
            } catch (Exception failed) {
                ui.post(() -> {
                    if (client == pairing && app.sheetBodyVisible(body)) problem(R.string.sync_failed, this::choose);
                });
            }
        });
    }

    private void enterCode(LinearLayout body, GoogleTvClient client, String ip, String name) {
        body.removeAllViews();
        TextView hint = app.paragraph(body, text(R.string.sync_pin));
        EditText input = app.field("••••••", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setContentDescription(text(R.string.sync_pin));
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setGravity(Gravity.CENTER);
        input.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        input.setTextSize(26);
        input.setLetterSpacing(.19f);
        input.setFilters(new InputFilter[]{new InputFilter.AllCaps(),new InputFilter.LengthFilter(6)});
        body.addView(input, new LinearLayout.LayoutParams(-1, dp(62)));
        Runnable confirm = () -> {
            if (!app.sheetBodyVisible(body) || !input.isEnabled() || client != pairing) return;
            String code = input.getText().toString().trim();
            if (!code.matches("[A-Fa-f0-9]{6}")) { input.setError(text(R.string.sync_invalid)); return; }
            app.hideKeyboard(input);
            input.setEnabled(false);
            hint.setText(R.string.sync_checking);
            io.execute(() -> {
                try {
                    String pin = client.confirm(code);
                    ui.post(() -> {
                        if (client != pairing || !app.sheetBodyVisible(body)) return;
                        disconnect();
                        prefs.edit().putString(HOST, ip).putString(PIN, pin).putString(NAME, name).apply();
                        app.syncChanged();
                        resume();
                        app.toast(text(R.string.sync_done));
                    });
                } catch (TvProtocol.WrongCode wrong) {
                    ui.post(() -> {
                        if (client != pairing || !app.sheetBodyVisible(body)) return;
                        hint.setText(R.string.sync_invalid);
                        hint.setTextColor(app.palette().highlight());
                        input.setEnabled(true);
                        input.setText("");
                        app.showKeyboard(input);
                    });
                } catch (Exception failed) {
                    ui.post(() -> {
                        if (client == pairing && app.sheetBodyVisible(body)) problem(R.string.sync_expired, this::choose);
                    });
                }
            });
        };
        app.primary(body, R.string.sync_confirm, confirm);
        app.link(body, text(R.string.cancel), app::closeSheet);
        input.setOnEditorActionListener((v, action, e) -> { confirm.run(); return true; });
        app.showKeyboard(input);
    }

    void dismissed(LinearLayout body) {
        if (body == pairingSheet) stopPairing();
    }

    private void stopPairing() {
        ui.removeCallbacks(expire);
        if (pairing != null) pairing.cancel();
        pairing = null;
        pairingSheet = null;
    }

    private void problem(int message, Runnable retry) {
        boolean settingUp = pairingSheet != null;
        LinearLayout body = app.openSheet(text(R.string.sync_title), "sync_problem");
        app.paragraph(body, text(message));
        if (retry != null) app.primary(body, R.string.retry, retry);
        if (paired() && (message == R.string.sync_different || (message == R.string.sync_failed && retry != null && !settingUp))) app.link(body, text(R.string.sync_change), this::choose);
        app.link(body, text(R.string.got_it), app::closeSheet);
    }

    private String target() {
        MagiConnect.Device selected = wifi.device();
        return app.usingWifi() && selected != null ? selected.ip() : host();
    }

    // An IP is only a candidate. A new address is saved after the paired Google
    // TV key is checked and the Remote Service handshake has completed.
    private String resolve(TvSession client, String ip, String pin, boolean fixed) throws Exception {
        String ready = ip;
        try {
            client.warmUp(ip, pin);
        } catch (Exception original) {
            if (fixed || client.cancelled()) throw original;
            MagiConnect.Device saved = wifi.device();
            String known = saved == null ? "" : saved.ip();
            ready = null;
            if (!known.isEmpty() && !known.equals(ip)) {
                try {
                    client.warmUp(known, pin);
                    ready = known;
                } catch (Exception unavailable) { /* Look for the paired TV below. */ }
            }
            if (ready == null && !client.cancelled()) {
                java.util.List<MagiConnect.Device> found = wifi.find().get();
                String name = prefs.getString(NAME, "");
                int tries = 0;
                for (MagiConnect.Device d : found) {
                    if (d.ip().equals(ip) || d.ip().equals(known) || client.cancelled()) continue;
                    if (found.size() > 1 && !d.name().equalsIgnoreCase(name)
                            && (saved == null || saved.priority(d) != 2)) continue;
                    if (++tries > 2) break;
                    try {
                        client.warmUp(d.ip(), pin);
                        ready = d.ip();
                        break;
                    } catch (Exception mismatch) { /* A failed candidate never receives a key press. */ }
                }
            }
            if (ready == null) throw original;
        }
        final String verified = ready;
        ui.post(() -> {
            if (client == control && pin.equals(prefs.getString(PIN, "")) && !verified.equals(host()))
                prefs.edit().putString(HOST, verified).apply();
        });
        return ready;
    }

    private boolean selected() { return app.usingWifi() && wifi.device() != null && wifi.live(); }

    void resume() {
        if (sending || pairing != null || !paired() || !onLan()) return;
        String ip = target(), pin = prefs.getString(PIN, "");
        if (ip.equals(preparing)) return;
        if (preparing != null) disconnect();
        ui.removeCallbacks(idle);
        if (control == null) control = new TvSession();
        TvSession session = control;
        boolean fixed = selected();
        preparing = ip;
        io.execute(() -> {
            try { resolve(session, ip, pin, fixed); }
            catch (Exception unavailable) { /* Report only on an explicit tap. */ }
            finally {
                ui.post(() -> { if (control == session) preparing = null; });
            }
        });
        ui.postDelayed(idle, 90000);
    }

    void assistant() { execute(null); }
    void launch(Remote.App target) {
        if (TvProtocol.link(target) != null) execute(target);
    }

    private void execute(Remote.App target) {
        if (sending) return;
        if (!onLan()) {
            problem(target == null ? R.string.sync_assistant_offline : R.string.sync_network, () -> execute(target));
            return;
        }
        if (!paired()) {
            LinearLayout body = app.openSheet(text(R.string.sync_title), "sync_needed");
            app.paragraph(body, text(R.string.sync_intro));
            app.primary(body, R.string.sync_find, this::choose);
            app.link(body, text(R.string.later), app::closeSheet);
            return;
        }
        String pin = prefs.getString(PIN, "");
        boolean useWifi = app.usingWifi();
        if (target != null) app.closeSheet();
        ui.removeCallbacks(idle);
        sending = true;
        ui.postDelayed(waiting, 1400);
        if (control == null) control = new TvSession();
        TvSession client = control;
        io.execute(() -> {
            try {
                // A background warm-up or MagiConnect may have moved the TV while
                // this tap was waiting in the queue. Read the current endpoint here.
                MagiConnect.Device current = useWifi ? wifi.device() : null;
                String address = current == null ? host() : current.ip();
                String ready = resolve(client, address, pin, current != null && wifi.live());
                MagiConnect.Device latest = useWifi ? wifi.device() : null;
                if (latest != null && wifi.live() && !ready.equals(latest.ip())) throw new GoogleTvClient.TvChanged();
                client.send(ready, pin, TvProtocol.link(target));
                ui.post(() -> {
                    if (client != control) return;
                    ui.removeCallbacks(waiting);
                    sending = false;
                    ui.postDelayed(idle, 60000);
                    if (target != null) app.toast(app.getString(R.string.opening, target.name()));
                });
            } catch (Exception failed) {
                client.cancel();
                ui.post(() -> {
                    if (client != control) return;
                    disconnect();
                    if (app.isDestroyed() || app.isFinishing()) return;
                    int message = failed instanceof TvProtocol.Unsupported ? R.string.sync_unsupported : R.string.sync_failed;
                    for (Throwable cause = failed; cause != null; cause = cause.getCause()) {
                        if (cause instanceof GoogleTvClient.TvChanged) { message = R.string.sync_different; break; }
                    }
                    problem(message, () -> execute(target));
                });
            }
        });
    }

    private void disconnect() {
        ui.removeCallbacks(idle);
        ui.removeCallbacks(waiting);
        sending = false;
        if (control != null) control.cancel();
        control = null;
        preparing = null;
    }

    void dispose() {
        stopPairing();
        disconnect();
        ui.removeCallbacksAndMessages(null);
        io.shutdownNow();
    }
}
