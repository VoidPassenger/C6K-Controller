package io.github.voidpassenger.controllerc6k;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;

final class ShortcutLayout {
    static int widgetPadSize(int widthDp, int heightDp) {
        // Allow for 6 dp padding on each edge, two 44 dp columns and launcher rounding.
        int width = widthDp > 0 ? widthDp : 250;
        int height = heightDp > 0 ? heightDp : 160;
        int side = Math.min(132, Math.min(width - 104, height - 16));
        return side < 90 ? 0 : side - side % 3;
    }

    enum Style {
        SIMPLE(R.string.simple), FULL(R.string.full), MEDIA(R.string.media), TV(R.string.tv), CUSTOM(R.string.custom);
        final int label;
        Style(int label) { this.label = label; }
    }

    enum Action {
        OPEN(R.string.open_app, "open", null),
        POWER(Remote.Key.POWER),
        INPUT(R.string.next_input, "input", Remote.Key.INPUT),
        HOME(Remote.Key.HOME), BACK(Remote.Key.BACK), NETFLIX(R.string.netflix, "netflix", Remote.Key.NETFLIX),
        UP(Remote.Key.UP), DOWN(Remote.Key.DOWN),
        LEFT(R.string.left, "chevron_left", Remote.Key.LEFT), RIGHT(R.string.right, "right", Remote.Key.RIGHT),
        OK(Remote.Key.OK), VOL_DOWN(Remote.Key.VOL_DOWN), VOL_UP(Remote.Key.VOL_UP),
        CH_DOWN(Remote.Key.CH_DOWN), CH_UP(Remote.Key.CH_UP), MUTE(Remote.Key.MUTE),
        MENU(Remote.Key.MENU), INFO(Remote.Key.INFO), TV(Remote.Key.TV),
        ASSISTANT(Remote.Key.ASSISTANT),
        VOLUME(R.string.volume_pair, "plus", null), CHANNEL(R.string.channels, "up", null),
        YOUTUBE(R.string.youtube, "youtube", Remote.Key.YOUTUBE),
        REWIND(R.string.rewind, "rewind", Remote.Key.LEFT),
        PLAY(R.string.play, "play_pause", Remote.Key.OK),
        FORWARD(R.string.forward, "forward", Remote.Key.RIGHT);

        final int label;
        final String icon;
        final Remote.Key key;
        Action(Remote.Key key) { this(key.label, key.icon, key); }
        Action(int label, String icon, Remote.Key key) {
            this.label = label;
            this.icon = icon;
            this.key = key;
        }
        boolean paired() { return this == VOLUME || this == CHANNEL; }
    }

    static final int WIDTH = 260, HEIGHT = 156, MIN = 18, MAX = 64;
    static final int[] ICON_SIZES = {26, 32, 39};
    static final Action[] COMPACT = {Action.POWER, Action.BACK, Action.HOME, Action.VOL_DOWN, Action.VOL_UP, Action.OPEN};
    static final Action[] LOCKED = {Action.POWER, Action.BACK, Action.HOME, Action.MUTE, Action.VOL_DOWN, Action.VOL_UP};
    private static final Action[] DEFAULTS = {
        Action.POWER, null, Action.UP, null, Action.NETFLIX,
        Action.INPUT, Action.LEFT, Action.OK, Action.RIGHT, Action.HOME,
        Action.BACK, null, Action.DOWN, null, Action.OPEN
    };

    static final class Control {
        Action action;
        float x, y;
        int size, rotation;
        boolean vertical;

        Control(Action action, float x, float y, int size, int rotation, boolean vertical) {
            this.action = action;
            this.x = x;
            this.y = y;
            this.size = Math.max(MIN, Math.min(MAX, size));
            this.rotation = Math.max(-180, Math.min(180, rotation));
            this.vertical = vertical;
            fit();
        }

        float dx() { return offset(true); }
        float dy() { return offset(false); }
        private float offset(boolean horizontal) {
            if (!action.paired()) return 0;
            double angle = Math.toRadians(rotation + (vertical ? 90 : 0));
            return size * .63f * (float) (horizontal ? Math.cos(angle) : Math.sin(angle));
        }

        void fit() {
            float halfW = size / 2f + Math.abs(dx()) + 1;
            float halfH = size / 2f + Math.abs(dy()) + 1;
            x = Math.max(halfW, Math.min(WIDTH - halfW, x));
            y = Math.max(halfH, Math.min(HEIGHT - halfH, y));
        }

