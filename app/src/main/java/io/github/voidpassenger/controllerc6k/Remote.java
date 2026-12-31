package io.github.voidpassenger.controllerc6k;

import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.ConsumerIrManager;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

final class Remote {
    enum Mode {
        IR(R.string.ir), WIFI(R.string.wifi);
        final int label;
        Mode(int label) { this.label = label; }
    }

    enum Key {
        POWER(R.string.power, "power", 0xd5, 20),
        UP(R.string.up, "up", 0xa6, 11),
        DOWN(R.string.down, "down", 0xa7, 12),
        LEFT(R.string.left, "dot", 0xa9, 13),
        RIGHT(R.string.right, "dot", 0xa8, 14),
        OK(R.string.ok, "ok", 0x0b, 15),
        BACK(R.string.back, "back", 0xd8, 16),
        HOME(R.string.home, "home", 0xf7, 19),
        MENU(R.string.tv_menu, "menu", 0x13, 18),
        VOL_UP(R.string.volume_up, "plus", 0xd0, 21),
        VOL_DOWN(R.string.volume_down, "minus", 0xd1, 22),
        MUTE(R.string.mute, "mute", 0xc0, 23),
        CH_UP(R.string.next_channel, "up", 0xd2, 27),
        CH_DOWN(R.string.previous_channel, "down", 0xd3, 28),
        TV(R.string.live_tv, "tv", 0xe5, -1),
        INPUT(R.string.inputs, "input", 0x5c, 29),
        SETTINGS(R.string.tv_settings, "settings", 0x30, -1),
        INFO(R.string.info, "info", 0xc3, 41),
        NUMBERS(R.string.tv_123, "123", 0x32, -1),
        ASSISTANT(R.string.google_assistant, "mic", -1, -1),
        NETFLIX(R.string.netflix, "", 0x10, -1),
        YOUTUBE(R.string.youtube, "", 0x1d, -1),
        PRIME(R.string.prime, "", 0x3e, -1),
        DISNEY(R.string.disney, "", 0x65, -1),
        GLOBO(R.string.globo, "", 0x12, -1),
        TCL(R.string.tcl, "", 0x1c, -1);

        final int label;
        final String icon;
        final int ir;
        final int wifi;
        Key(int label, String icon, int ir, int wifi) {
            this.label = label; this.icon = icon; this.ir = ir < 0 ? -1 : 0xf00 | ir; this.wifi = wifi;
        }
        boolean repeats() {
            return this == UP || this == DOWN || this == LEFT || this == RIGHT
                || this == VOL_UP || this == VOL_DOWN || this == CH_UP || this == CH_DOWN;
        }
    }

    record App(String id, String name, String logo, Key key, String artwork) {
        App(String id, String name, String logo, Key key) { this(id, name, logo, key, ""); }
    }
    record Input(String id, String name, boolean selected) {
        String defaultName(Context context) { return name == null ? context.getString(R.string.live_tv) : name; }
        String key() { return id.replace("com.tcl.tvinput/com.tcl.tvinput.", "com.tcl.tvinput/."); }
    }

    static final String[] INPUT_ICONS = {"input", "gamepad", "disc", "tv", "device", "computer"};
    static final int[] INPUT_ICON_LABELS = {R.string.input, R.string.gamepad, R.string.dvd,
        R.string.tv, R.string.receiver, R.string.computer};

    enum IrProfile {
        TCL_38("TCL · 38 kHz", 38000),
        TCL_56("TCL · 56 kHz", 56000),
        TCL_58("TCL · 58 kHz", 58000);

        final String label;
        final int frequency;
        IrProfile(String label, int frequency) { this.label = label; this.frequency = frequency; }
    }

