package io.github.voidpassenger.controllerc6k;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;

import static io.github.voidpassenger.controllerc6k.ShortcutLayout.Action;

/** A user-opened session with only public TV keys. Never dismiss the system keyguard. */
public final class LockPanelActivity extends Activity {
    private Palette colors;
    private ButtonStyle.Style art;
    private int side, diameter;
    private View held;
    private boolean repeating;
    private int pending;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (p, key) -> {
        if (!enabled(this)) finish();
    };

    static boolean enabled(Context context) {
        return Remote.prefs(context).getBoolean("lock_panel", false) && RemoteWidget.lockEnabled(context);
    }

    static Intent intent(Context context) {
        return new Intent(context, LockPanelActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
    }

    static PendingIntent pending(Context context) {
        return PendingIntent.getActivity(context, 643, intent(context),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override protected void attachBaseContext(Context context) {
        super.attachBaseContext(Languages.context(context));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!enabled(this)) { finish(); return; }
        setShowWhenLocked(true);
        Remote.prefs(this).registerOnSharedPreferenceChangeListener(changed);
    }

    @Override protected void onResume() {
        super.onResume();
        if (!enabled(this)) { finish(); return; }
        // The user can change theme, language or transport while this task is paused.
        drawPanel();
    }

    @Override protected void onPause() {
        release();
        super.onPause();
    }

    @Override protected void onDestroy() {
        Remote.prefs(this).unregisterOnSharedPreferenceChangeListener(changed);
        super.onDestroy();
    }

    private void drawPanel() {
        SharedPreferences prefs = Remote.prefs(this);
        colors = Palette.at(prefs.getInt("theme", 0), Palette.Accent.read(prefs));
        art = ButtonStyle.Style.read(prefs);
        int width = Math.min(420, getResources().getConfiguration().screenWidthDp - 24);
        boolean small = getResources().getConfiguration().screenHeightDp < 680;
        side = Math.min(56, Math.max(46, (width - 20) / 6));
        diameter = Math.min(small ? 172 : 222, width - side * 2 - 40);

        ScrollView root = new ScrollView(this);
        root.setFillViewport(true);
        root.setVerticalScrollBarEnabled(false);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x99080a10, 0x65080a10, 0xd0080a10}));
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }
        LinearLayout page = group(false);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(0, dp(8), 0, dp(20));
        root.addView(page, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout clock = group(false);
        clock.setGravity(Gravity.CENTER);
        if (getSystemService(android.app.KeyguardManager.class).isKeyguardLocked())
            clock.addView(glyph("lock", Color.WHITE, 18), box(28, 26));
        TextClock time = new TextClock(this);
        time.setGravity(Gravity.CENTER);
        time.setFormat12Hour("h:mm");
        time.setFormat24Hour("HH:mm");
        time.setTextColor(Color.WHITE);
        time.setTextSize(small ? 42 : 60);
        time.setLetterSpacing(-.045f);
        time.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        time.setIncludeFontPadding(false);
        time.setMaxLines(1);
        time.setAutoSizeTextTypeUniformWithConfiguration(24, small ? 42 : 60, 2,
            android.util.TypedValue.COMPLEX_UNIT_SP);
        clock.addView(time, box(-1, small ? 58 : 78));
        TextClock date = new TextClock(this);
        String pattern = android.text.format.DateFormat.getBestDateTimePattern(
            getResources().getConfiguration().getLocales().get(0), "EEEEddMMMM");
        date.setFormat12Hour(pattern);
        date.setFormat24Hour(pattern);
        date.setGravity(Gravity.CENTER);
        date.setTextColor(0xfff2f2f5);
        date.setTextSize(15);
        date.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        date.setIncludeFontPadding(false);
        clock.addView(date, box(-1, -2));
        clock.setPadding(0, 0, 0, dp(14));
        page.addView(clock, new LinearLayout.LayoutParams(-1, -2, 1));

        LinearLayout card = group(false);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(shape(colors.background(), 34));
        card.setPadding(dp(12), dp(16), dp(12), dp(22));
        page.addView(card, box(width, -2));
        LinearLayout header = group(true);
        header.setPaddingRelative(dp(8), 0, 0, 0);
        ImageView logo = new ImageView(this);
        logo.setImageResource(LauncherIcon.selected(prefs).image(this, colors));
        header.addView(logo, box(42, 42));
        LinearLayout title = group(false);
        title.setPaddingRelative(dp(10), 0, dp(4), 0);
        title.addView(label("C6K Controller", 17, colors.text()));
        Remote.Mode mode = Remote.mode(this);
        LinearLayout transport = group(true);
        transport.addView(glyph(mode == Remote.Mode.IR ? "ir" : "wifi", colors.highlight(), 16), box(18, 20));
        TextView caption = label(getString(mode.label), 13, colors.highlight());
        caption.setPaddingRelative(dp(5), 0, 0, 0);
        transport.addView(caption);
        title.addView(transport);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        View dismiss = glyph("close", colors.muted(), 22);
        dismiss.setContentDescription(getString(R.string.close_panel));
        dismiss.setBackground(ripple(colors.panel()));
        dismiss.setOnClickListener(v -> finish());
        header.addView(dismiss, box(48, 48));
        card.addView(header, box(-1, -2));
        space(card, small ? 16 : 24);
        row(card, Action.INPUT, Action.MUTE, Action.MENU, Action.POWER);
        space(card, small ? 14 : 22);
        LinearLayout navigation = group(true);
        navigation.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        navigation.setGravity(Gravity.CENTER);
        navigation.addView(rocker(Action.CH_UP, Action.CH_DOWN));
        navigation.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        navigation.addView(pad(), box(diameter, diameter));
        navigation.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        navigation.addView(rocker(Action.VOL_UP, Action.VOL_DOWN));
        card.addView(navigation, box(-1, -2));
        space(card, small ? 14 : 22);
        row(card, Action.BACK, Action.NETFLIX, Action.YOUTUBE, Action.HOME);
        setContentView(root);
        root.requestApplyInsets();
    }

    private void row(LinearLayout card, Action... actions) {
        LinearLayout line = group(true);
        for (Action action : actions) {
            FrameLayout slot = new FrameLayout(this);
            View key = key(action);
            key.setBackground(ripple(action == Action.POWER ? colors.powerBackground() : colors.panel()));
            slot.addView(key, new FrameLayout.LayoutParams(dp(side+4), dp(side+4), Gravity.CENTER));
            line.addView(slot, new LinearLayout.LayoutParams(0, -2, 1));
        }
        card.addView(line, box(-1, -2));
    }

    private LinearLayout rocker(Action top, Action bottom) {
        LinearLayout column = group(false);
        column.setGravity(Gravity.CENTER);
        column.setBackground(shape(colors.panel(), 36));
        column.setClipToOutline(true);
        column.addView(key(top), box(side, side + 5));
        View dash = new View(this);
        dash.setBackgroundColor(colors.line());
        column.addView(dash, box(22, 1));
        column.addView(key(bottom), box(side, side + 5));
        return column;
    }

    private FrameLayout pad() {
        FrameLayout pad = new FrameLayout(this);
        ImageView face = new ImageView(this);
        face.setImageBitmap(RemoteWidget.dpadArt(this, colors, dp(diameter)));
        pad.addView(face, new FrameLayout.LayoutParams(-1, -1));
        int rim = Math.round(dp(diameter) * .31f);
        int center = dp(diameter) - 2 * rim;
        target(pad, Action.UP, center, rim, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        target(pad, Action.DOWN, center, rim, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        target(pad, Action.LEFT, rim, center, Gravity.LEFT | Gravity.CENTER_VERTICAL);
        target(pad, Action.RIGHT, rim, center, Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        target(pad, Action.OK, center, center, Gravity.CENTER);
        return pad;
    }

    private void target(FrameLayout pad, Action action, int w, int h, int gravity) {
        View view = new View(this);
        bind(view, action);
        pad.addView(view, new FrameLayout.LayoutParams(w, h, gravity));
    }

    private View key(Action action) {
        View view = glyph(action.icon, action == Action.POWER ? colors.power() : colors.text(), 24);
        bind(view, action);
        return view;
    }

    private void bind(View view, Action action) {
        view.setContentDescription(getString(action.label));
        view.setBackground(ripple(Color.TRANSPARENT));
        view.setOnClickListener(v -> { Remote.vibrate(v); send(action); });
        if (!action.key.repeats()) return;
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN -> {
                    release();
                    held = v;
                    v.setPressed(true);
                    v.setTag(action);
                    v.postDelayed(repeat, 350);
                }
                case MotionEvent.ACTION_UP -> {
                    if (held == v && !repeating) v.performClick();
                    release();
                }
                case MotionEvent.ACTION_MOVE -> {
                    if (event.getX() < 0 || event.getX() >= v.getWidth()
                            || event.getY() < 0 || event.getY() >= v.getHeight()) release();
                }
                case MotionEvent.ACTION_CANCEL -> release();
            }
            return true;
        });
    }

    private void send(Action action) {
        pending++;
        RemoteWidget.sendShortcut(getApplicationContext(), action.key, () -> runOnUiThread(() -> pending--));
    }

    private final Runnable repeat = new Runnable() {
        @Override public void run() {
            if (held == null || !held.isPressed() || !held.isAttachedToWindow()) return;
            if (pending == 0) {
                if (!repeating) Remote.vibrate(held);
                repeating = true;
                send((Action)held.getTag());
            }
            held.postDelayed(this, 145);
        }
    };

    private void release() {
        if (held != null) {
            held.setPressed(false);
            held.removeCallbacks(repeat);
            held = null;
        }
        repeating = false;
    }

    private View glyph(String icon, int ink, int size) {
        return new View(this) {
            @Override protected void onDraw(Canvas c) {
                float d = dp(size);
                Marks.draw(c, icon, ink, (getWidth()-d)/2f, (getHeight()-d)/2f, d, art);
            }
        };
    }

    private LinearLayout group(boolean horizontal) {
        LinearLayout parent = new LinearLayout(this);
        parent.setOrientation(horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        parent.setGravity(Gravity.CENTER_VERTICAL);
        return parent;
    }

    private TextView label(String title, int size, int color) {
        TextView text = new TextView(this);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setText(title);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return text;
    }

    private void space(LinearLayout parent, int height) { parent.addView(new View(this), box(-1, height)); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout.LayoutParams box(int w, int h) {
        return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h));
    }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }
    private RippleDrawable ripple(int background) {
        return new RippleDrawable(ColorStateList.valueOf(colors.pressedTint()), shape(background, 64), shape(Color.WHITE, 64));
    }
}
