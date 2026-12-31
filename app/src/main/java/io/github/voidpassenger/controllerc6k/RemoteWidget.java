package io.github.voidpassenger.controllerc6k;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class RemoteWidget extends AppWidgetProvider {
    static final String EXTRA_KEY = "remote.key";
    static final String SHORTCUT_ALIAS = "io.github.voidpassenger.controllerc6k.WidgetShortcut";
    private static final String SEND = "io.github.voidpassenger.controllerc6k.SEND";
    private static final String CHANNEL = "remote_controls";
    static final String LOCK_CHANNEL = "lock_remote";
    private static final int NOTIFICATION = 641;
    private static final ExecutorService IR = Executors.newSingleThreadExecutor();
    private static final ExecutorService updates = Executors.newSingleThreadExecutor();

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) onAppWidgetOptionsChanged(context, manager, id, manager.getAppWidgetOptions(id));
    }

    @Override public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        ShortcutLayout.Style style = ShortcutLayout.style(Remote.prefs(context), true);
        int height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160);
        int width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
        if (style != ShortcutLayout.Style.SIMPLE) {
            int tall = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, height);
            int wide = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, width);
            manager.updateAppWidget(id, new RemoteViews(
                views(context, style, true, wide, height), views(context, style, true, width, tall)));
            return;
        }
        manager.updateAppWidget(id, views(context, style, true));
    }

    @Override public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (!SEND.equals(intent.getAction())) return;
        String raw = intent.getStringExtra(EXTRA_KEY);
        if (raw == null) return;
        Remote.Key key;
        try { key = Remote.Key.valueOf(raw); } catch (IllegalArgumentException ignored) { return; }
        if (key == Remote.Key.ASSISTANT) return;
        Remote.vibrate(context);
        PendingResult pending = goAsync();
        sendShortcut(context, key, pending::finish);
    }

    static void sendShortcut(Context context, Remote.Key key, Runnable done) {
        if (!Remote.usesIr(Remote.mode(context), key)) {
            MagiConnect wifi = MagiConnect.get(context);
            MagiConnect.Result<Void> result = (value, error) -> {
                if (error != null && !error.isEmpty()) Toast.makeText(context, error, Toast.LENGTH_SHORT).show();
                done.run();
            };
            if (key == Remote.Key.INPUT) wifi.nextInput(result);
            else if (key == Remote.Key.TV) wifi.send("269>>2>>" + Remote.INPUTS[0].id(), result);
            else {
                String command = Remote.wifiCommand(key);
                if (key == Remote.Key.YOUTUBE || key == Remote.Key.NETFLIX) {
                    Remote.App app = Remote.APPS[key == Remote.Key.YOUTUBE ? 1 : 0];
                    command = "223>>OPEN>>" + AppLibrary.resolve(app, AppLibrary.catalog(Remote.prefs(context))).id();
                }
                if (command == null) done.run();
                else wifi.send(command, result);
            }
        } else {
            IR.execute(() -> {
                try { Remote.sendIr(Languages.context(context), key); }
                catch (RuntimeException e) {
                    Remote.prefs(context).edit().putString("ir_shortcut_error", e.getMessage()).apply();
                    new Handler(Looper.getMainLooper()).post(
                        () -> Toast.makeText(context, Languages.context(context).getString(R.string.ir_error), Toast.LENGTH_SHORT).show());
                } finally { done.run(); }
            });
        }
    }

    static void refresh(Context context) {
        Context app = context.getApplicationContext();
        notification(app);
        updates.execute(() -> {
            AppWidgetManager manager = AppWidgetManager.getInstance(app);
            ComponentName provider = new ComponentName(app, RemoteWidget.class);
            new RemoteWidget().onUpdate(app, manager, manager.getAppWidgetIds(provider));
        });
    }

    static void createLockChannel(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel existing = manager.getNotificationChannel(LOCK_CHANNEL);
        if (existing != null && Languages.context(context).getString(R.string.lock_remote).contentEquals(existing.getName())) return;
        NotificationChannel channel = new NotificationChannel(LOCK_CHANNEL, Languages.context(context).getString(R.string.lock_remote),
            NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(Languages.context(context).getString(R.string.lock_description));
        channel.setSound(null, null);
        channel.enableVibration(false);
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);
    }

    static boolean lockEnabled(Context context) {
        SharedPreferences prefs = Remote.prefs(context);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (!prefs.getBoolean("notification", false) || !prefs.getBoolean("lock_controls", false)
                || !manager.areNotificationsEnabled()) return false;
        createLockChannel(context);
        return manager.getNotificationChannel(LOCK_CHANNEL).getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    @SuppressLint("MissingPermission")
    private static void notification(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        SharedPreferences settings = Remote.prefs(context);
        Intent service = new Intent(context, LockControls.class);
        if (lockEnabled(context)) {
            try {
                context.startForegroundService(service);
                manager.cancel(NOTIFICATION);
                return;
            } catch (IllegalStateException | SecurityException unavailable) {
                android.util.Log.w("C6K", "O Android adiou o controle na tela de bloqueio", unavailable);
                Toast.makeText(context, Languages.context(context).getString(R.string.lock_restart), Toast.LENGTH_SHORT).show();
            }
        }
        context.stopService(service);
        if (!settings.getBoolean("notification", false) || !manager.areNotificationsEnabled()) {
            manager.cancel(NOTIFICATION);
            return;
        }
        NotificationChannel existing = manager.getNotificationChannel(CHANNEL);
        if (existing == null || !Languages.context(context).getString(R.string.notify_remote).contentEquals(existing.getName())) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL, Languages.context(context).getString(R.string.notify_remote),
                NotificationManager.IMPORTANCE_LOW));
        }
        manager.notify(NOTIFICATION, build(context, false, false));
    }

    static Notification build(Context context, boolean lockSession, boolean locked) {
        SharedPreferences settings = Remote.prefs(context);
        boolean panel = lockSession && settings.getBoolean("lock_panel", false);
        PendingIntent showPanel = panel ? LockPanelActivity.pending(context) : null;
        String openPanel = Languages.context(context).getString(R.string.panel_open);
        ShortcutLayout.Style style = locked ? (panel || settings.getBoolean("lock_full", false)
            ? ShortcutLayout.Style.FULL : ShortcutLayout.Style.SIMPLE) : ShortcutLayout.style(settings, false);
        Notification.Builder builder = new Notification.Builder(context, lockSession ? LOCK_CHANNEL : CHANNEL)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(locked ? Languages.context(context).getString(R.string.tv_remote) : tvName(context))
            .setContentIntent(panel && locked ? showPanel : open(context, null)).setOnlyAlertOnce(true).setOngoing(true)
            .setShowWhen(false).setVisibility(locked ? Notification.VISIBILITY_PUBLIC :
                lockSession ? Notification.VISIBILITY_PRIVATE : Notification.VISIBILITY_SECRET)
            .setStyle(new Notification.DecoratedCustomViewStyle())
            .setCustomContentView(views(context, ShortcutLayout.Style.SIMPLE, false, locked));
        if (panel) {
            if (locked) {
                RemoteViews compact = new RemoteViews(context.getPackageName(), R.layout.panel_shortcut);
                compact.setTextViewText(R.id.panel_label, openPanel);
                compact.setOnClickPendingIntent(R.id.panel_shortcut, showPanel);
                builder.setCustomContentView(compact);
            }
            builder.addAction(new Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(context, R.drawable.ic_notification),
                openPanel, showPanel).build());
        }
        if (style != ShortcutLayout.Style.SIMPLE) builder.setCustomBigContentView(views(context, style, false, locked));
        if (lockSession) {
            if (android.os.Build.VERSION.SDK_INT >= 31)
                builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
            if (!locked) builder.setPublicVersion(build(context, true, true));
        }
        return builder.build();
    }

    private static PendingIntent open(Context context, Remote.Key key) {
        Intent intent = new Intent(context, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        if (key != null) {
            intent.setComponent(new ComponentName(context, SHORTCUT_ALIAS));
            intent.putExtra(EXTRA_KEY, key.name());
        }
        return PendingIntent.getActivity(context, key == null ? 100 : 200 + key.ordinal(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static String tvName(Context context) {
        return Remote.mode(context) == Remote.Mode.WIFI
            ? Remote.prefs(context).getString("tv_name", "TCL C6K") : "TCL C6K";
    }

    private static void bind(Context context, RemoteViews views, int id, ShortcutLayout.Action action) {
        views.setContentDescription(id, context.getString(action.label));
        if (action == ShortcutLayout.Action.OPEN
                || action.key == Remote.Key.ASSISTANT
                || (Remote.usesIr(Remote.mode(context), action.key)
                && !Remote.hasIr(context))) {
            views.setOnClickPendingIntent(id, open(context, action.key));
        } else {
            Intent intent = new Intent(context, RemoteWidget.class).setAction(SEND).putExtra(EXTRA_KEY, action.key.name());
            views.setOnClickPendingIntent(id, PendingIntent.getBroadcast(context, action.key.ordinal(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
    }

    static RemoteViews views(Context context, ShortcutLayout.Style style, boolean widget) {
        return views(context, style, widget, false);
    }

    private static RemoteViews views(Context context, ShortcutLayout.Style style, boolean widget, boolean locked) {
        int screen = context.getResources().getConfiguration().screenWidthDp;
        int available = screen - (android.os.Build.VERSION.SDK_INT >= 31 ? 185 : 80);
        return views(context, style, widget, widget ? 260 : Math.max(140, Math.min(286, available)), 152, locked);
    }

    private static RemoteViews views(Context context, ShortcutLayout.Style style, boolean widget, int widthDp, int heightDp) {
        return views(context, style, widget, widthDp, heightDp, false);
    }

    private static RemoteViews views(Context context, ShortcutLayout.Style style, boolean widget,
                                     int widthDp, int heightDp, boolean locked) {
        context = Languages.context(context);
        int padSize = 132;
        if (style == ShortcutLayout.Style.FULL) {
            if (widget) {
                padSize = ShortcutLayout.widgetPadSize(widthDp, heightDp);
                if (padSize == 0) style = ShortcutLayout.Style.SIMPLE;
            } else if (android.os.Build.VERSION.SDK_INT >= 31) {
                int width = context.getResources().getConfiguration().screenWidthDp;
                padSize = Math.max(90, Math.min(132, width - 260));
                padSize -= padSize % 3;
            }
        }
        RemoteViews panel = new RemoteViews(context.getPackageName(), widget ? R.layout.widget_panel : R.layout.shortcut_panel);
        panel.removeAllViews(R.id.shortcut_rows);
        SharedPreferences prefs = Remote.prefs(context);
        Palette palette = Palette.at(widget ? prefs.getInt("theme", 0) : 0);
        if (widget) {
            panel.setImageViewBitmap(R.id.shortcut_background, background(context, palette.panel()));
            panel.setOnClickPendingIntent(R.id.shortcut_background, open(context, null));
        } else if (android.os.Build.VERSION.SDK_INT >= 31) {
            // The collapsed row already reserves 36 dp at the end for the expand button.
            int width = context.getResources().getConfiguration().screenWidthDp;
            int gutter = style == ShortcutLayout.Style.SIMPLE ? 20 : Math.min(56, Math.max(0, width - 302));
            boolean rtl = context.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            int side = pixels(context, gutter);
            panel.setViewPadding(R.id.shortcut_rows, rtl ? side : 0, 0, rtl ? 0 : side, 0);
        }
        switch (style) {
            case SIMPLE -> {
                RemoteViews line = new RemoteViews(context.getPackageName(), R.layout.shortcut_line);
                for (ShortcutLayout.Action action : locked ? ShortcutLayout.LOCKED : ShortcutLayout.COMPACT)
                    addCell(context, line, palette, action, 0);
                panel.addView(R.id.shortcut_rows, line);
            }
            case FULL -> {
                panel.addView(R.id.shortcut_rows, pad(context, palette, widget, locked, padSize));
                if (!widget) {
                    RemoteViews volume = new RemoteViews(context.getPackageName(), R.layout.shortcut_volume);
                    volume.setTextViewText(R.id.shortcut_volume_label, context.getString(R.string.volume));
                    volume.setImageViewBitmap(R.id.shortcut_volume_down, icon(context, ShortcutLayout.Action.VOL_DOWN, palette, 0));
                    volume.setImageViewBitmap(R.id.shortcut_volume_up, icon(context, ShortcutLayout.Action.VOL_UP, palette, 0));
                    bind(context, volume, R.id.shortcut_volume_down, ShortcutLayout.Action.VOL_DOWN);
                    bind(context, volume, R.id.shortcut_volume_up, ShortcutLayout.Action.VOL_UP);
                    panel.addView(R.id.shortcut_rows, volume);
                }
            }
            case CUSTOM, MEDIA, TV -> panel.addView(R.id.shortcut_rows, custom(context, palette, widget, widthDp, heightDp, style));
        }
        return panel;
    }

    private static RemoteViews custom(Context context, Palette palette, boolean widget, int widthDp, int heightDp, ShortcutLayout.Style style) {
        int inset = widget ? 14 : 0;
        int w = pixels(context, Math.max(48, Math.min(480, widthDp - inset)));
        int h = pixels(context, Math.max(36, Math.min(288, heightDp - inset)));
        RemoteViews board = new RemoteViews(context.getPackageName(), R.layout.shortcut_free);
        board.setViewPadding(R.id.free_size, w, h, 0, 0);
        board.removeAllViews(R.id.free_targets);
        float scale = Math.min(1f, Math.min(840f / w, 500f / h));
        Bitmap image = Bitmap.createBitmap(Math.round(w * scale), Math.round(h * scale), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        canvas.scale((float) image.getWidth() / w, (float) image.getHeight() / h);
        var controls = style == ShortcutLayout.Style.CUSTOM
            ? ShortcutLayout.controls(Remote.prefs(context), widget) : ShortcutLayout.preset(style);
        ShortcutBoard.draw(canvas, controls, palette, w, h, ButtonStyle.Style.read(Remote.prefs(context)), null,
            (action, x, y, side) -> {
                RemoteViews tap = new RemoteViews(context.getPackageName(), R.layout.shortcut_target);
                int length = Math.round(side);
                tap.setViewPadding(R.id.target_position, Math.round(x - side/2), Math.round(y - side/2), 0, 0);
                tap.setViewPadding(R.id.target_button, length, length, 0, 0);
                bind(context, tap, R.id.target_button, action);
                board.addView(R.id.free_targets, tap);
            });
        board.setImageViewBitmap(R.id.free_image, image);
        return board;
    }

    private static void addCell(Context context, RemoteViews line, Palette palette, ShortcutLayout.Action action, int size) {
        RemoteViews cell = new RemoteViews(context.getPackageName(), R.layout.shortcut_cell);
        if (action == null) cell.setViewVisibility(R.id.shortcut_cell, View.INVISIBLE);
        else {
            cell.setImageViewBitmap(R.id.shortcut_cell, icon(context, action, palette, size));
            bind(context, cell, R.id.shortcut_cell, action);
        }
        line.addView(R.id.shortcut_line, cell);
    }

    private static RemoteViews pad(Context context, Palette palette, boolean widget, boolean locked, int padSize) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.shortcut_dpad);
        // Size the ring and its hit targets together, including on Android 9–11.
        int side = pixels(context, padSize);
        views.setViewPadding(R.id.shortcut_pad_size, side, side, 0, 0);
        int margin = pixels(context, widget ? 4 : 1);
        views.setViewPadding(R.id.shortcut_ring, margin, margin, margin, margin);
        views.setImageViewBitmap(R.id.shortcut_ring, dpadArt(context, palette, side - 2 * margin));
        ShortcutLayout.Action[] keys = {
            widget ? ShortcutLayout.Action.POWER : ShortcutLayout.Action.HOME,
            ShortcutLayout.Action.INPUT,
            widget ? ShortcutLayout.Action.BACK : ShortcutLayout.Action.MUTE,
            widget ? ShortcutLayout.Action.HOME : ShortcutLayout.Action.BACK,
            ShortcutLayout.Action.NETFLIX, locked ? ShortcutLayout.Action.POWER : ShortcutLayout.Action.OPEN,
            ShortcutLayout.Action.UP, ShortcutLayout.Action.DOWN, ShortcutLayout.Action.LEFT,
            ShortcutLayout.Action.RIGHT, ShortcutLayout.Action.OK
        };
        int[] ids = {R.id.shortcut_left_top, R.id.shortcut_left_middle, R.id.shortcut_left_bottom, R.id.shortcut_right_top,
            R.id.shortcut_right_middle, R.id.shortcut_right_bottom, R.id.shortcut_up, R.id.shortcut_down,
            R.id.shortcut_left, R.id.shortcut_right, R.id.shortcut_ok};
        for (int i = 0; i < ids.length; i++) {
            if (i < 6) views.setImageViewBitmap(ids[i], icon(context, keys[i], palette, 1));
            bind(context, views, ids[i], keys[i]);
        }
        return views;
    }

    static Bitmap dpadArt(Context context, Palette palette, int size) {
        Bitmap image = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        image.setDensity(context.getResources().getDisplayMetrics().densityDpi);
        Canvas canvas = new Canvas(image);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float c = size / 2f;
        paint.setColor(palette.line());
        canvas.drawCircle(c, c, c, paint);
        paint.setColor(palette.key());
        canvas.drawCircle(c, c, c - pixels(context, 1), paint);
        paint.setColor(palette.accentBackground());
        canvas.drawCircle(c, c, size * .176f, paint);
        float mark = size * .21f;
        Marks.draw(canvas, "ok", palette.text(), c - mark / 2, c - mark / 2, mark);
        paint.setColor(palette.text());
        float outer = size * .168f;
        ButtonStyle.Style art = ButtonStyle.Style.read(Remote.prefs(context));
        for (int direction = 0; direction < 4; direction++) {
            if (art == ButtonStyle.Style.CLASSIC) canvas.drawCircle(c, outer, pixels(context, 2), paint);
            else Marks.draw(canvas, "up", palette.text(), c - mark / 2, outer - mark / 2, mark, art);
            canvas.rotate(90, c, c);
        }
        return image;
    }

    private static Bitmap background(Context context, int color) {
        int size = pixels(context, 76);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        new Canvas(bitmap).drawRoundRect(0, 0, size, size, size / 9f, size / 9f, paint);
        return bitmap;
    }

    private static Bitmap icon(Context context, ShortcutLayout.Action action, Palette palette, int scale) {
        int size = pixels(context, ShortcutLayout.ICON_SIZES[scale]);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean power = action == ShortcutLayout.Action.POWER;
        p.setColor(power ? palette.powerBackground() : palette.key());
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, p);
        Marks.draw(canvas, action.icon, power ? palette.power() : palette.text(),
            size * .20f, size * .20f, size * .60f, ButtonStyle.Style.read(Remote.prefs(context)));
        return bitmap;
    }

    private static int pixels(Context context, float dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
