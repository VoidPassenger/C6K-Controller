package io.github.voidpassenger.controllerc6k;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

final class ButtonStyle {
    enum Style {
        CLASSIC(R.string.classic), BOLD(R.string.bold), LINE(R.string.line_style);
        final int label;
        Style(int label) { this.label = label; }
        static Style read(SharedPreferences prefs) {
            if (!prefs.contains("button_art")) return prefs.getBoolean("bold_icons", false) ? BOLD : CLASSIC;
            try { return valueOf(prefs.getString("button_art", CLASSIC.name())); }
            catch (IllegalArgumentException invalid) { return CLASSIC; }
        }
    }

    Style style;
    boolean inverted;
    int percent, rounding;
    private final boolean light;
    private final Palette p;

    ButtonStyle(SharedPreferences prefs, Palette palette) {
        p = palette;
        light = prefs.getInt("theme", 0) == 1;
        style = Style.read(prefs);
        inverted = prefs.getBoolean("invert_buttons", false);
        rounding = prefs.getInt("rounding", 100);
        percent = prefs.getInt("key_scale", 100);
    }

    int fill() { return !inverted ? p.panel() : light ? 0xff121318 : 0xffffffff; }
    int ink() { return !inverted ? p.text() : light ? 0xffffffff : 0xff111217; }
    int stroke() { return !inverted ? p.line() : light ? 0xff42434a : 0xffdbdde4; }
    int center() { return !inverted ? p.accentBackground() : light ? 0xff383a40 : 0xffdfe1e6; }
    int power() { return inverted ? (light ? 0xffff6477 : 0xffcd1833) : p.power(); }
    float radius(float width) { return width * rounding / 200f; }
    int size(int dp) { return Math.round(dp * percent / 100f); }

    void edit(MainActivity app, LinearLayout body, Runnable saved) {
        View preview = new View(app) {
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float cell = getWidth()/4f;
                float d = Math.min(cell - app.dp(6), app.dp(size(48)));
                float r = radius(d);
                String[] marks = {"apps", "home", "back", "power"};
                for (int i = 0; i < marks.length; i++) {
                    float x = cell * (i+.5f), y = getHeight()/2f;
                    paint.setColor(i == 3 && !inverted ? p.powerBackground() : fill());
                    canvas.drawRoundRect(x-d/2, y-d/2, x+d/2, y+d/2, r, r, paint);
                    Marks.draw(canvas, marks[i], i==3 ? power() : ink(), x-d*.24f, y-d*.24f, d*.48f, style);
                }
            }
        };
        preview.setBackground(app.shape(p.background(), 22, p.line()));
        body.addView(preview, new LinearLayout.LayoutParams(-1, app.dp(94)));
        LinearLayout styles = app.row();
        styles.setPadding(0, app.dp(14), 0, app.dp(8));
        body.addView(styles);
        Style[] options = Style.values();
        TextView[] labels = new TextView[options.length];
        TextView inverse = app.pill("", p.panel(), p.text(), 14);
        body.addView(inverse, new LinearLayout.LayoutParams(-1, app.dp(48)));
        Runnable update = () -> {
            for (int i = 0; i < options.length; i++) selected(app, labels[i], style == options[i]);
            selected(app, inverse, inverted);
            inverse.setText(app.getString(inverted ? R.string.inverted : R.string.invert));
            inverse.setContentDescription(inverse.getText());
            preview.invalidate();
        };
        for (int i = 0; i < options.length; i++) {
            Style option = options[i];
            TextView choice = app.pill(app.getString(option.label), p.panel(), p.text(), 14);
            Appearance.fitText(choice);
            labels[i] = choice;
            app.addCell(styles, choice, 48, i < options.length - 1);
            app.click(choice, app.getString(option.label), () -> { style = option; update.run(); });
        }
        app.click(inverse, app.getString(R.string.invert), () -> { inverted = !inverted; update.run(); });
        update.run();
        SeekBar scale = slider(app, body, app.getString(R.string.size), 100, 145, percent, v -> { percent = v; preview.invalidate(); });
        SeekBar corners = slider(app, body, app.getString(R.string.roundness), 0, 100, rounding, v -> { rounding = v; preview.invalidate(); });
        app.paragraph(body, app.getString(R.string.round_hint));
        TextView save = app.link(body, app.getString(R.string.save_style), () -> {
            Remote.prefs(app).edit().putString("button_art", style.name()).remove("bold_icons").putBoolean("invert_buttons", inverted)
                .putInt("rounding", rounding).putInt("key_scale", percent).apply();
            saved.run();
        });
        save.setTextColor(android.graphics.Color.WHITE);
        save.setBackground(app.button(p.action(), 25, 0));
        TextView reset = app.label(app.getString(R.string.reset), 14, p.muted(), true);
        reset.setGravity(Gravity.CENTER);
        body.addView(reset, new LinearLayout.LayoutParams(-1, app.dp(48)));
        app.click(reset, app.getString(R.string.reset), () -> {
            style = Style.CLASSIC;
            inverted = false;
            scale.setProgress(0);
            corners.setProgress(100);
            update.run();
        });
    }

    private void selected(MainActivity app, TextView view, boolean active) {
        view.setSelected(active);
        view.setTextColor(active ? p.highlight() : p.text());
        view.setBackground(app.shape(active ? p.highlightSurface() : p.panel(), 22, active ? p.highlight() : 0));
    }

    static SeekBar slider(MainActivity app, LinearLayout body, String title, int min, int max, int initial,
                          java.util.function.IntConsumer update) {
        Palette p = app.palette();
        LinearLayout line = app.row();
        line.setPadding(app.dp(4), app.dp(15), app.dp(4), 0);
        line.addView(app.label(title, 15, p.text(), true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView value = app.label(initial + "%", 14, p.highlight(), true);
        line.addView(value);
        body.addView(line);
        SeekBar bar = new SeekBar(app);
        bar.setMax(max - min);
        bar.setProgress(initial - min);
        bar.setContentDescription(title);
        bar.setThumbTintList(ColorStateList.valueOf(p.highlight()));
        bar.setProgressTintList(ColorStateList.valueOf(p.highlight()));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
            public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                value.setText((progress + min) + "%");
                update.accept(progress + min);
            }
        });
        body.addView(bar, new LinearLayout.LayoutParams(-1, app.dp(44)));
        return bar;
    }
}