        Action end(boolean first) {
            boolean increase = vertical == first;
            if (action == Action.VOLUME) return increase ? Action.VOL_UP : Action.VOL_DOWN;
            return increase ? Action.CH_UP : Action.CH_DOWN;
        }
    }

    static List<Control> controls(SharedPreferences prefs, boolean widget) {
        String saved = prefs.getString(styleKey(widget) + "_layout", null);
        if (saved != null) {
            try {
                JSONArray array = new JSONArray(saved);
                List<Control> list = new ArrayList<>();
                for (int i = 0; i < array.length(); i++) {
                    JSONArray item = array.getJSONArray(i);
                    list.add(new Control(Action.valueOf(item.getString(0)), (float) item.getDouble(1),
                        (float) item.getDouble(2), item.getInt(3), item.getInt(4), item.getBoolean(5)));
                }
                if (!list.isEmpty()) return list;
            } catch (JSONException | IllegalArgumentException invalid) {
                // Recover the last valid grid when upgrading or restoring preferences.
            }
        }
        return grid(prefs);
    }

    static List<Control> preset(Style style) {
        List<Control> list = new ArrayList<>();
        Action[] top = style == Style.MEDIA
            ? new Action[]{Action.BACK, Action.NETFLIX, Action.YOUTUBE, Action.POWER}
            : new Action[]{Action.INPUT, Action.TV, Action.INFO, Action.POWER};
        for (int i=0; i<4; i++) list.add(new Control(top[i], 34+64*i, 25, 40, 0, true));
        if (style == Style.MEDIA) {
            list.add(new Control(Action.REWIND, 56, 78, 44, 0, true));
            list.add(new Control(Action.PLAY, 130, 78, 54, 0, true));
            list.add(new Control(Action.FORWARD, 204, 78, 44, 0, true));
            list.add(new Control(Action.MUTE, 34, 131, 40, 0, true));
            list.add(new Control(Action.VOLUME, 130, 131, 40, 0, false));
            list.add(new Control(Action.OPEN, 226, 131, 40, 0, true));
        } else {
            list.add(new Control(Action.CHANNEL, 34, 102, 44, 0, true));
            list.add(new Control(Action.VOLUME, 226, 102, 44, 0, true));
            list.add(new Control(Action.MUTE, 98, 77, 40, 0, true));
            list.add(new Control(Action.BACK, 162, 77, 40, 0, true));
            list.add(new Control(Action.HOME, 98, 130, 40, 0, true));
            list.add(new Control(Action.OPEN, 162, 130, 40, 0, true));
        }
        return list;
    }

    static List<Control> grid(SharedPreferences prefs) {
        List<Control> list = new ArrayList<>();
        for (int i = 0; i < DEFAULTS.length; i++) {
            Action action = DEFAULTS[i];
            int size = 32;
            if (prefs != null && prefs.contains("shortcut_action_" + i)) {
                String raw = prefs.getString("shortcut_action_" + i, "");
                if (raw.isEmpty()) continue;
                try { action = Action.valueOf(raw); } catch (IllegalArgumentException ignored) { continue; }
                int index = prefs.getInt("shortcut_size_" + i, 1);
                if (index >= 0 && index < ICON_SIZES.length) size = ICON_SIZES[index];
            }
            if (action != null) list.add(new Control(action, 26 + 52 * (i % 5), 26 + 52 * (i / 5), size, 0, true));
        }
        return list.isEmpty() ? grid(null) : list;
    }

    static void save(SharedPreferences prefs, boolean widget, List<Control> controls) {
        JSONArray data = new JSONArray();
        try {
            for (Control c : controls) {
                data.put(new JSONArray().put(c.action.name()).put(c.x).put(c.y).put(c.size).put(c.rotation).put(c.vertical));
            }
        } catch (JSONException invalid) { throw new IllegalArgumentException(invalid); }
        String key = styleKey(widget);
        prefs.edit().putString(key + "_layout", data.toString()).putString(key, Style.CUSTOM.name()).apply();
    }

    static Style style(SharedPreferences prefs, boolean widget) {
        String fallback = widget || prefs.getBoolean("notification_full", false) ? "FULL" : "SIMPLE";
        return Style.valueOf(prefs.getString(styleKey(widget), fallback));
    }

    static String styleKey(boolean widget) { return widget ? "widget_style" : "notification_style"; }
    private ShortcutLayout() {}
}
