package io.github.voidpassenger.controllerc6k;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

enum RemoteDesign {
    FULL(R.string.design_full, R.string.design_full_hint),
    INSET(R.string.design_inset, R.string.design_inset_hint),
    PLAIN(R.string.borderless, R.string.design_plain_hint);

    final int label, detail;
    RemoteDesign(int label, int detail) { this.label = label; this.detail = detail; }

    // Read the original two flags so upgrades preserve the existing spacing.
    static RemoteDesign read(SharedPreferences prefs) {
        if (prefs.getBoolean("borderless", false)) return PLAIN;
        return prefs.getBoolean("extend_control", true) ? FULL : INSET;
    }

    static void choose(MainActivity app, SharedPreferences prefs, Runnable apply) {
        LinearLayout body = app.openSheet(app.getString(R.string.design), "remote_design");
        Palette p = app.palette();
        int theme = prefs.getInt("theme", 0);
        for (RemoteDesign design : values()) {
            boolean selected = read(prefs) == design;
            LinearLayout card = app.row();
            card.setPadding(app.dp(12), app.dp(10), app.dp(14), app.dp(10));
            card.setBackground(app.button(selected ? p.highlightSurface() : p.panel(), 20,
                selected ? p.highlight() : 0));
            card.addView(design.preview(app, theme), new LinearLayout.LayoutParams(app.dp(50), app.dp(88)));
            LinearLayout text = app.column();
            text.setPaddingRelative(app.dp(15), 0, app.dp(7), 0);
            text.addView(app.label(app.getString(design.label), 16, p.text(), true));
            TextView hint = app.label(app.getString(design.detail), 13, p.muted(), false);
            hint.setPadding(0, app.dp(5), 0, 0);
            text.addView(hint);
            card.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
            card.addView(app.symbol(selected ? "check" : "right", selected ? p.highlight() : p.muted(), 19),
                new LinearLayout.LayoutParams(app.dp(22), app.dp(24)));
            card.setSelected(selected);
            app.click(card, app.getString(design.label) + ", " + app.getString(design.detail), () -> {
                if (selected) { app.closeSheet(); return; }
                prefs.edit().putBoolean("borderless", design == PLAIN)
                    .putBoolean("extend_control", design != INSET).apply();
                apply.run();
            });
            body.addView(card, new LinearLayout.LayoutParams(-1, -2));
            app.spacer(body, 9);
        }
    }

    private View preview(MainActivity app, int theme) {
        Palette p = app.palette();
        return new View(app) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                canvas.scale(getWidth() / 50f, getHeight() / 88f);
                int ink = RemoteDesign.this == PLAIN ? p.text() : Palette.darkHeader(theme) ? 0xffffffff : 0xff171717;
                paint.setColor(RemoteDesign.this == PLAIN ? p.background() : Palette.header(theme));
                canvas.drawRoundRect(0, 0, 50, 88, 9, 9, paint);
                paint.setColor(ink);
                canvas.drawRoundRect(16, 6, 34, 8, 1, 1, paint);
                canvas.drawCircle(7, 7, 1.6f, paint);
                canvas.drawCircle(43, 7, 1.6f, paint);
                int gutter = RemoteDesign.this == INSET ? 3 : 0;
                paint.setColor(p.background());
                canvas.drawRoundRect(gutter, 14, 50-gutter, 88-gutter, 9, 9, paint);
                paint.setColor(p.text());
                for (int x : new int[]{12, 25, 38}) {
                    canvas.drawCircle(x, 23, 2.4f, paint);
                    canvas.drawCircle(x, 60, 2.4f, paint);
                }
                paint.setColor(p.power());
                canvas.drawCircle(38, 23, 2.5f, paint);
                paint.setColor(p.text());
                paint.setAlpha(60);
                canvas.drawCircle(25, 42, 12, paint);
                canvas.drawRoundRect(10, 67, 15, 80, 3, 3, paint);
                canvas.drawRoundRect(35, 67, 40, 80, 3, 3, paint);
                paint.setColor(p.text());
                canvas.drawCircle(25, 42, 4.4f, paint);
                canvas.drawCircle(25, 73, 2.5f, paint);
            }
        };
    }
}
