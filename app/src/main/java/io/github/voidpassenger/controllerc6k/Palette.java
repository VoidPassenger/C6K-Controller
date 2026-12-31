package io.github.voidpassenger.controllerc6k;

import android.content.SharedPreferences;

record Palette(int background, int panel, int key, int line, int text, int muted,
               int accent, int accentBackground, int accentInk, int power, int powerBackground,
               Accent selection, boolean light) {
    // Each highlight has a separate ink for light and dark surfaces, and a darker
    // solid for buttons with white lettering. Power never uses the highlight.
    enum Accent {
        RED(R.string.tint_red, 0xffff8293, 0xffaf1637, 0xffc71f42),
        ORANGE(R.string.tint_orange, 0xffffad76, 0xff993e0b, 0xffad4511),
        GOLD(R.string.tint_gold, 0xffffd471, 0xff795400, 0xff916000),
        GREEN(R.string.tint_green, 0xff95df96, 0xff1a6a39, 0xff16723d),
        MINT(R.string.tint_mint, 0xff66dfcf, 0xff00665e, 0xff00786c),
        CYAN(R.string.tint_cyan, 0xff70dbff, 0xff006083, 0xff016e91),
        BLUE(R.string.tint_blue, 0xff90bcff, 0xff1f51b6, 0xff245ec8),
        INDIGO(R.string.tint_indigo, 0xffacafff, 0xff4844ba, 0xff554ace),
        VIOLET(R.string.tint_violet, 0xffd3a4ff, 0xff7728b3, 0xff8232c2),
        PINK(R.string.tint_pink, 0xffff9cce, 0xffaa1b63, 0xffb52070);

        final int label, onDark, onLight, solid;
        Accent(int label, int onDark, int onLight, int solid) {
            this.label = label;
            this.onDark = onDark;
            this.onLight = onLight;
            this.solid = solid;
        }

        static Accent read(SharedPreferences preferences) {
            try { return valueOf(preferences.getString("ui_accent", RED.name())); }
            catch (IllegalArgumentException invalid) { return RED; }
        }
    }

    int highlight() { return light ? selection.onLight : selection.onDark; }
    int highlightSurface() {
        // Mix into the actual surface so the tint stays subtle on AMOLED and purple.
        int fg = highlight(), bg = background;
        int r = ((fg >> 16 & 255) + 7 * (bg >> 16 & 255)) / 8;
        int g = ((fg >> 8 & 255) + 7 * (bg >> 8 & 255)) / 8;
        int b = ((fg & 255) + 7 * (bg & 255)) / 8;
        return 0xff000000 | r << 16 | g << 8 | b;
    }
    int action() { return selection.solid; }
    int pressedTint() { return (highlight() & 0xffffff) | 0x26000000; }

    static final int PURPLE = 3;
    static boolean darkHeader(int theme) { return theme == 1 || theme == PURPLE; }
    static int header(int theme) {
        return theme == PURPLE ? 0xff180c24 : darkHeader(theme) ? 0xff121212 : 0xfffafafa;
    }

    static Palette at(int theme) { return at(theme, theme == PURPLE ? Accent.VIOLET : Accent.RED); }

    static Palette at(int theme, Accent choice) {
        return switch (theme) {
            case 1 -> new Palette(0xfff2f3f6, 0xffffffff, 0xffe2e4ea, 0xffd9dce2, 0xff18191d,
                0xff61636c, 0xff292929, 0xfffdfdff, 0xff181818, 0xffc31f3e, 0xffffe3e8, choice, true);
            case 2 -> new Palette(0xff000000, 0xff111111, 0xff191919, 0xff292929, 0xfff5f5f5,
                0xffa3a3a3, 0xffdedede, 0xff292929, 0xfffafafa, 0xffff7b8c, 0xff35141e, choice, false);
            case PURPLE -> new Palette(0xff321150, 0xff4b2070, 0xff602f8d, 0xff7742a3, 0xfffdf8ff,
                0xffd5bee8, 0xffeadbff, 0xff8042b3, 0xffffffff, 0xffff7185, 0xff49212d, choice, false);
            default -> new Palette(0xff141519, 0xff222329, 0xff2a2c33, 0xff35373f, 0xfff8f8fc,
                0xffb2b4be, 0xffe4e5eb, 0xff41434d, 0xfffafafa, 0xffff7185, 0xff49212d, choice, false);
        };
    }
}