    static final App[] APPS = {
        new App("com.netflix.ninja", "Netflix", "netflix", Key.NETFLIX),
        new App("com.google.android.youtube.tv", "YouTube", "youtube", Key.YOUTUBE),
        new App("com.amazon.amazonvideo.livingroom", "Prime Video", "prime", Key.PRIME),
        new App("com.disney.disneyplus", "Disney+", "disney", Key.DISNEY),
        new App("com.globo.globotv", "Globoplay", "globo", Key.GLOBO),
        new App("com.tcl.waterfall.overseas", "TCL Channel", "tcl", Key.TCL)
    };
    static final Input[] INPUTS = {
        new Input("com.tcl.tvinput/.TunerInputService/HW2", null, false),
        new Input("com.tcl.tvinput/.TvPassThroughService/HW15", "HDMI 1", false),
        new Input("com.tcl.tvinput/.TvPassThroughService/HW16", "HDMI 2", false),
        new Input("com.tcl.tvinput/.TvPassThroughService/HW17", "HDMI 3", false),
        new Input("com.tcl.tvinput/.TvPassThroughService/HW18", "HDMI 4", false)
    };

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("remote", Context.MODE_PRIVATE);
    }
    static Mode mode(Context context) {
        return Mode.WIFI.name().equals(prefs(context).getString("mode", "")) ? Mode.WIFI : Mode.IR;
    }

    static boolean touchEnabled(Context context) {
        return android.provider.Settings.System.getInt(context.getContentResolver(),
            android.provider.Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0;
    }

    static void vibrate(android.view.View view) {
        Context context = view.getContext();
        if (!prefs(context).getBoolean("haptic", true) || !touchEnabled(context)) return;
        int effect = Build.VERSION.SDK_INT >= 30 ? android.view.HapticFeedbackConstants.CONFIRM
            : android.view.HapticFeedbackConstants.VIRTUAL_KEY;
        if (!view.performHapticFeedback(effect)) vibrate(context);
    }

    static void vibrate(Context context) {
        if (!prefs(context).getBoolean("haptic", true) || !touchEnabled(context)) return;
        try {
            Vibrator vibrator = null;
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager manager = context.getSystemService(VibratorManager.class);
                if (manager != null) vibrator = manager.getDefaultVibrator();
            }
            if (vibrator == null || !vibrator.hasVibrator()) vibrator = context.getSystemService(Vibrator.class);
            if (vibrator == null || !vibrator.hasVibrator()) return;
            VibrationEffect effect = VibrationEffect.createOneShot(55, VibrationEffect.DEFAULT_AMPLITUDE);
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator.vibrate(effect, new android.os.VibrationAttributes.Builder()
                    .setUsage(android.os.VibrationAttributes.USAGE_TOUCH).build());
            } else {
                vibrator.vibrate(effect, new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            }
        } catch (RuntimeException failure) {
            android.util.Log.w("C6K", "Falha ao solicitar vibração", failure);
        }
    }

    static String inputName(Context context, Input input) {
        return prefs(context).getString("input_name:" + input.key(), input.defaultName(context));
    }

    static int inputIconIndex(Context context, Input input) {
        return prefs(context).getInt("input_icon:" + input.key(), input.id().contains("Tuner") ? 3 : 0);
    }

    static boolean usesIr(Mode mode, Key key) {
        return mode == Mode.IR && key != Key.ASSISTANT;
    }

    static String wifiCommand(Key key) {
        for (App app : APPS) if (app.key() == key) return "223>>OPEN>>" + app.id();
        return key.wifi < 0 ? null : "149>>" + key.wifi;
    }
    static boolean hasIr(Context context) {
        try {
            ConsumerIrManager ir = context.getSystemService(ConsumerIrManager.class);
            return ir != null && ir.hasIrEmitter();
        } catch (RuntimeException failure) { return false; }
    }

    enum IrSupport { MISSING, UNKNOWN, SUPPORTED, OUT_OF_RANGE }

    static IrSupport checkIr(Context context, IrProfile profile) {
        if (!hasIr(context)) return IrSupport.MISSING;
        try {
            ConsumerIrManager ir = context.getSystemService(ConsumerIrManager.class);
            ConsumerIrManager.CarrierFrequencyRange[] ranges = ir.getCarrierFrequencies();
            if (ranges == null || ranges.length == 0) return IrSupport.UNKNOWN;
            for (ConsumerIrManager.CarrierFrequencyRange range : ranges) {
                if (range.getMinFrequency() <= profile.frequency && profile.frequency <= range.getMaxFrequency())
                    return IrSupport.SUPPORTED;
            }
            return IrSupport.OUT_OF_RANGE;
        } catch (RuntimeException unavailable) { return IrSupport.UNKNOWN; }
    }

    static String irIssue(Context context, IrSupport support, IrProfile profile) {
        return switch (support) {
            case MISSING -> context.getString(R.string.ir_missing);
            case OUT_OF_RANGE -> context.getString(R.string.ir_range, profile.frequency / 1000);
            default -> null;
        };
    }

    static IrProfile irProfile(Context context) {
        return IrProfile.valueOf(prefs(context).getString("tcl_ir_profile", IrProfile.TCL_38.name()));
    }

    static IrProfile checkedProfile(Context context) {
        IrProfile profile = irProfile(context);
        IrSupport support = checkIr(context, profile);
        if (support == IrSupport.MISSING || (support == IrSupport.OUT_OF_RANGE
                && !prefs(context).getBoolean("ir_verified_" + profile.name(), false)))
            throw new IllegalStateException(irIssue(context, support, profile));
        return profile;
    }

    static void sendIr(Context context, Key key) {
        transmit(context, checkedProfile(context), key);
    }

    static int[] signal(Key key) {
        if (key.ir < 0) throw new IllegalArgumentException("No IR command");
        return tclRca(key.ir);
    }

    static void transmit(Context context, IrProfile profile, Key key) {
        try {
            context.getSystemService(ConsumerIrManager.class).transmit(profile.frequency, signal(key));
        } catch (RuntimeException e) {
            throw new IllegalStateException(context.getString(R.string.ir_refused), e);
        }
    }

    static int[] tclRca(int scan) {
        // O scan TCL reúne o endereço do primeiro bloco e a tecla do segundo.
        int address = (scan >> 8) & 0xf;
        int command = scan & 0xff;
        int bits = (address << 20) | ((command ^ 0xff) << 12) | ((address ^ 0xf) << 8) | command;
        int[] pattern = new int[52];
        pattern[0] = 4000;
        pattern[1] = 4000;
        for (int bit = 0; bit < 24; bit++) {
            pattern[2 + 2 * bit] = 500;
            pattern[3 + 2 * bit] = (bits & (1 << (23 - bit))) == 0 ? 1000 : 2000;
        }
        pattern[50] = 500;
        pattern[51] = 8000;
        return pattern;
    }

    private Remote() {}
}
