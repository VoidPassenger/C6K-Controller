package io.github.voidpassenger.controllerc6k;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Appearance {
    private final MainActivity app;
    private final Palette p;
    private final Runnable saved;
    private Palette.Accent accent;
    private LauncherIcon launcher;

    Appearance(MainActivity activity, Runnable saved) {
        app = activity;
        p = activity.palette();
        this.saved = saved;
        accent = p.selection();
        launcher = LauncherIcon.selected(Remote.prefs(app));
    }

    private int dp(int value) { return app.dp(value); }

    void colors() {
        LinearLayout body = app.openSheet(app.getString(R.string.accent_color), "accent_color");
        LinearLayout preview = app.row();
        preview.setPadding(dp(16), dp(14), dp(16), dp(14));
        body.addView(preview);
        ImageView chip = new ImageView(app);
        preview.addView(chip, new LinearLayout.LayoutParams(dp(46), dp(46)));
        TextView name = app.label("", 17, p.text(), true);
        name.setPaddingRelative(dp(12), 0, dp(8), 0);
        preview.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        View check = app.symbol("check", Color.WHITE, 16);
        preview.addView(check, new LinearLayout.LayoutParams(dp(24), dp(24)));
        app.spacer(body, 14);
        Palette.Accent[] choices = Palette.Accent.values();
        FrameLayout[] slots = new FrameLayout[choices.length];
        int columns = app.maxWidth() < 300 ? 4 : 5;
        LinearLayout row = null;
        for (int i = 0; i < choices.length; i++) {
            if (i % columns == 0) {
                row = app.row();
                body.addView(row);
            }
            slots[i] = new FrameLayout(app);
            app.addCell(row, slots[i], 56, false);
        }
        for (int i = choices.length; i % columns != 0; i++) app.addCell(row, new View(app), 56, false);
        app.spacer(body, 12);
        TextView save = saveButton(body, () -> {
            Remote.prefs(app).edit().putString("ui_accent", accent.name()).apply();
            saved.run();
        });
        Runnable update = () -> {
            int ink = p.light() ? accent.onLight : accent.onDark;
            preview.setBackground(app.shape(p.panel(), 20, 0));
            chip.setImageResource(launcher.image(app, accent));
            name.setText(accent.label);
            name.setTextColor(ink);
            check.setBackground(app.shape(accent.solid, 12, 0));
            save.setBackground(app.button(accent.solid, 25, 0));
            for (int i = 0; i < choices.length; i++) {
                Palette.Accent color = choices[i];
                boolean selected = color == accent;
                FrameLayout cell = slots[i];
                cell.setSelected(selected);
                cell.removeAllViews();
                int swatch = p.light() ? color.solid : color.onDark;
                if (selected) {
                    View outline = new View(app);
                    GradientDrawable ring = app.shape(Color.TRANSPARENT, 24, 0);
                    ring.setStroke(dp(2), swatch);
                    outline.setBackground(ring);
                    cell.addView(outline, new FrameLayout.LayoutParams(dp(46), dp(46), Gravity.CENTER));
                }
                View disc = selected ? app.symbol("check", p.light() ? Color.WHITE : 0xff17151f, 21) : new View(app);
                disc.setBackground(app.shape(swatch, 18, 0));
                cell.addView(disc, new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER));
            }
        };
        for (int i = 0; i < choices.length; i++) {
            Palette.Accent color = choices[i];
            app.click(slots[i], app.getString(color.label), () -> { accent = color; update.run(); });
        }
        update.run();
    }

    void launcher() {
        LinearLayout body = app.openSheet(app.getString(R.string.launcher_icon), "launcher_icon");
        LinearLayout choices = app.row();
        app.spacer(body, 6);
        body.addView(choices);
        app.spacer(body, 18);
        LauncherIcon[] icons = LauncherIcon.values();
        TextView[] labels = new TextView[icons.length];
        Runnable update = () -> {
            for (int i = 0; i < icons.length; i++) {
                View card = choices.getChildAt(i);
                boolean active = icons[i] == launcher;
                labels[i].setTextColor(active ? p.highlight() : p.text());
                card.setSelected(active);
                card.setBackground(app.button(active ? p.highlightSurface() : p.panel(), 20, active ? p.highlight() : 0));
            }
        };
        for (int i = 0; i < icons.length; i++) {
            LauncherIcon option = icons[i];
            LinearLayout card = app.column();
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(5), dp(15), dp(5), dp(11));
            ImageView image = new ImageView(app);
            image.setImageResource(option.image(app, accent));
            int side = dp(Math.min(74, Math.max(40, (app.maxWidth() - 100) / 3)));
            card.addView(image, new LinearLayout.LayoutParams(side, side));
            app.spacer(card, 8);
            TextView title = app.label(app.getString(option.label), 14, p.text(), true);
            title.setGravity(Gravity.CENTER);
            fitText(title);
            labels[i] = title;
            card.addView(title, new LinearLayout.LayoutParams(-1, dp(23)));
            app.addCell(choices, card, -2, i + 1 < icons.length);
            app.click(card, app.getString(option.label), () -> { launcher = option; update.run(); });
        }
        update.run();
        saveButton(body, () -> {
            Remote.prefs(app).edit().putString("launcher_icon", launcher.name()).apply();
            saved.run();
        });
    }

    static void fitText(TextView label) {
        label.setMaxLines(1);
        label.setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, TypedValue.COMPLEX_UNIT_SP);
    }

    private TextView saveButton(LinearLayout body, Runnable action) {
        TextView button = app.link(body, app.getString(R.string.apply_style), action);
        button.setTextColor(Color.WHITE);
        button.setBackground(app.button(p.action(), 25, 0));
        return button;
    }
}
