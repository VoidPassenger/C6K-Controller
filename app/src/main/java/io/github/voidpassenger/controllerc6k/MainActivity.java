package io.github.voidpassenger.controllerc6k;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class MainActivity extends Activity {
    private static final int NOTIFICATION_PERMISSION = 14;
    private static final int[] THEMES = {R.string.theme_dark, R.string.theme_light, R.string.amoled, R.string.theme_purple};
    static final int CHOOSE_LOGO = 20;
    private AppShelf shelf;
    private UpdatePanel updates;
    private View settingsButton, updateDot;
    private LinearLayout updateCard;
    private TextView updateVersion;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService ir = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private MagiConnect wifi;
    private Palette palette;
    private ButtonStyle keys;
    private FrameLayout root;
    private ScrollView settingsScroll;
    private TextView tvTitle;
    private boolean reconnecting, resumed;
    private LinearLayout connecting;
    private int retryDelay = 3000;
    private final Runnable retryWifi = this::reconnectWifi;
    private final Runnable wifiStatus = this::wifiChanged;
    private ConnectionIndicator modeIndicator;
    private Remote.Mode mode;
    private BottomSheet sheet;
    private int sheetInset;
    private String sheetPage = "";
    private boolean settings;
    private boolean systemTouchEnabled;
    private boolean welcome;
    private boolean sendingWifi;
    private TvSync sync;
    private boolean syncIntro;
    private long backTime;
    private int uiWidth;
    private volatile boolean holdingPower;

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(Languages.context(base));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = Remote.prefs(this);
        Languages.initialize(this);
        updates = new UpdatePanel(this, state);
        shelf = new AppShelf(this, state);
        int theme = prefs.getInt("theme", 0);
        if (theme == Palette.PURPLE && !prefs.getBoolean("purple_accent_set", false)) {
            // Apply the new default once on upgrades. Preserve existing custom choices.
            SharedPreferences.Editor migration = prefs.edit().putBoolean("purple_accent_set", true);
            if (Palette.Accent.read(prefs) == Palette.Accent.RED)
                migration.putString("ui_accent", Palette.Accent.VIOLET.name());
            migration.apply();
        }
        updateLauncherIcon(theme);
        wifi = MagiConnect.get(this);
        sync = new TvSync(this, wifi, prefs);
        mode = Remote.mode(this);
        if (prefs.contains("bt_host") || prefs.contains("double_back") || !mode.name().equals(prefs.getString("mode", mode.name()))) {
            prefs.edit().remove("bt_host").remove("double_back").putString("mode", mode.name()).apply();
        }
        welcome = !prefs.getBoolean("welcome_seen", false);
        syncIntro = welcome && state != null && state.getBoolean("sync_intro");
        settings = state != null && state.getBoolean("settings") && !welcome;
        render();
        acceptWidgetKey(getIntent());
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("settings", settings);
        out.putBoolean("sync_intro", syncIntro);
        updates.saveState(out);
        shelf.saveState(out);
        super.onSaveInstanceState(out);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        acceptWidgetKey(intent);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        wifi.observe(wifiStatus);
        if (!welcome) {
            RemoteWidget.refresh(this);
            sync.resume();
            updates.automatic();
        }
        if (settings && sheet == null && systemTouchEnabled != Remote.touchEnabled(this)) render();
        String issue = prefs.getString("ir_shortcut_error", null);
        if (issue != null && sheet == null && !welcome) {
            prefs.edit().remove("ir_shortcut_error").apply();
            irWarning(issue);
        }
        reconnectWifi();
        updateHeader();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !welcome && updates != null) updates.screenReady();
    }

    @Override protected void onPause() {
        resumed = false;
        updates.pause();
        wifi.removeObserver(wifiStatus);
        main.removeCallbacks(retryWifi);
        holdingPower = false;
        super.onPause();
    }

    @Override protected void onDestroy() {
        sync.dispose();
        updates.dispose();
        main.removeCallbacksAndMessages(null);
        ir.shutdown();
        super.onDestroy();
    }

    private void acceptWidgetKey(Intent intent) {
        String key = intent.getStringExtra(RemoteWidget.EXTRA_KEY);
        intent.removeExtra(RemoteWidget.EXTRA_KEY);
        ComponentName component = intent.getComponent();
        if (key == null || welcome || component == null
                || !RemoteWidget.SHORTCUT_ALIAS.equals(component.getClassName())) return;
        Remote.Key action = Remote.Key.valueOf(key);
        Remote.vibrate(this);
        send(action, false);
    }

    private void render() {
        int theme = prefs.getInt("theme", 0);
        palette = Palette.at(theme, Palette.Accent.read(prefs));
        keys = new ButtonStyle(prefs, palette);
        settingsButton = updateDot = null;
        updateCard = null;
        updateVersion = null;
        tvTitle = null;
        modeIndicator = null;
        root = new FrameLayout(this);
        root.setClipToPadding(false);
        boolean control = !welcome && !settings;
        boolean borderless = control && prefs.getBoolean("borderless", false);
        boolean extended = control && prefs.getBoolean("extend_control", true);
        root.setBackgroundColor(control && !borderless ? Palette.header(theme) : palette.background());
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        boolean lightTheme = palette.light();
        boolean light = control && !borderless ? !Palette.darkHeader(theme) : lightTheme;
        ScrollView scroll = new ScrollView(this);
        int previousScroll = settingsScroll == null ? 0 : settingsScroll.getScrollY();
        settingsScroll = settings ? scroll : null;
        if (settings && previousScroll > 0) scroll.post(() -> scroll.scrollTo(0, previousScroll));
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        FrameLayout.LayoutParams viewport = new FrameLayout.LayoutParams(-1, -1);
        root.addView(scroll, viewport);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets system = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                Insets ime = insets.getInsets(WindowInsets.Type.ime());
                view.setPadding(system.left, system.top, system.right, Math.max(system.bottom, ime.bottom));
                sheetInset = ime.bottom > system.bottom ? 0 : system.bottom;
                if (sheet != null) sheet.updateBottomInset(sheetInset);
                if (extended && viewport.bottomMargin != -system.bottom) {
                    viewport.bottomMargin = -system.bottom;
                    scroll.requestLayout();
                }
                return insets;
            });
            FrameLayout pageRoot = root;
            pageRoot.post(() -> {
                if (root != pageRoot || !pageRoot.isAttachedToWindow()) return;
                WindowInsetsController controller = pageRoot.getWindowInsetsController();
                if (controller != null) {
                    int bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    int appearance = light ? WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS : 0;
                    if ((extended || sheet != null) ? lightTheme : light) appearance |= WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    controller.setSystemBarsAppearance(appearance, bars);
                }
            });
        } else {
            getWindow().setNavigationBarColor(extended || borderless || !control ? palette.background() : Palette.header(theme));
            getWindow().getDecorView().setSystemUiVisibility((light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0)
                | ((extended ? lightTheme : light) ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        }
        setContentView(root);
        int available = getResources().getConfiguration().screenWidthDp;
        uiWidth = Math.min(440, available);
        LinearLayout page = column();
        if (control) page.setGravity(Gravity.CENTER_HORIZONTAL);
        else page.setPadding(dp(17), dp(8), dp(17), dp(22));
        scroll.addView(page, new FrameLayout.LayoutParams(control ? -1 : dp(uiWidth), -2,
            Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        if (welcome) welcome(page);
        else if (settings) settings(page);
        else controller(page, extended, borderless);
        updateIndicators();
        root.requestApplyInsets();
    }

    private void welcome(LinearLayout page) {
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(22), dp(12), dp(22), dp(18));
        boolean small = getResources().getConfiguration().screenHeightDp < 700;
        welcomeGap(page, 6, .45f);
        LinearLayout brand = row();
        ImageView symbol = new ImageView(this);
        symbol.setImageResource(LauncherIcon.selected(prefs).image(this, palette));
        brand.addView(symbol, new LinearLayout.LayoutParams(dp(38), dp(38)));
        TextView name = label("C6K Controller", 19, palette.text(), true);
        name.setLetterSpacing(-.025f);
        name.setPaddingRelative(dp(10), 0, 0, 0);
        brand.addView(name);
        page.addView(brand, new LinearLayout.LayoutParams(-2, -2));

        if (syncIntro) { sync.intro(page, small); return; }
        welcomeGap(page, 12, .8f);
        ImageView art = new ImageView(this);
        art.setImageResource(R.drawable.welcome_scene);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int height = Math.min(small ? 154 : 252, (uiWidth - 44) * 264 / 360);
        page.addView(art, new LinearLayout.LayoutParams(-1, dp(height)));
        if (ValueAnimator.areAnimatorsEnabled()) {
            // Start on the first drawn frame, even when the activity is still being created.
            android.view.animation.AnimationSet enter = new android.view.animation.AnimationSet(true);
            enter.addAnimation(new android.view.animation.TranslateAnimation(0, 0, dp(14), 0));
            enter.addAnimation(new android.view.animation.AlphaAnimation(.6f, 1f));
            enter.setDuration(480);
            enter.setInterpolator(new android.view.animation.DecelerateInterpolator());
            art.startAnimation(enter);
        }

        welcomeGap(page, 16, .65f);
        TextView title = label(getString(R.string.welcome), small ? 32 : 36, palette.text(), true);
        title.setTypeface(Typeface.create(Typeface.DEFAULT, 750, false));
        title.setLetterSpacing(-.04f);
        title.setAccessibilityHeading(true);
        title.setGravity(Gravity.CENTER);
        page.addView(title);
        TextView description = label(getString(R.string.welcome_text), 16, palette.muted(), false);
        description.setGravity(Gravity.CENTER);
        description.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED);
        description.setLineSpacing(dp(3), 1);
        description.setPadding(0, dp(10), 0, 0);
        page.addView(description, new LinearLayout.LayoutParams(dp(Math.min(uiWidth - 48, 300)), -2));

        welcomeGap(page, small ? 14 : 22, .8f);
        LinearLayout modes = row();
        for (Remote.Mode transport : Remote.Mode.values()) {
            if (modes.getChildCount() > 0) {
                View divider = new View(this);
                divider.setBackgroundColor(palette.line());
                modes.addView(divider, new LinearLayout.LayoutParams(dp(1), dp(36)));
            }
            LinearLayout modeView = column();
            modeView.setGravity(Gravity.CENTER_HORIZONTAL);
            String mark = switch (transport) { case IR -> "ir"; case WIFI -> "wifi"; };
            modeView.addView(icon(mark, palette.highlight(), 26), new LinearLayout.LayoutParams(dp(32), dp(32)));
            TextView caption = label(getString(transport.label), uiWidth < 350 ? 12 : 13, palette.text(), true);
            caption.setGravity(Gravity.CENTER);
            caption.setPadding(0, dp(7), 0, 0);
            modeView.addView(caption);
            modes.addView(modeView, new LinearLayout.LayoutParams(0, -2, 1));
        }
        page.addView(modes);
        welcomeGap(page, small ? 16 : 24, 1.2f);

        LinearLayout language = row();
        language.setBackground(button(palette.panel(), 24, palette.line()));
        language.setMinimumHeight(dp(52));
        language.setPaddingRelative(dp(16), dp(9), dp(14), dp(9));
        language.addView(icon("language", palette.highlight(), 21), new LinearLayout.LayoutParams(dp(24), dp(24)));
        String selected = Languages.selection(this);
        TextView languageName = label(selected, 15, palette.text(), true);
        languageName.setPaddingRelative(dp(12), 0, dp(8), 0);
        language.addView(languageName, new LinearLayout.LayoutParams(0, -2, 1));
        Icon more = icon("right", palette.muted(), 16);
        more.setRotation(90);
        language.addView(more, new LinearLayout.LayoutParams(dp(22), dp(22)));
        click(language, Languages.selectedTag(this).isEmpty() ? selected
            : getString(R.string.language) + ", " + selected, this::languageSheet);
        page.addView(language, new LinearLayout.LayoutParams(-1, -2));
        spacer(page, 10);

        LinearLayout start = row();
        start.setBackground(button(palette.action(), 30, 0));
        start.setGravity(Gravity.CENTER);
        start.setMinimumHeight(dp(58));
        start.setPadding(dp(18), dp(10), dp(18), dp(10));
        start.addView(label(getString(R.string.next_step), 17, Color.WHITE, true));
        Icon arrow = icon("back", Color.WHITE, 22);
        arrow.setRotation(180);
        LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(dp(24), dp(24));
        arrowParams.setMarginStart(dp(10));
        start.addView(arrow, arrowParams);
        page.addView(start, new LinearLayout.LayoutParams(-1, -2));
        click(start, getString(R.string.next_step), () -> {
            syncIntro = true;
            render();
        });
    }

    void enterRemote() {
        welcome = false;
        syncIntro = false;
        prefs.edit().putBoolean("welcome_seen", true).apply();
        render();
        reconnectWifi();
        RemoteWidget.refresh(this);
        updates.automatic();
    }

    void syncChanged() {
        if (sheet != null) sheet.closeImmediately();
        if (welcome || settings) render();
    }

    void openAppLink(Remote.App app) { sync.launch(app); }

    void welcomeGap(LinearLayout page, int minHeight, float weight) {
        page.addView(new android.widget.Space(this), new LinearLayout.LayoutParams(-1, dp(minHeight), weight));
    }

    private void controller(LinearLayout page, boolean extended, boolean borderless) {
        FrameLayout head = new FrameLayout(this);
        page.addView(head, new LinearLayout.LayoutParams(dp(uiWidth - 24), dp(62)));
        int headerInk = borderless ? palette.text() : Palette.darkHeader(prefs.getInt("theme", 0)) ? Color.WHITE : 0xff171717;
        settingsButton = addHeaderButton(head, "settings", headerInk, getString(R.string.app_settings), Gravity.START,
            () -> { settings = true; render(); });
        updateDot = new View(this);
        updateDot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int header = borderless ? palette.background() : Palette.header(prefs.getInt("theme", 0));
        GradientDrawable dot = shape(palette.action(), 7, 0);
        dot.setStroke(dp(2), header);
        updateDot.setBackground(dot);
        FrameLayout.LayoutParams spot = new FrameLayout.LayoutParams(dp(13), dp(13), Gravity.START | Gravity.TOP);
        spot.setMarginStart(dp(29));
        spot.topMargin = dp(12);
        head.addView(updateDot, spot);
        FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER);
        titleParams.setMarginStart(dp(52));
        titleParams.setMarginEnd(dp(52));
        tvTitle = label("", 19, headerInk, true);
        tvTitle.setSingleLine(true);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        tvTitle.setGravity(Gravity.CENTER);
        head.addView(tvTitle, titleParams);

        LinearLayout shell = column();
        int side = dp(extended ? 20 : 8);
        shell.setPadding(side, dp(20), side, dp(20));
        shell.setOnApplyWindowInsetsListener((view, insets) -> {
            int bottom = extended && Build.VERSION.SDK_INT >= 30
                ? insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()).bottom : 0;
            view.setPadding(side, dp(20), side, dp(20) + bottom);
            return insets;
        });
        GradientDrawable surface = shape(palette.background(), 0, 0);
        float radius = dp(34);
        if (extended) surface.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        else surface.setCornerRadius(radius);
        if (!borderless) shell.setBackground(surface);
        shell.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams shellLayout = new LinearLayout.LayoutParams(extended ? -1 : dp(uiWidth - 24), -2, 1);
        if (!extended) shellLayout.bottomMargin = dp(14);
        page.addView(shell, shellLayout);

        modeIndicator = new ConnectionIndicator(headerInk);
        modeIndicator.setBackground(new RippleDrawable(ColorStateList.valueOf(0x227f7f7f), null, shape(Color.WHITE, 24, 0)));
        head.addView(modeIndicator, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END | Gravity.CENTER_VERTICAL));
        click(modeIndicator, getString(R.string.switch_mode), () -> {
            if (mode == Remote.Mode.IR) {
                ConnectionIndicator indicator = modeIndicator;
                indicator.flash();
                indicator.postDelayed(() -> {
                    if (modeIndicator == indicator && indicator.isAttachedToWindow() && sheet == null) connectionSheet();
                }, 235);
            } else connectionSheet();
        });
        View power = keyTile(Remote.Key.POWER, getString(R.string.power));
        controlRow(shell, tile("apps", getString(R.string.app_button), this::appsSheet), keyTile(Remote.Key.MUTE, getString(R.string.mute)), power);
        updateHeader();
        flexibleSpace(shell, 8, 1);
        View input = mode == Remote.Mode.WIFI ? tile("input", getString(R.string.inputs), this::inputsSheet)
            : keyTile(Remote.Key.INPUT, getString(R.string.inputs));
        View menu = keyTile(Remote.Key.MENU, getString(R.string.menu));
        if (mode == Remote.Mode.WIFI) controlRow(shell, input, tile("keyboard", getString(R.string.keyboard), this::keyboardSheet), menu);
        else pairRow(shell, input, menu);

        flexibleSpace(shell, 12, 2);
        LinearLayout navigation = row();
        navigation.setGravity(Gravity.CENTER);
        shell.addView(navigation, new LinearLayout.LayoutParams(-1, -2));
        int height = getResources().getConfiguration().screenHeightDp;
        int reserve = (prefs.getBoolean("button_labels", false) ? 645 : 532) + 7 * (keys.size(48) - 48);
        int padSize = Math.min(uiWidth - 80, Math.max(152, Math.min(keys.size(232), height - reserve)));
        addPad(navigation, padSize);
        flexibleSpace(shell, 12, 2);

        pairRow(shell, keyTile(Remote.Key.BACK, getString(R.string.back)), keyTile(Remote.Key.HOME, getString(R.string.home)));
        View assistant = keyTile(Remote.Key.ASSISTANT, getString(R.string.assistant));
        FrameLayout voiceRow = new FrameLayout(this);
        voiceRow.addView(assistant, new FrameLayout.LayoutParams(dp(158), -2, Gravity.CENTER));
        shell.addView(voiceRow);
        View tvSettings = mode == Remote.Mode.WIFI
            ? tile("settings", getString(R.string.short_settings), () -> sendWifi("223>>OPEN>>com.android.tv.settings", false))
            : keyTile(Remote.Key.SETTINGS, getString(R.string.short_settings));
        tvSettings.setContentDescription(getString(Remote.Key.SETTINGS.label));
        View liveTv = mode == Remote.Mode.WIFI
            ? tile("tv", getString(R.string.live_tv), () -> sendWifi("269>>2>>" + Remote.INPUTS[0].id(), false))
            : keyTile(Remote.Key.TV, getString(R.string.live_tv));
        pairRow(shell, tvSettings, liveTv);
        flexibleSpace(shell, 14, 1);

        LinearLayout lower = row();
        // Physical order stays fixed when Android mirrors a right-to-left locale.
        lower.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        addRockerColumn(lower, getString(R.string.channel), Remote.Key.CH_UP, Remote.Key.CH_DOWN);
        LinearLayout extras = column();
        extras.setGravity(Gravity.CENTER);
        extras.addView(mode == Remote.Mode.WIFI ? tile("123", getString(R.string.numbers), this::numbersSheet)
            : keyTile(Remote.Key.NUMBERS, getString(R.string.numbers)));
        spacer(extras, 8);
        extras.addView(keyTile(Remote.Key.INFO, getString(R.string.short_info)));
        addCell(lower, extras, -2, true);
        addRockerColumn(lower, getString(R.string.volume), Remote.Key.VOL_UP, Remote.Key.VOL_DOWN);
        shell.addView(lower, new LinearLayout.LayoutParams(dp(uiWidth - 40), -2));
    }

    private View addHeaderButton(FrameLayout head, String mark, int ink, String description, int side, Runnable action) {
        Icon icon = icon(mark, ink, 22);
        icon.setBackground(new RippleDrawable(ColorStateList.valueOf(0x227f7f7f), null, shape(Color.WHITE, 24, 0)));
        click(icon, description, action);
        head.addView(icon, new FrameLayout.LayoutParams(dp(48), dp(48), side | Gravity.CENTER_VERTICAL));
        return icon;
    }

    private void pairRow(LinearLayout page, View left, View right) {
        LinearLayout line = row();
        addCell(line, left, -2, true);
        addCell(line, new View(this), 0, true);
        addCell(line, right, -2, false);
        page.addView(line, new LinearLayout.LayoutParams(dp(uiWidth - 40), -2));
    }

    private void controlRow(LinearLayout page, View left, View middle, View right) {
        LinearLayout line = row();
        addCell(line, left, -2, true);
        addCell(line, middle, -2, true);
        addCell(line, right, -2, false);
        page.addView(line, new LinearLayout.LayoutParams(dp(uiWidth - 40), -2));
    }

    private void addRockerColumn(LinearLayout lower, String title, Remote.Key up, Remote.Key down) {
        LinearLayout column = column();
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        addCell(lower, column, -2, lower.getChildCount() == 0);
        if (prefs.getBoolean("button_labels", false)) {
            TextView heading = label(title, 12, palette.muted(), true);
            heading.setGravity(Gravity.CENTER);
            column.addView(heading, new LinearLayout.LayoutParams(-1, dp(18)));
        }
        column.addView(rocker(up, down), new LinearLayout.LayoutParams(dp(keys.size(48)), dp(keys.size(106))));
    }


    private void flexibleSpace(LinearLayout parent, int minHeight, float weight) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(-1, dp(minHeight), weight));
    }


    private void addPad(LinearLayout host, int diameter) {
        int pixels = dp(diameter);
        FrameLayout pad = new FrameLayout(this) {
            final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                super.onDraw(c);
                float center = getWidth() / 2f;
                paint.setColor(palette.line()); paint.setStrokeWidth(dp(1));
                float inner = center * .83f, outer = center * .95f;
                for (int i = 0; i < 4; i++) {
                    double angle = Math.PI / 4 + i * Math.PI / 2;
                    float x = (float) Math.cos(angle), y = (float) Math.sin(angle);
                    c.drawLine(center + x * inner, center + y * inner,
                        center + x * outer, center + y * outer, paint);
                }
            }
        };
        pad.setBackground(shape(keys.inverted ? keys.fill() : palette.key(), keys.radius(diameter), keys.stroke()));
        pad.setClipToOutline(true);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(pixels, pixels);
        layout.setMarginStart(dp(8));
        layout.setMarginEnd(dp(8));
        host.addView(pad, layout);
        int rim = Math.round(pixels * .30f);
        addPadKey(pad, Remote.Key.UP, pixels, rim, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        addPadKey(pad, Remote.Key.DOWN, pixels, rim, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        addPadKey(pad, Remote.Key.LEFT, rim, pixels - rim * 2, Gravity.CENTER_VERTICAL | Gravity.START);
        addPadKey(pad, Remote.Key.RIGHT, rim, pixels - rim * 2, Gravity.CENTER_VERTICAL | Gravity.END);
        int center = Math.round(pixels * .38f);
        addPadKey(pad, Remote.Key.OK, center, center, Gravity.CENTER);
    }

    private void addPadKey(FrameLayout pad, Remote.Key key, int width, int height, int gravity) {
        boolean ok = key == Remote.Key.OK;
        String mark = ok ? "ok" : keys.style == ButtonStyle.Style.CLASSIC ? "dot" : key == Remote.Key.LEFT ? "chevron_left"
            : key == Remote.Key.RIGHT ? "right" : key.icon;
        Icon view = keyIcon(mark, ok && !keys.inverted ? palette.accentInk() : keys.ink(), ok ? 31 : 19);
        if (ok) view.setBackground(button(keys.center(), keys.radius(width / getResources().getDisplayMetrics().density), 0));
        else {
            GradientDrawable highlight = shape(keys.center(), 100, 0);
            highlight.setSize(dp(35), dp(35));
            StateListDrawable press = new StateListDrawable();
            press.addState(new int[]{android.R.attr.state_pressed}, highlight);
            press.addState(new int[0], new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            android.graphics.drawable.LayerDrawable spot = new android.graphics.drawable.LayerDrawable(new Drawable[]{press});
            spot.setLayerSize(0, dp(35), dp(35));
            spot.setLayerGravity(0, Gravity.CENTER);
            view.setBackground(spot);
        }
        bind(view, key);
        pad.addView(view, new FrameLayout.LayoutParams(width, height, gravity));
    }

    private LinearLayout rocker(Remote.Key top, Remote.Key bottom) {
        LinearLayout frame = column();
        frame.setBackground(shape(keys.fill(), keys.radius(keys.size(48)), keys.stroke()));
        frame.setClipToOutline(true);
        int mark = top == Remote.Key.VOL_UP ? 22 : 20;
        Icon upper = keyIcon(top.icon, keys.ink(), mark);
        upper.setBackground(button(Color.TRANSPARENT, keys.radius(keys.size(48)), 0));
        bind(upper, top);
        frame.addView(upper, new LinearLayout.LayoutParams(-1, 0, 1));
        View divider = new View(this);
        divider.setBackgroundColor(keys.stroke());
        LinearLayout.LayoutParams separator = new LinearLayout.LayoutParams(dp(19), dp(1));
        separator.gravity = Gravity.CENTER_HORIZONTAL;
        frame.addView(divider, separator);
        Icon lower = keyIcon(bottom.icon, keys.ink(), mark);
        lower.setBackground(button(Color.TRANSPARENT, keys.radius(keys.size(48)), 0));
        bind(lower, bottom);
        frame.addView(lower, new LinearLayout.LayoutParams(-1, 0, 1));
        return frame;
    }

    private void updateHeader() {
        if (tvTitle == null) return;
        String name = "TCL C6K";
        boolean connected = false;
        switch (mode) {
            case WIFI -> {
                MagiConnect.Device current = wifi.device();
                if (current != null) name = current.name();
                connected = wifi.live();
            }
            case IR -> connected = Remote.hasIr(this);
        }
        tvTitle.setText(name);
        modeIndicator.update(connected);
    }

    private void wifiChanged() {
        if (!resumed || welcome || mode != Remote.Mode.WIFI) return;
        updateHeader();
        main.removeCallbacks(retryWifi);
        if (wifi.live()) {
            retryDelay = 3000;
            sync.resume();
        } else if (wifi.device() != null && connecting == null && !reconnecting) {
            main.postDelayed(retryWifi, retryDelay);
            retryDelay = Math.min(60000, retryDelay * 2);
        }
    }

    private void reconnectWifi() {
        if (!resumed || welcome || mode != Remote.Mode.WIFI || wifi.device() == null
                || connecting != null || reconnecting) return;
        main.removeCallbacks(retryWifi);
        reconnecting = true;
        boolean wasLive = wifi.live();
        wifi.reconnect((device, error) -> {
            reconnecting = false;
            if (!resumed || isDestroyed() || mode != Remote.Mode.WIFI) return;
            updateHeader();
            if (device != null && !wasLive) showConnected(device);
            if (!wifi.live()) wifiChanged();
        });
    }

    private void showConnected(MagiConnect.Device device) {
        if (mode == Remote.Mode.WIFI) toast(getString(R.string.connected_to, device.name()));
    }

    private void switchMode(Remote.Mode next) {
        if (mode != next) {
            if (next == Remote.Mode.IR) {
                main.removeCallbacks(retryWifi);
                wifi.cancelConnect();
            }
            mode = next;
            prefs.edit().putString("mode", mode.name()).apply();
            if (sheet != null) sheet.closeImmediately();
            render();
            RemoteWidget.refresh(this);
            reconnectWifi();
        }
        if (mode == Remote.Mode.WIFI && wifi.device() == null) wifiSheet();
        else closeSheet();
    }

    private void connectionSheet() {
        LinearLayout body = openSheet(getString(R.string.connection_mode), "connection");
        item(body, getString(R.string.ir), getString(R.string.phone_ir), "ir", mode == Remote.Mode.IR,
            () -> switchMode(Remote.Mode.IR));
        item(body, "Wi‑Fi", wifi.device() == null ? getString(R.string.find_tv) : wifi.device().name(),
            "wifi", mode == Remote.Mode.WIFI, () -> {
                if (mode == Remote.Mode.WIFI) wifiSheet();
                else switchMode(Remote.Mode.WIFI);
            });
        item(body, getString(R.string.sync_title), sync.description(), "tv", false, sync::manage);
        if (LockPanelActivity.enabled(this))
            item(body, getString(R.string.panel_open), null, "lock", false, this::showPanel);
    }

    private void wifiSheet() {
        LinearLayout body = openSheet(getString(R.string.tvs), "wifi");
        TextView message = paragraph(body, getString(R.string.scanning));
        MagiConnect.Device saved = wifi.device();
        LinearLayout savedRow = column();
        if (saved != null) {
            body.addView(savedRow, new LinearLayout.LayoutParams(-1, -2));
            item(savedRow, saved.name(), saved.ip(), "wifi", wifi.live(), () -> {
                if (wifi.live() && saved == wifi.device()) closeSheet();
                else connectWifi(saved);
            });
        }
        LinearLayout results = column();
        body.addView(results, new LinearLayout.LayoutParams(-1, -2));
        link(body, getString(R.string.enter_ip), this::manualIp);
        link(body, getString(R.string.use_ir), () -> switchMode(Remote.Mode.IR));
        if (saved != null) link(body, getString(R.string.wifi_forget), () -> {
            LinearLayout confirm = openSheet(getString(R.string.wifi_forget), "wifi_forget");
            paragraph(confirm, getString(R.string.wifi_forget_info, saved.name()));
            link(confirm, getString(R.string.wifi_forget), () -> {
                wifi.forget();
                updateHeader();
                RemoteWidget.refresh(this);
                wifiSheet();
            });
            link(confirm, getString(R.string.cancel), this::wifiSheet);
        });
        TextView retry = link(body, getString(R.string.scan_again), this::wifiSheet);
        retry.setEnabled(false);
        retry.setAlpha(.55f);
        wifi.scan((devices, error) -> {
            if (!sheetBodyVisible(body)) return;
            message.setText(devices == null || devices.isEmpty()
                ? getString(R.string.no_tvs)
                : getString(R.string.confirm_tv));
            if (devices != null) for (MagiConnect.Device device : devices) {
                if (saved != null && saved.ip().equals(device.ip()) && wifi.live()
                        && saved == wifi.device()) continue;
                // A discovered address replaces, rather than hides behind, a stale row.
                if (saved != null && (saved.ip().equals(device.ip()) || saved.priority(device) == 2))
                    savedRow.setVisibility(View.GONE);
                item(results, device.name(), device.ip(), "tv", false, () -> connectWifi(device));
            }
            retry.setEnabled(true);
            retry.setAlpha(1);
        });
    }

    private void manualIp() {
        LinearLayout body = openSheet(getString(R.string.tv_ip), "ip");
        paragraph(body, getString(R.string.ip_help));
        EditText field = field("192.168.1.100", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        body.addView(field, new LinearLayout.LayoutParams(-1, dp(56)));
        Runnable connect = () -> {
            String ip = field.getText().toString().trim();
            hideKeyboard(field);
            connectWifi(new MagiConnect.Device(ip, "TCL C6K"));
        };
        link(body, getString(R.string.connect_tv), connect);
        field.setOnEditorActionListener((v, id, event) -> { connect.run(); return true; });
        showKeyboard(field);
    }

    private void connectWifi(MagiConnect.Device device) {
        LinearLayout body = openSheet(device.name(), "wifi_wait");
        TextView feedback = paragraph(body, getString(R.string.connecting));
        connecting = body;
        main.removeCallbacks(retryWifi);
        TextView cancel = link(body, getString(R.string.cancel), this::closeSheet);
        wifi.connect(device, (target, error) -> {
            if (isDestroyed() || connecting != body) return;
            connecting = null;
            cancel.setVisibility(View.GONE);
            if (error == null) {
                updateHeader();
                showConnected(target);
                RemoteWidget.refresh(this);
                if (sheetBodyVisible(body)) closeSheet();
            } else if (sheetBodyVisible(body)) {
                feedback.setText(error);
                link(body, getString(R.string.scan), this::wifiSheet);
                link(body, getString(R.string.use_ir), () -> switchMode(Remote.Mode.IR));
            }
        });
    }

    private void numbersSheet() {
        LinearLayout body = openSheet(null, "numbers");
        spacer(body, 6);
        String[] names = {"1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", "OK"};
        int[] codes = {1, 2, 3, 4, 5, 6, 7, 8, 9, 266, 10, 15};
        for (int row = 0; row < 4; row++) {
            LinearLayout line = row();
            for (int column = 0; column < 3; column++) {
                int at = row * 3 + column;
                int d = keys.size(55);
                TextView key = pill(names[at], keys.inverted ? keys.fill() : palette.key(), keys.ink(), keys.size(23));
                key.setBackground(button(keys.inverted ? keys.fill() : palette.key(), keys.radius(d), 0));
                click(key, names[at], () -> sendWifi("149>>" + codes[at], false));
                FrameLayout cell = new FrameLayout(this);
                cell.addView(key, new FrameLayout.LayoutParams(dp(d), dp(d), Gravity.CENTER));
                addCell(line, cell, d + 11, column < 2);
            }
            body.addView(line);
        }
    }

    private void appsSheet() { appsSheet(false); }

    private void appsSheet(boolean edit) { shelf.show(edit); }

    void launchApp(Remote.App app) {
        if (mode == Remote.Mode.IR && app.key() == null) {
            LinearLayout body = openSheet(getString(R.string.needs_wifi), "app_wifi");
            paragraph(body, getString(R.string.no_ir_key, app.name()));
            if (TvProtocol.link(app) != null) link(body, getString(R.string.sync_launch), () -> sync.launch(app));
            link(body, wifi.device() == null ? getString(R.string.connect_tv) : getString(R.string.open_wifi), () -> {
                switchMode(Remote.Mode.WIFI);
                if (wifi.device() != null) launchApp(app);
            });
            return;
        }
        closeSheet();
        toast(getString(R.string.opening, app.name()));
        if (mode == Remote.Mode.WIFI) sendWifi("223>>OPEN>>" + app.id(), false);
        else send(app.key(), false);
    }

    void switchToWifi() { switchMode(Remote.Mode.WIFI); }

    boolean usingWifi() { return mode == Remote.Mode.WIFI; }

    private void inputsSheet() {
        LinearLayout body = openSheet(null, "inputs");
        TextView loading = paragraph(body, getString(R.string.loading_inputs));
        wifi.inputs((inputs, error) -> {
            if (!sheetBodyVisible(body)) return;
            body.removeView(loading);
            if (error != null) {
                paragraph(body, getString(R.string.no_inputs_list));
            } else {
                if (inputs.isEmpty()) paragraph(body, getString(R.string.no_inputs));
                for (int i = 0; i < inputs.size(); i += 2) {
                    LinearLayout line = row();
                    addCell(line, inputTile(inputs.get(i)), 72, true);
                    addCell(line, i + 1 < inputs.size() ? inputTile(inputs.get(i + 1)) : new View(this), 72, false);
                    body.addView(line);
                    spacer(body, 6);
                }
            }
            link(body, getString(R.string.open_inputs), () -> { closeSheet(); send(Remote.Key.INPUT, false); });
        });
    }

    private View inputTile(Remote.Input input) {
        String name = Remote.inputName(this, input);
        LinearLayout tile = column();
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(button(input.selected() ? palette.accentBackground() : palette.panel(), 14, palette.line()));
        tile.addView(icon(Remote.INPUT_ICONS[Remote.inputIconIndex(this, input)], palette.text(), 24),
            new LinearLayout.LayoutParams(-1, dp(30)));
        TextView caption = label(name, 14, palette.text(), true);
        caption.setGravity(Gravity.CENTER);
        caption.setMaxLines(1);
        caption.setEllipsize(TextUtils.TruncateAt.END);
        caption.setPadding(dp(7), 0, dp(7), 0);
        tile.addView(caption, new LinearLayout.LayoutParams(-1, -2));
        click(tile, input.selected() ? getString(R.string.current_input, name) : name,
            () -> { closeSheet(); sendWifi("269>>2>>" + input.id(), false); });
        tile.setOnLongClickListener(v -> { editInput(input, this::inputsSheet); return true; });
        return tile;
    }

    private void inputPreferences() {
        LinearLayout body = openSheet(getString(R.string.custom_inputs), "input_preferences");
        for (Remote.Input input : Remote.INPUTS) {
            item(body, Remote.inputName(this, input), input.defaultName(this), Remote.INPUT_ICONS[Remote.inputIconIndex(this, input)],
                false, () -> editInput(input, this::inputPreferences));
        }
    }

    private void editInput(Remote.Input input, Runnable done) {
        LinearLayout body = openSheet(input.defaultName(this), "edit_input");
        EditText name = field(input.defaultName(this), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        String nameKey = "input_name:" + input.key();
        String iconKey = "input_icon:" + input.key();
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(28)});
        name.setText(prefs.getString(nameKey, ""));
        body.addView(name, new LinearLayout.LayoutParams(-1, dp(50)));
        LinearLayout icons = column();
        body.addView(icons);
        int[] selection = {Remote.inputIconIndex(this, input)};
        View[] options = new View[Remote.INPUT_ICONS.length];
        for (int y = 0; y < 2; y++) {
            LinearLayout line = row();
            for (int x = 0; x < 3; x++) {
                int index = y * 3 + x;
                LinearLayout option = column();
                option.setGravity(Gravity.CENTER);
                option.setBackground(button(selection[0] == index ? palette.accentBackground() : palette.panel(), 14, palette.line()));
                option.addView(icon(Remote.INPUT_ICONS[index], palette.text(), 21), new LinearLayout.LayoutParams(-1, dp(29)));
                TextView caption = label(getString(Remote.INPUT_ICON_LABELS[index]), 12, palette.text(), true);
                caption.setGravity(Gravity.CENTER);
                option.addView(caption, new LinearLayout.LayoutParams(-1, -2));
                options[index] = option;
                click(option, getString(Remote.INPUT_ICON_LABELS[index]), () -> {
                    options[selection[0]].setBackground(button(palette.panel(), 14, palette.line()));
                    selection[0] = index;
                    option.setBackground(button(palette.accentBackground(), 14, palette.line()));
                    hideKeyboard(name);
                });
                addCell(line, option, 53, x < 2);
            }
            spacer(icons, 8);
            icons.addView(line);
        }
        Runnable save = () -> {
            String value = name.getText().toString().trim();
            SharedPreferences.Editor edit = prefs.edit().putInt(iconKey, selection[0]);
            if (value.isEmpty()) edit.remove(nameKey);
            else edit.putString(nameKey, value);
            edit.apply();
            hideKeyboard(name);
            done.run();
        };
        link(body, getString(R.string.save_input), save);
        name.setOnEditorActionListener((v, action, event) -> { save.run(); return true; });
    }

    private void keyboardSheet() {
        if (wifi.device() == null) { wifiSheet(); return; }
        LinearLayout body = openSheet(getString(R.string.type_on_tv), "keyboard");
        TextView status = paragraph(body, getString(R.string.type_hint));
        EditText input = field(getString(R.string.type_here), InputType.TYPE_CLASS_TEXT);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        body.addView(input, new LinearLayout.LayoutParams(-1, dp(56)));
        TextView enter = link(body, getString(R.string.submit_tv), () -> {});
        MagiConnect.Keyboard keyboard = wifi.new Keyboard();
        MagiConnect.Result<Void> feedback = (ignored, error) -> {
            if (!sheetBodyVisible(body)) return;
            if (error != null) status.setText(error);
        };
        keyboard.open(feedback);
        input.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(android.text.Editable value) {
                String text = value.toString();
                boolean valid = !text.contains(">>") && text.indexOf(0) < 0;
                enter.setEnabled(valid);
                if (!valid) {
                    input.setError(getString(R.string.invalid_text));
                    return;
                }
                keyboard.update(text, feedback);
            }
        });
        Runnable submit = () -> {
            if (!enter.isEnabled()) return;
            enter.setEnabled(false);
            input.setEnabled(false);
            keyboard.confirm(input.getText().toString(), (ignored, error) -> {
                if (!sheetBodyVisible(body)) return;
                if (error == null) closeSheet();
                else {
                    status.setText(error);
                    input.setEnabled(true);
                    enter.setEnabled(true);
                    showKeyboard(input);
                }
            });
        };
        click(enter, getString(R.string.submit_tv), submit);
        input.setOnEditorActionListener((v, id, event) -> {
            if (event == null || event.getAction() == android.view.KeyEvent.ACTION_DOWN) submit.run();
            return true;
        });
        showKeyboard(input);
    }

    private void settings(LinearLayout page) {
        LinearLayout title = row();
        Icon back = icon("back", palette.text(), 23);
        back.setBackground(button(palette.panel(), 22, 0));
        click(back, getString(R.string.back_remote), () -> { settings = false; render(); });
        title.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView heading = label(getString(R.string.settings), 25, palette.text(), true);
        heading.setAccessibilityHeading(true);
        heading.setPadding(dp(14), 0, 0, 0);
        title.addView(heading);
        page.addView(title, new LinearLayout.LayoutParams(-1, dp(58)));

        updateCard = row();
        updateCard.setBackground(button(palette.highlightSurface(), 20, 0));
        updateCard.setPadding(dp(14), dp(13), dp(14), dp(13));
        Icon arrow = icon("update", Color.WHITE, 20);
        arrow.setBackground(shape(palette.action(), 19, 0));
        updateCard.addView(arrow, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout summary = column();
        summary.setPaddingRelative(dp(12), 0, dp(8), 0);
        summary.addView(label(getString(R.string.update_available), 15, palette.text(), true));
        updateVersion = label("", 13, palette.highlight(), true);
        updateVersion.setPadding(0, dp(3), 0, 0);
        summary.addView(updateVersion);
        updateCard.addView(summary, new LinearLayout.LayoutParams(0, -2, 1));
        updateCard.addView(icon("right", palette.highlight(), 17), new LinearLayout.LayoutParams(dp(20), dp(24)));
        click(updateCard, getString(R.string.update_available), updates::showAvailable);
        LinearLayout.LayoutParams cardLayout = new LinearLayout.LayoutParams(-1, -2);
        cardLayout.topMargin = dp(12);
        page.addView(updateCard, cardLayout);

        section(page, getString(R.string.appearance));
        int activeTheme = prefs.getInt("theme", 0);
        int columns = uiWidth < 340 || getResources().getConfiguration().fontScale > 1.18f ? 2 : 4;
        for (int i = 0; i < THEMES.length; i += columns) {
            LinearLayout themes = row();
            for (int j = 0; j < columns; j++) {
                int theme = i + j;
                addCell(themes, themePreview(theme, theme == activeTheme), -2, j < columns - 1);
            }
            page.addView(themes);
            spacer(page, 10);
        }
        LinearLayout display = settingsGroup(page);
        setting(display, getString(R.string.language), Languages.selection(this), "language", this::languageSheet);
        setting(display, getString(R.string.accent_color), getString(palette.selection().label), "palette",
            () -> new Appearance(this, this::applyAppearance).colors());
        setting(display, getString(R.string.launcher_icon), getString(LauncherIcon.selected(prefs).label), "app_icon",
            () -> new Appearance(this, this::applyAppearance).launcher());
        setting(display, getString(R.string.button_style), getString(R.string.style_summary,
            getString(keys.style.label), keys.percent, keys.rounding), "dpad", () -> {
                LinearLayout body = openSheet(getString(R.string.button_style), "button_style");
                new ButtonStyle(prefs, palette).edit(this, body, this::applyAppearance);
            });
        toggle(display, getString(R.string.button_labels), "labels", "button_labels", false, () -> {});
        setting(display, getString(R.string.design), getString(RemoteDesign.read(prefs).label),
            "borderless", () -> RemoteDesign.choose(this, prefs, this::applyAppearance));
        section(page, getString(R.string.remote_section));
        LinearLayout behavior = settingsGroup(page);
        toggle(behavior, getString(R.string.vibration), "vibrate", "haptic", true, () -> {});
        systemTouchEnabled = Remote.touchEnabled(this);
        if (!systemTouchEnabled) {
            setting(behavior, getString(R.string.enable_haptic), getString(R.string.disabled_android), "pulse",
                () -> startActivity(new Intent(android.provider.Settings.ACTION_SOUND_SETTINGS)));
        }
        setting(behavior, getString(R.string.sync_title), sync.description(), "tv", sync::manage);
        setting(behavior, getString(R.string.custom_inputs), getString(R.string.names_icons), "input", this::inputPreferences);
        setting(behavior, getString(R.string.edit_apps), getString(R.string.app_summary), "apps", () -> appsSheet(true));
        section(page, getString(R.string.ir));
        LinearLayout infrared = settingsGroup(page);
        setting(infrared, getString(R.string.ir_profile), Remote.irProfile(this).label, "ir", this::irSheet);
        setting(infrared, getString(R.string.test_ir), getString(R.string.ir_summary), "pulse", this::irTest);

        section(page, getString(R.string.notification));
        LinearLayout shortcuts = settingsGroup(page);
        toggle(shortcuts, getString(R.string.notify_remote), "bell", "notification", false, () -> {
            if (!prefs.getBoolean("notification", false) && prefs.getBoolean("lock_controls", false)) {
                prefs.edit().putBoolean("lock_controls", false).apply();
                render();
            }
            refreshNotification();
        });
        setting(shortcuts, getString(R.string.notification_layout), getString(ShortcutLayout.style(prefs, false).label),
            "menu", () -> shortcutStyles(false));
        section(page, getString(R.string.lock_screen));
        LinearLayout lock = settingsGroup(page);
        toggle(lock, getString(R.string.show_lock), "lock", "lock_controls", false, () -> {
            if (prefs.getBoolean("lock_controls", false) && !prefs.getBoolean("notification", false)) {
                prefs.edit().putBoolean("notification", true).apply();
            }
            render();
            refreshNotification();
        });
        int layout = prefs.getBoolean("lock_panel", false) ? R.string.panel_title
            : prefs.getBoolean("lock_full", false) ? R.string.full : R.string.simple;
        setting(lock, getString(R.string.lock_layout), getString(layout), "dpad", this::lockStyles);
        if (layout == R.string.panel_title && prefs.getBoolean("lock_controls", false))
            setting(lock, getString(R.string.panel_open), getString(R.string.panel_wake), "open", this::showPanel);
        setting(lock, getString(R.string.visibility), getString(R.string.hidden), "bell", this::lockSettings);
        section(page, getString(R.string.home_widget));
        LinearLayout widgets = settingsGroup(page);
        setting(widgets, getString(R.string.add_widget), getString(R.string.phone_home), "apps", this::pinWidget);
        setting(widgets, getString(R.string.widget_layout), getString(ShortcutLayout.style(prefs, true).label),
            "dpad", () -> shortcutStyles(true));
        section(page, getString(R.string.shortcut_settings));
        setting(settingsGroup(page), getString(R.string.edit_custom), getString(R.string.position), "pencil", this::customShortcuts);
        section(page, getString(R.string.app_section));
        LinearLayout app = settingsGroup(page);
        toggle(app, getString(R.string.auto_updates), "bell", UpdatePanel.AUTO, true, updates::preferenceChanged);
        setting(app, getString(R.string.check_updates), getString(R.string.version_number, versionName()),
            "update", updates::manual);
        setting(app, getString(R.string.about), "C6K Controller  ·  VoidPassenger", "info", this::about);
    }

    void updateIndicators() {
        ReleaseInfo release = updates.available();
        if (updateDot != null) {
            updateDot.setVisibility(release == null ? View.GONE : View.VISIBLE);
            settingsButton.setContentDescription(getString(R.string.app_settings)
                + (release == null ? "" : ", " + getString(R.string.update_available)));
        }
        if (updateCard != null) {
            updateCard.setVisibility(release == null ? View.GONE : View.VISIBLE);
            if (release != null) {
                String version = getString(R.string.version_number, release.version());
                updateVersion.setText(version);
                updateCard.setContentDescription(getString(R.string.update_available) + ", " + version);
            }
        }
    }

    boolean canPromptUpdate() {
        return resumed && !isFinishing() && !isDestroyed() && !welcome && sheet == null && hasWindowFocus();
    }

    String versionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (PackageManager.NameNotFoundException e) { return ""; }
    }

    private void about() {
        LinearLayout body = openSheet(null, "about");
        body.setAccessibilityPaneTitle(getString(R.string.about));
        LinearLayout brand = row();
        brand.setPadding(dp(14), dp(14), dp(14), dp(14));
        brand.setBackground(shape(palette.panel(), 22, 0));
        ImageView logo = new ImageView(this);
        logo.setImageResource(LauncherIcon.selected(prefs).image(this, palette));
        brand.addView(logo, new LinearLayout.LayoutParams(dp(64), dp(64)));
        LinearLayout identity = column();
        identity.setPaddingRelative(dp(14), 0, 0, 0);
        TextView title = label("C6K Controller", 22, palette.text(), true);
        title.setLetterSpacing(-.025f);
        title.setAccessibilityHeading(true);
        identity.addView(title);
        TextView version = label(getString(R.string.version_number, versionName()), 14, palette.highlight(), true);
        version.setPadding(0, dp(4), 0, 0);
        identity.addView(version);
        brand.addView(identity, new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(brand);
        spacer(body, 14);
        aboutText(body, R.string.about_author, "VoidPassenger", false);
        aboutText(body, R.string.about_tv, null, false);
        aboutText(body, R.string.about_help, "GitHub", true);
        LinearLayout notice = row();
        notice.setBackground(shape(palette.highlightSurface(), 18, 0));
        notice.setPadding(dp(14), dp(13), dp(14), dp(13));
        LinearLayout.LayoutParams symbol = new LinearLayout.LayoutParams(dp(23), dp(23));
        symbol.gravity = Gravity.TOP;
        notice.addView(icon("info", palette.highlight(), 21), symbol);
        TextView text = label(getString(R.string.about_tcl), 13, palette.text(), false);
        text.setPaddingRelative(dp(11), 0, 0, 0);
        text.setLineSpacing(dp(3), 1);
        notice.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(notice);
        spacer(body, 10);
        primary(body, R.string.got_it, this::closeSheet);
    }

    private void aboutText(LinearLayout body, int id, String emphasis, boolean github) {
        String text = emphasis == null ? getString(id) : getString(id, emphasis);
        TextView view = paragraph(body, text);
        view.setTextSize(15);
        view.setTextColor(palette.text());
        if (emphasis == null) return;
        android.text.SpannableString styled = new android.text.SpannableString(text);
        int start = text.indexOf(emphasis), end = start + emphasis.length();
        int flags = android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
        styled.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), start, end, flags);
        if (github) {
            styled.setSpan(new android.text.style.ClickableSpan() {
                @Override public void onClick(View v) {
                    Remote.vibrate(v);
                    updates.browse(ReleaseInfo.REPO);
                }
            }, start, end, flags);
            view.setLinkTextColor(palette.highlight());
            view.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        }
        view.setText(styled);
    }

    private void languageSheet() {
        LinearLayout body = openSheet(getString(R.string.language), "languages");
        String current = Languages.selectedTag(this);
        for (String tag : Languages.TAGS) {
            item(body, Languages.name(this, tag), null, "language", current.equals(tag), () -> {
                sheet.closeImmediately();
                if (tag.equals(current)) return;
                Languages.select(this, tag);
                // Picking the current system language explicitly may not recreate the activity.
                if (Build.VERSION.SDK_INT >= 33 && !isDestroyed()) render();
            });
        }
    }

    private void lockStyles() {
        LinearLayout body = openSheet(getString(R.string.lock_screen), "lock_style");
        paragraph(body, getString(R.string.unlock_layout));
        boolean panel = prefs.getBoolean("lock_panel", false);
        boolean full = prefs.getBoolean("lock_full", false);
        item(body, getString(R.string.simple), getString(R.string.simple_summary), "menu", !panel && !full,
            () -> selectLock(false, false));
        item(body, getString(R.string.full), getString(R.string.full_summary), "dpad", !panel && full,
            () -> selectLock(true, false));
        item(body, getString(R.string.panel_title), getString(R.string.panel_summary), "lock", panel,
            () -> selectLock(true, true));
    }

    private void showPanel() {
        if (!LockPanelActivity.enabled(this)) { lockSettings(); return; }
        if (sheet != null) sheet.closeImmediately();
        startActivity(LockPanelActivity.intent(this));
    }

    private void selectLock(boolean full, boolean panel) {
        prefs.edit().putBoolean("lock_full", full).putBoolean("lock_panel", panel).apply();
        sheet.closeImmediately();
        render();
        RemoteWidget.refresh(this);
        if (!prefs.getBoolean("lock_controls", false)) toast(getString(R.string.lock_enable));
        else if (panel) showPanel();
    }

    private void lockSettings() {
        LinearLayout body = openSheet(getString(R.string.visibility), "lock_help");
        RemoteWidget.createLockChannel(this);
        android.app.NotificationManager manager = getSystemService(android.app.NotificationManager.class);
        android.app.NotificationChannel channel = manager.getNotificationChannel(RemoteWidget.LOCK_CHANNEL);
        if (!manager.areNotificationsEnabled()) paragraph(body, getString(R.string.notifications_off));
        else if (channel.getImportance() == android.app.NotificationManager.IMPORTANCE_NONE)
            paragraph(body, getString(R.string.channel_off));
        else if (channel.getLockscreenVisibility() == android.app.Notification.VISIBILITY_SECRET)
            paragraph(body, getString(R.string.channel_hidden));
        paragraph(body, getString(R.string.lock_help));
        paragraph(body, getString(R.string.poco_help));
        link(body, getString(R.string.channel_settings), () -> notificationSettings(true));
        link(body, getString(R.string.app_notifications), () -> notificationSettings(false));
    }

    private void notificationSettings(boolean channel) {
        Intent intent = new Intent(channel ? android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
            : android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        intent.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
        if (channel) intent.putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, RemoteWidget.LOCK_CHANNEL);
        closeSheet();
        try { startActivity(intent); }
        catch (android.content.ActivityNotFoundException e) { toast(getString(R.string.open_notifications)); }
    }

    private void refreshNotification() {
        if (prefs.getBoolean("notification", false) && Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION);
            return;
        }
        if (prefs.getBoolean("lock_controls", false) && !RemoteWidget.lockEnabled(this)) lockSettings();
        RemoteWidget.refresh(this);
    }

    private void updateLauncherIcon(int theme) {
        LauncherIcon.selected(prefs).apply(this, theme, Palette.Accent.read(prefs));
    }

    private void applyAppearance() {
        updateLauncherIcon(prefs.getInt("theme", 0));
        sheet.closeImmediately();
        render();
        RemoteWidget.refresh(this);
    }

    private View themePreview(int theme, boolean active) {
        LinearLayout card = column();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(5), dp(5), dp(5), dp(9));
        GradientDrawable frame = shape(palette.panel(), 19, 0);
        if (active) frame.setStroke(dp(2), palette.highlight());
        card.setBackground(frame);
        FrameLayout sample = new FrameLayout(this);
        Palette preview = Palette.at(theme);
        sample.setBackground(shape(theme == 1 ? 0xff242428 : theme == 0 ? 0xffd8d9df : theme == Palette.PURPLE ? Palette.header(theme) : 0xff888990, 14, 0));
        sample.setClipToOutline(true);
        View remote = new View(this) {
            private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float x = getWidth() / 2f;
                canvas.translate(x, dp(11));
                float density = getResources().getDisplayMetrics().density;
                float fit = Math.min(density, (getWidth() - dp(6)) / 56f);
                canvas.scale(fit, fit);
                paint.setColor(preview.background());
                canvas.drawRoundRect(-28, 0, 28, 90, 12, 12, paint);
                paint.setColor(preview.text());
                canvas.drawCircle(-17, 11, 2.8f, paint);
                canvas.drawCircle(0, 11, 2.8f, paint);
                paint.setColor(0xfffa4057);
                canvas.drawCircle(17, 11, 3.5f, paint);
                paint.setColor(preview.key());
                canvas.drawCircle(0, 40, 18, paint);
                paint.setColor(active ? palette.action() : preview.accentBackground());
                canvas.drawCircle(0, 40, active ? 10 : 7, paint);
                if (active) Marks.draw(canvas, "check", Color.WHITE, -7, 33, 14, ButtonStyle.Style.BOLD);
                paint.setColor(preview.text());
                canvas.drawCircle(0, 27, 1, paint);
                canvas.drawCircle(0, 53, 1, paint);
                canvas.drawCircle(-13, 40, 1, paint);
                canvas.drawCircle(13, 40, 1, paint);
            }
        };
        sample.addView(remote, new FrameLayout.LayoutParams(-1, -1));
        card.addView(sample, new LinearLayout.LayoutParams(-1, dp(77)));
        TextView caption = label(getString(THEMES[theme]), 13, active ? palette.highlight() : palette.text(), true);
        caption.setGravity(Gravity.CENTER);
        Appearance.fitText(caption);
        spacer(card, 5);
        card.addView(caption, new LinearLayout.LayoutParams(-1, dp(21)));
        card.setSelected(active);
        click(card, getString(THEMES[theme]), () -> {
            if (active) return;
            SharedPreferences.Editor change = prefs.edit().putInt("theme", theme);
            if (theme == Palette.PURPLE) {
                change.putString("ui_accent", Palette.Accent.VIOLET.name()).putBoolean("purple_accent_set", true);
            }
            change.apply();
            updateLauncherIcon(theme);
            render();
            RemoteWidget.refresh(this);
        });
        return card;
    }

    private LinearLayout settingsGroup(LinearLayout page) {
        LinearLayout group = column();
        group.setBackground(shape(palette.panel(), 22, 0));
        group.setClipToOutline(true);
        page.addView(group, new LinearLayout.LayoutParams(-1, -2));
        return group;
    }

    private LinearLayout settingsRow(LinearLayout group, String name, String detail, String mark) {
        if (group.getChildCount() > 0) {
            View line = new View(this);
            line.setBackgroundColor(palette.line());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, Math.max(1, dp(.5f)));
            params.setMarginStart(dp(62));
            params.setMarginEnd(dp(16));
            group.addView(line, params);
        }
        LinearLayout entry = row();
        entry.setMinimumHeight(dp(61));
        entry.setPadding(dp(13), dp(7), dp(14), dp(7));
        entry.setBackground(new RippleDrawable(ColorStateList.valueOf(palette.pressedTint()), null, shape(Color.WHITE, 0, 0)));
        Icon leading = icon(mark, palette.highlight(), 19);
        leading.setBackground(shape(palette.highlightSurface(), 12, 0));
        entry.addView(leading, new LinearLayout.LayoutParams(dp(36), dp(36)));
        LinearLayout text = itemText(name, detail);
        text.setPadding(dp(12), dp(3), dp(8), dp(3));
        entry.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        group.addView(entry, new LinearLayout.LayoutParams(-1, -2));
        return entry;
    }

    private void setting(LinearLayout parent, String title, String detail, String mark, Runnable action) {
        LinearLayout entry = settingsRow(parent, title, detail, mark);
        entry.addView(icon("right", palette.muted(), 16), new LinearLayout.LayoutParams(dp(21), dp(32)));
        click(entry, title, action);
    }

    private void pinWidget() {
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        if (manager.isRequestPinAppWidgetSupported()
                && manager.requestPinAppWidget(new ComponentName(this, RemoteWidget.class), null, null)) return;
        toast(getString(R.string.widget_help));
    }

    private void irSheet() {
        LinearLayout body = openSheet(getString(R.string.ir_profile), "ir");
        paragraph(body, getString(R.string.ir_start));
        for (Remote.IrProfile profile : Remote.IrProfile.values()) {
            String detail = switch (Remote.checkIr(this, profile)) {
                case SUPPORTED -> getString(R.string.frequency_ok);
                case OUT_OF_RANGE -> getString(R.string.frequency_bad);
                default -> null;
            };
            item(body, profile.label, detail, "ir", profile == Remote.irProfile(this), () -> {
                prefs.edit().putString("tcl_ir_profile", profile.name()).apply();
                sheet.closeImmediately();
                render();
                RemoteWidget.refresh(this);
                irTest();
            });
        }
        link(body, getString(R.string.test_ir), this::irTest);
    }

    private void irWarning(String issue) {
        if (isFinishing() || isDestroyed() || welcome) return;
        LinearLayout body = openSheet(getString(R.string.check_ir), "ir_warning");
        paragraph(body, issue);
        item(body, getString(R.string.change_profile), Remote.irProfile(this).label, "ir", false, this::irSheet);
        link(body, getString(R.string.test_ir), this::irTest);
        if (mode == Remote.Mode.IR) link(body, getString(R.string.use_wifi), () -> switchMode(Remote.Mode.WIFI));
    }

    private void irTest() {
        LinearLayout body = openSheet(getString(R.string.test_ir), "ir_test");
        Remote.IrProfile profile = Remote.irProfile(this);
        TextView status = paragraph(body, getString(R.string.checking_ir));
        ir.execute(() -> {
            Remote.IrSupport support = Remote.checkIr(this, profile);
            main.post(() -> {
                if (!sheetBodyVisible(body)) return;
                status.setText(switch (support) {
                    case MISSING, OUT_OF_RANGE -> Remote.irIssue(this, support, profile);
                    case SUPPORTED -> getString(R.string.ir_detected, profile.frequency / 1000);
                    case UNKNOWN -> getString(R.string.ir_unknown);
                });
                item(body, getString(R.string.change_profile), profile.label, "ir", false, this::irSheet);
                if (support == Remote.IrSupport.MISSING) {
                    link(body, getString(R.string.check_again), this::irTest);
                    if (mode == Remote.Mode.IR) link(body, getString(R.string.use_wifi), () -> switchMode(Remote.Mode.WIFI));
                } else {
                    paragraph(body, getString(R.string.point_tv));
                    link(body, getString(R.string.test_volume), () -> testSignal(body, profile));
                }
            });
        });
    }

    private void testSignal(LinearLayout body, Remote.IrProfile profile) {
        body.removeAllViews();
        TextView status = paragraph(body, getString(R.string.sending));
        ir.execute(() -> {
            try {
                Remote.transmit(this, profile, Remote.Key.VOL_UP);
                main.post(() -> {
                    if (!sheetBodyVisible(body)) return;
                    status.setText(getString(R.string.did_volume, profile.label));
                    link(body, getString(R.string.worked), () -> {
                        prefs.edit().putBoolean("ir_verified_" + profile.name(), true).apply();
                        closeSheet();
                        toast(getString(R.string.profile_ok, profile.label));
                    });
                    link(body, getString(R.string.failed), () -> {
                        prefs.edit().remove("ir_verified_" + profile.name()).apply();
                        irSheet();
                    });
                    link(body, getString(R.string.retry_test), () -> testSignal(body, profile));
                });
            } catch (RuntimeException failure) {
                main.post(() -> { if (sheetBodyVisible(body)) irWarning(failure.getMessage()); });
            }
        });
    }

    private void sendIr(Remote.Key key, boolean repeat) {
        ir.execute(() -> {
            try {
                Remote.sendIr(this, key);
                if (!repeat) main.post(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    if (mode == Remote.Mode.IR && modeIndicator != null) modeIndicator.flash();
                    offerIrHelp();
                });
            } catch (RuntimeException failure) {
                if (!repeat) main.post(() -> irWarning(failure.getMessage()));
            }
        });
    }

    private void offerIrHelp() {
        String profile = Remote.irProfile(this).name();
        if (prefs.getBoolean("ir_verified_" + profile, false) || prefs.getBoolean("ir_tip_" + profile, false)
                || sheet != null || settings) return;
        prefs.edit().putBoolean("ir_tip_" + profile, true).apply();
        FrameLayout parent = root;
        TextView tip = pill(getString(R.string.ir_tip), palette.accentBackground(), palette.accentInk(), 14);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(dp(uiWidth - 124), dp(48), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        params.topMargin = dp(7);
        parent.addView(tip, params);
        click(tip, getString(R.string.test_ir), () -> {
            parent.removeView(tip);
            irTest();
        });
        tip.postDelayed(() -> parent.removeView(tip), 4800);
    }

    private void shortcutStyles(boolean widget) {
        LinearLayout body = openSheet(widget ? getString(R.string.widget_layout) : getString(R.string.notification_layout), "shortcut_styles");
        ShortcutLayout.Style current = ShortcutLayout.style(prefs, widget);
        for (ShortcutLayout.Style style : ShortcutLayout.Style.values()) {
            String detail = switch (style) {
                case SIMPLE -> getString(R.string.simple_hint);
                case FULL -> getString(R.string.full_hint);
                case MEDIA -> getString(R.string.media_hint);
                case TV -> getString(R.string.tv_hint);
                case CUSTOM -> getString(R.string.custom_hint);
            };
            String icon = switch (style) {
                case TV -> "tv";
                case MEDIA -> "play_pause";
                case CUSTOM -> "pencil";
                case SIMPLE -> "menu";
                case FULL -> "dpad";
            };
            item(body, getString(style.label), detail, icon, current == style, () -> {
                if (style == ShortcutLayout.Style.CUSTOM) {
                    editShortcuts(widget);
                    return;
                }
                prefs.edit().putString(ShortcutLayout.styleKey(widget), style.name()).apply();
                RemoteWidget.refresh(this);
                sheet.closeImmediately();
                render();
            });
        }
    }

    private void customShortcuts() {
        LinearLayout body = openSheet(getString(R.string.edit_layout), "custom_shortcuts");
        item(body, "Widget", getString(R.string.phone_home), "apps", false, () -> editShortcuts(true));
        item(body, getString(R.string.notification), getString(R.string.expanded_panel), "bell", false, () -> editShortcuts(false));
    }

    private void editShortcuts(boolean widget) {
        LinearLayout body = openSheet(widget ? getString(R.string.custom_widget) : getString(R.string.custom_notification), "editor");
        new ShortcutEditor(this, body, widget, () -> {
            RemoteWidget.refresh(this);
            sheet.closeImmediately();
            render();
            toast(widget ? getString(R.string.widget_saved) : getString(R.string.notification_saved));
        });
    }

    private void toggle(LinearLayout parent, String title, String mark, String pref, boolean initial, Runnable after) {
        LinearLayout item = settingsRow(parent, title, null, mark);
        android.widget.Switch toggle = new android.widget.Switch(this);
        toggle.setChecked(prefs.getBoolean(pref, initial));
        toggle.setContentDescription(title);
        toggle.setHapticFeedbackEnabled(false);
        int[][] states = {{android.R.attr.state_checked}, {}};
        GradientDrawable track = shape(Color.WHITE, 14, 0);
        track.setSize(dp(46), dp(26));
        GradientDrawable thumb = shape(Color.WHITE, 12, 0);
        thumb.setSize(dp(20), dp(20));
        android.graphics.drawable.LayerDrawable knob = new android.graphics.drawable.LayerDrawable(new Drawable[]{thumb});
        knob.setLayerInset(0, dp(3), dp(3), dp(3), dp(3));
        toggle.setTrackDrawable(track);
        toggle.setThumbDrawable(knob);
        toggle.setSplitTrack(false);
        toggle.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        toggle.setTrackTintList(new ColorStateList(states, new int[]{palette.action(), 0xff777982}));
        item.addView(toggle, new LinearLayout.LayoutParams(-2, dp(46)));
        toggle.setOnCheckedChangeListener((view, checked) -> {
            prefs.edit().putBoolean(pref, checked).apply();
            haptic(item);
            after.run();
        });
        item.setOnClickListener(v -> toggle.toggle());
    }

    private void send(Remote.Key key, boolean repeat) {
        if (key == Remote.Key.ASSISTANT) {
            if (!repeat) sync.assistant();
        } else if (Remote.usesIr(mode, key)) sendIr(key, repeat);
        else {
            String command = Remote.wifiCommand(key);
            if (command != null) sendWifi(command, repeat);
        }
    }

    private void sendWifi(String command, boolean repeat) {
        if (wifi.device() == null) { if (!repeat) wifiSheet(); return; }
        if (repeat && sendingWifi) return;
        sendingWifi = true;
        wifi.send(command, (unused, error) -> {
            sendingWifi = false;
            if (isDestroyed()) return;
            if (error != null && !repeat) toast(error);
            updateHeader();
        });
    }

    private void bind(View view, Remote.Key key) {
        click(view, getString(key.label), () -> send(key, false));
        if (key == Remote.Key.POWER) {
            // MagiConnect 149>>20 is a toggle. Never loop it to simulate holding the key.
            view.setOnLongClickListener(v -> {
                holdingPower = true;
                if (mode == Remote.Mode.WIFI && Remote.hasIr(this)) toast(getString(R.string.point_ir));
                if (modeIndicator != null && mode == Remote.Mode.IR) modeIndicator.flash();
                ir.execute(() -> {
                    try {
                        Remote.IrProfile profile = Remote.checkedProfile(this);
                        long stop = SystemClock.elapsedRealtime() + 6000;
                        while (holdingPower && SystemClock.elapsedRealtime() < stop) {
                            long start = SystemClock.elapsedRealtime();
                            Remote.transmit(this, profile, Remote.Key.POWER);
                            long rest = start + 68 - SystemClock.elapsedRealtime();
                            if (rest > 0) SystemClock.sleep(rest);
                        }
                    } catch (RuntimeException error) {
                        main.post(() -> irWarning(getString(R.string.hold_power, error.getMessage())));
                    }
                });
                return true;
            });
            view.setOnTouchListener((v, event) -> {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                        || event.getX() < 0 || event.getY() < 0 || event.getX() > v.getWidth()
                        || event.getY() > v.getHeight()) holdingPower = false;
                return false;
            });
            view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                public void onViewAttachedToWindow(View v) {}
                public void onViewDetachedFromWindow(View v) { holdingPower = false; }
            });
        }
        if (!key.repeats()) return;
        view.setOnTouchListener(new View.OnTouchListener() {
            private boolean holding;
            private final Runnable repeat = new Runnable() {
                @Override public void run() {
                    if (!view.isPressed() || !view.isAttachedToWindow()) return;
                    boolean alreadyHolding = holding;
                    holding = true;
                    if (!alreadyHolding) haptic(view);
                    send(key, alreadyHolding);
                    main.postDelayed(this, 130);
                }
            };
            @Override public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN -> {
                        v.setPressed(true);
                        holding = false;
                        main.postDelayed(repeat, 325);
                        return true;
                    }
                    case MotionEvent.ACTION_MOVE -> {
                        if (event.getX() < -dp(12) || event.getX() > v.getWidth() + dp(12)
                                || event.getY() < -dp(12) || event.getY() > v.getHeight() + dp(12)) {
                            v.setPressed(false);
                            main.removeCallbacks(repeat);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP -> {
                        main.removeCallbacks(repeat);
                        if (v.isPressed() && !holding) v.performClick();
                        v.setPressed(false);
                        return true;
                    }
                    case MotionEvent.ACTION_CANCEL -> {
                        main.removeCallbacks(repeat);
                        v.setPressed(false);
                        return true;
                    }
                    default -> { return true; }
                }
            }
        });
    }

    BottomSheet openUpdateOffer() {
        openSheet(getString(R.string.update_available), "updates");
        return sheet;
    }

    LinearLayout openSheet(String title, String page) {
        if (sheet != null) sheet.closeImmediately();
        sheetPage = page;
        sheet = new BottomSheet(this, title);
        FrameLayout.LayoutParams layout = new FrameLayout.LayoutParams(-1, -1);
        root.addView(sheet, layout);
        sheet.updateBottomInset(sheetInset);
        updateNavigationBar();
        sheet.show();
        return sheet.body;
    }

    void removeSheet(BottomSheet previous) {
        if (previous.getParent() instanceof ViewGroup group) group.removeView(previous);
        if (sheet == previous) {
            if (connecting == previous.body) {
                connecting = null;
                wifi.cancelConnect();
            }
            if (sheetPage.equals("wifi_wait") && !wifi.live()) wifiChanged();
            sync.dismissed(previous.body);
            sheet = null;
            sheetPage = "";
            updateNavigationBar();
            updates.screenReady();
        }
    }


    private void updateNavigationBar() {
        boolean outer = sheet == null && !settings && !welcome && !prefs.getBoolean("extend_control", true)
            && !prefs.getBoolean("borderless", false);
        int theme = prefs.getInt("theme", 0);
        boolean light = outer ? !Palette.darkHeader(theme) : palette.light();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = root.getWindowInsetsController();
            int flag = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (controller != null) controller.setSystemBarsAppearance(light ? flag : 0, flag);
        } else {
            getWindow().setNavigationBarColor(outer ? Palette.header(theme) : palette.background());
            View decor = getWindow().getDecorView();
            int flag = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            decor.setSystemUiVisibility((decor.getSystemUiVisibility() & ~flag) | (light ? flag : 0));
        }
    }

    void closeSheet() {
        if (sheet != null) {
            View focus = getCurrentFocus();
            if (focus instanceof EditText) hideKeyboard(focus);
            sheet.dismiss();
        }
    }

    boolean sheetBodyVisible(LinearLayout body) {
        return !isDestroyed() && sheet != null && sheet.body == body && !sheet.closing;
    }

    @Override public void onBackPressed() {
        if (sheet != null) { if (!shelf.back(sheetPage)) closeSheet(); return; }
        if (settings) { settings = false; render(); return; }
        if (welcome && syncIntro) { syncIntro = false; render(); return; }
        if (welcome) { finish(); return; }
        long now = SystemClock.elapsedRealtime();
        if (backTime > 0 && now - backTime < 2200) finish();
        else { backTime = now; toast(getString(R.string.exit_hint)); }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == UpdatePanel.STORAGE) {
            updates.storageResult(results.length != 0 && results[0] == PackageManager.PERMISSION_GRANTED);
            return;
        }
        if (requestCode == NOTIFICATION_PERMISSION) {
            if (results.length == 0 || results[0] != PackageManager.PERMISSION_GRANTED) {
                prefs.edit().putBoolean("notification", false).putBoolean("lock_controls", false).apply();
                if (settings) render();
            }
            RemoteWidget.refresh(this);
        }
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == UpdatePanel.SOURCES) {
            updates.sourcesResult();
            return;
        }
        if (code == CHOOSE_LOGO && result == RESULT_OK && data != null && data.getData() != null)
            shelf.crop(data.getData());
    }

    private LinearLayout keyTile(Remote.Key key, String text) {
        LinearLayout tile = tile(key.icon, text, null);
        bind(tile, key);
        return tile;
    }

    private LinearLayout tile(String icon, String text, Runnable action) {
        LinearLayout tile = column();
        tile.setGravity(Gravity.CENTER);
        boolean power = icon.equals("power");
        Icon mark = keyIcon(icon, power ? keys.power() : keys.ink(), 23);
        int d = keys.size(48);
        mark.setBackground(button(power && !keys.inverted ? palette.powerBackground() : keys.fill(),
            keys.radius(d), power ? 0 : keys.stroke()));
        mark.setDuplicateParentStateEnabled(true);
        tile.addView(mark, new LinearLayout.LayoutParams(dp(d), dp(d)));
        if (prefs.getBoolean("button_labels", false)) {
            TextView name = label(text, 12, palette.muted(), true);
            name.setGravity(Gravity.CENTER);
            name.setMaxLines(1);
            name.setAutoSizeTextTypeUniformWithConfiguration(9, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            tile.addView(name, new LinearLayout.LayoutParams(-1, dp(19)));
        }
        if (action != null) click(tile, text, action);
        return tile;
    }

    View item(LinearLayout parent, String title, String detail, String mark, boolean checked, Runnable action) {
        LinearLayout row = row();
        row.setPadding(dp(9), dp(6), dp(10), dp(6));
        row.setBackground(button(checked ? palette.highlightSurface() : palette.panel(), 17, checked ? palette.highlight() : 0));
        Icon icon = icon(mark, checked ? palette.highlight() : palette.accent(), 22);
        row.addView(icon, new LinearLayout.LayoutParams(dp(39), dp(40)));
        row.addView(itemText(title, detail), new LinearLayout.LayoutParams(0, -2, 1));
        Icon trailing = icon(checked ? "check" : "right", checked ? palette.highlight() : palette.muted(), 16);
        row.addView(trailing, new LinearLayout.LayoutParams(dp(21), dp(28)));
        click(row, detail == null ? title : title + ", " + detail, action);
        appendItem(parent, row);
        return row;
    }

    private LinearLayout itemText(String title, String detail) {
        LinearLayout stack = column();
        stack.setPadding(dp(6), dp(4), dp(4), dp(4));
        stack.addView(label(title, 15, palette.text(), true));
        if (detail != null) {
            TextView description = label(detail, 12, palette.muted(), false);
            description.setPadding(0, dp(3), 0, 0);
            stack.addView(description);
        }
        return stack;
    }

    private void appendItem(LinearLayout parent, LinearLayout item) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(8);
        parent.addView(item, p);
    }

    TextView paragraph(LinearLayout parent, String text) {
        TextView t = label(text, 14, palette.muted(), false);
        t.setLineSpacing(dp(3), 1f);
        t.setPadding(dp(2), dp(4), dp(2), dp(12));
        parent.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    void primary(LinearLayout body, int id, Runnable action) {
        TextView key = link(body, getString(id), action);
        key.setTextColor(Color.WHITE);
        key.setBackground(button(palette.action(), 25, 0));
    }

    TextView link(LinearLayout parent, String text, Runnable action) {
        TextView link = pill(text, palette.accentBackground(), palette.accentInk(), 14);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(49));
        p.topMargin = dp(6); p.bottomMargin = dp(1);
        parent.addView(link, p);
        click(link, text, action);
        return link;
    }

    private void section(LinearLayout parent, String text) {
        TextView label = label(text, 16, settings ? palette.highlight() : palette.accent(), true);
        label.setAccessibilityHeading(true);
        label.setPadding(dp(5), dp(20), 0, dp(10));
        parent.addView(label);
    }

    EditText field(String hint, int type) {
        EditText edit = new EditText(this);
        edit.setSingleLine();
        edit.setInputType(type);
        edit.setImeOptions(EditorInfo.IME_ACTION_DONE);
        edit.setTextColor(palette.text());
        edit.setHintTextColor(palette.muted());
        edit.setHint(hint);
        edit.setTextSize(16);
        edit.setPadding(dp(13), 0, dp(13), 0);
        edit.setBackground(shape(palette.key(), 14, palette.line()));
        return edit;
    }

    void showKeyboard(EditText view) {
        view.requestFocus();
        view.postDelayed(() -> {
            if (view.isAttachedToWindow()) getSystemService(InputMethodManager.class)
                .showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
        }, 200);
    }

    void hideKeyboard(View view) {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(view.getWindowToken(), 0);
    }

    void click(View view, String name, Runnable action) {
        view.setContentDescription(name);
        view.setFocusable(true);
        view.setOnClickListener(v -> { haptic(v); action.run(); });
    }

    private void haptic(View view) {
        Remote.vibrate(view);
    }

    void toast(String text) {
        if (text != null && !isDestroyed()) Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    TextView label(String text, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(Typeface.DEFAULT, bold ? 600 : 400, false));
        view.setIncludeFontPadding(false);
        return view;
    }

    TextView pill(String text, int background, int color, int size) {
        TextView view = label(text, size, color, true);
        view.setGravity(Gravity.CENTER);
        view.setBackground(button(background, 28, 0));
        return view;
    }

    LinearLayout column() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    View spacer(LinearLayout row, int height) {
        View spacer = new View(this);
        row.addView(spacer, new LinearLayout.LayoutParams(-1, dp(height)));
        return spacer;
    }

    void addCell(LinearLayout row, View child, int height, boolean gap) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, height < 0 ? height : dp(height), 1);
        if (gap) size.setMarginEnd(dp(8));
        row.addView(child, size);
    }

    GradientDrawable shape(int fill, float radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radius * getResources().getDisplayMetrics().density);
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    Drawable button(int fill, float radius, int stroke) {
        int base = fill == Color.TRANSPARENT ? palette.key() : fill;
        int tone = Color.luminance(base) > .45f ? -31 : 32;
        int pressed = Color.rgb(tintChannel(Color.red(base), tone), tintChannel(Color.green(base), tone),
            tintChannel(Color.blue(base), tone));
        StateListDrawable state = new StateListDrawable();
        state.addState(new int[]{android.R.attr.state_pressed}, shape(pressed, radius, stroke));
        state.addState(new int[0], shape(fill, radius, stroke));
        return new RippleDrawable(ColorStateList.valueOf((palette.accent() & 0x00ffffff) | 0x22000000),
            state, shape(Color.WHITE, radius, 0));
    }

    private int tintChannel(int channel, int shift) { return Math.max(0, Math.min(255, channel + shift)); }

    Palette palette() { return palette; }
    int maxWidth() { return uiWidth; }
    int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private Icon keyIcon(String mark, int tint, int size) {
        Icon image = icon(mark, tint, keys.size(size));
        image.style = keys.style;
        return image;
    }

    View symbol(String mark, int tint, int size) { return icon(mark, tint, size); }

    private Icon icon(String mark, int tint, int size) { return new Icon(this, mark, tint, size); }

    private final class ConnectionIndicator extends View {
        private final Remote.Mode transport = mode;
        private final int ink;
        private final boolean borderlessHeader = prefs.getBoolean("borderless", false);
        private final boolean purple = prefs.getInt("theme", 0) == Palette.PURPLE;
        private final ValueAnimator pulse = ValueAnimator.ofFloat(0f, 1f);
        private float breath;
        private boolean available;
        private long flashAt = -1;

        ConnectionIndicator(int ink) {
            super(MainActivity.this);
            this.ink = ink;
            pulse.setDuration(1050);
            pulse.setRepeatMode(ValueAnimator.REVERSE);
            pulse.setRepeatCount(ValueAnimator.INFINITE);
            pulse.addUpdateListener(animation -> {
                breath = animation.getAnimatedFraction();
                invalidate();
            });
            setTooltipText(getString(transport.label));
        }

        void update(boolean connected) {
            available = connected;
            if (Build.VERSION.SDK_INT >= 30) {
                int state = transport == Remote.Mode.IR
                    ? (connected ? R.string.ir_on : R.string.ir_off)
                    : (connected ? R.string.wifi_on : R.string.wifi_off);
                setStateDescription(getString(state));
            }
            invalidate();
        }

        void flash() {
            if (transport != Remote.Mode.IR) return;
            flashAt = SystemClock.uptimeMillis();
            invalidate();
            postInvalidateDelayed(280);
        }

        @Override public void onVisibilityAggregated(boolean visible) {
            super.onVisibilityAggregated(visible);
            if (visible && transport != Remote.Mode.IR && !pulse.isStarted()) pulse.start();
            else if (!visible) pulse.cancel();
        }

        @Override protected void onDetachedFromWindow() {
            pulse.cancel();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            boolean flashing = flashAt >= 0 && SystemClock.uptimeMillis() - flashAt < 280;
            String mark = switch (transport) {
                case WIFI -> "wifi";

                case IR -> "ir";
            };
            float size = dp(22) * (transport == Remote.Mode.IR ? 1 : .91f + .12f * breath);
            int tint = flashing ? palette.action() : ink;
            if (!purple && !borderlessHeader && transport != Remote.Mode.IR) {
                int alpha = (available ? 195 : 116) + Math.round(60 * breath);
                tint = (ink & 0x00ffffff) | (alpha << 24);
            }
            Marks.draw(canvas, mark, tint, (getWidth() - size) / 2, (getHeight() - size) / 2, size);
        }
    }

    private final class Icon extends View {
        private final String mark;
        private final int tint;
        private final int size;
        ButtonStyle.Style style = ButtonStyle.Style.CLASSIC;
        Icon(Context context, String mark, int tint, int size) {
            super(context); this.mark = mark; this.tint = tint; this.size = size;
        }
        @Override protected void onDraw(Canvas canvas) {
            float dimension = Math.min(dp(size), Math.min(getWidth(), getHeight()));
            Marks.draw(canvas, mark, tint, (getWidth() - dimension) / 2, (getHeight() - dimension) / 2, dimension, style);
        }
    }
}
