package io.github.voidpassenger.controllerc6k;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.List;
import static io.github.voidpassenger.controllerc6k.ShortcutLayout.*;

final class ShortcutEditor {
    private final MainActivity app;
    private final Palette p;
    private final ButtonStyle.Style art;
    private final LinearLayout body;
    private final boolean widget;
    private final Runnable saved;
    private final List<Control> controls;
    private Control current;
    private Preview preview;
    private TextView name, sizeValue, angleValue, orientation;
    private SeekBar size, angle;

    ShortcutEditor(MainActivity app, LinearLayout body, boolean widget, Runnable saved) {
        this.app = app;
        this.body = body;
        this.widget = widget;
        this.saved = saved;
        p = app.palette();
        art = ButtonStyle.Style.read(Remote.prefs(app));
        controls = controls(Remote.prefs(app), widget);
        current = controls.get(0);
        editor();
    }

    private void editor() {
        body.removeAllViews();
        app.paragraph(body, widget ? app.getString(R.string.select_hint)
            : app.getString(R.string.drag_hint));
        preview = new Preview();
        body.addView(preview, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout info = row();
        name = app.label("", 15, p.text(), true);
        info.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        orientation = app.pill("", p.highlightSurface(), p.highlight(), 13);
        info.addView(orientation, new LinearLayout.LayoutParams(app.dp(120), app.dp(40)));
        app.click(orientation, app.getString(R.string.orientation), () -> {
            current.vertical = !current.vertical;
            current.fit();
            refresh();
        });
        LinearLayout sizeRow = row();
        size = slider(sizeRow, app.getString(R.string.size), MAX-MIN);
        sizeValue = value(sizeRow);
        LinearLayout angleRow = row();
        angle = slider(angleRow, app.getString(R.string.rotation), 360);
        angleValue = value(angleRow);
        app.click(angleValue, app.getString(R.string.reset_angle), () -> angle.setProgress(180));
        LinearLayout tools = row();
        tool(tools, app.getString(R.string.add), () -> picker(false), true);
        tool(tools, app.getString(R.string.replace), () -> picker(true), true);
        tool(tools, app.getString(R.string.remove), () -> {
            if (controls.size() == 1) {
                android.widget.Toast.makeText(app, app.getString(R.string.one_required), android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            controls.remove(current);
            select(controls.get(controls.size()-1));
        }, false);
        app.link(body, app.getString(R.string.save_layout), () -> {
            save(Remote.prefs(app), widget, controls);
            saved.run();
        });
        select(current);
    }

    private LinearLayout row() {
        LinearLayout row = app.row();
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = app.dp(6);
        body.addView(row, params);
        return row;
    }

    private void tool(LinearLayout row, String title, Runnable action, boolean gap) {
        TextView button = app.pill(title, p.key(), p.text(), 13);
        button.setMaxLines(2);
        button.setAutoSizeTextTypeUniformWithConfiguration(10, 13, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        app.click(button, title, action);
        app.addCell(row, button, 46, gap);
    }

    private TextView value(LinearLayout row) {
        TextView text = app.label("", 14, p.highlight(), true);
        text.setGravity(Gravity.CENTER);
        row.addView(text, new LinearLayout.LayoutParams(app.dp(55), app.dp(42)));
        return text;
    }

    private SeekBar slider(LinearLayout row, String title, int max) {
        row.addView(app.label(title, 14, p.muted(), false), new LinearLayout.LayoutParams(app.dp(74), -2));
        SeekBar bar = new SeekBar(app);
        bar.setContentDescription(title);
        bar.setMax(max);
        bar.setThumbTintList(ColorStateList.valueOf(p.highlight()));
        bar.setProgressTintList(ColorStateList.valueOf(p.highlight()));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar view, int progress, boolean user) {
                if (view == size) current.size = progress + MIN;
                else current.rotation = progress - 180;
                current.fit();
                refresh();
            }
            public void onStartTrackingTouch(SeekBar view) {}
            public void onStopTrackingTouch(SeekBar view) {}
        });
        row.addView(bar, new LinearLayout.LayoutParams(0, app.dp(42), 1));
        return bar;
    }

    private void select(Control control) {
        current = control;
        size.setProgress(current.size - MIN);
        angle.setProgress(current.rotation + 180);
        refresh();
    }

    private void refresh() {
        name.setText(app.getString(current.action.label));
        orientation.setVisibility(current.action.paired() ? View.VISIBLE : View.INVISIBLE);
        orientation.setText(current.vertical ? app.getString(R.string.vertical) : app.getString(R.string.horizontal));
        orientation.setContentDescription(current.vertical ? app.getString(R.string.to_horizontal) : app.getString(R.string.to_vertical));
        sizeValue.setText(Integer.toString(current.size));
        angleValue.setText(current.rotation + "°");
        preview.setContentDescription(app.getString(R.string.preview, app.getString(current.action.label)));
        preview.invalidate();
    }

    private void picker(boolean replace) {
        body.removeAllViews();
        app.paragraph(body, replace ? app.getString(R.string.replace_named, app.getString(current.action.label)) : app.getString(R.string.pick_button));
        tool(row(), app.getString(R.string.back_editor), this::editor, false);
        LinearLayout line = null;
        int i = 0;
        for (Action a : Action.values()) {
            if (i++ % 2 == 0) line = row();
            tool(line, app.getString(a.label), () -> {
                if (replace) {
                    current.action = a;
                    current.fit();
                } else {
                    current = new Control(a, WIDTH/2f, HEIGHT/2f, a.paired() ? 26 : 32, 0, true);
                    place(current);
                    controls.add(current);
                }
                editor();
            }, i % 2 != 0);
        }
    }

    // Find an open spot without snapping subsequent dragging to a grid.
    private void place(Control added) {
        float best = Float.NEGATIVE_INFINITY;
        for (int x=20; x<WIDTH; x+=8) for (int y=20; y<HEIGHT; y+=8) {
            float gap = Math.min(Math.min(x, WIDTH-x)-Math.abs(added.dx()), Math.min(y, HEIGHT-y)-Math.abs(added.dy()));
            for (Control other : controls) {
                float dx = Math.max(0, Math.abs(x-other.x) - Math.abs(added.dx()) - Math.abs(other.dx()));
                float dy = Math.max(0, Math.abs(y-other.y) - Math.abs(added.dy()) - Math.abs(other.dy()));
                gap = Math.min(gap, (float) Math.hypot(dx, dy) - other.size/2f);
            }
            if (gap > best) {
                best = gap;
                added.x = x;
                added.y = y;
            }
        }
        added.fit();
    }

    private final class Preview extends View {
        private float grabX, grabY;

        Preview() {
            super(app);
            setBackground(app.shape(p.panel(), 16, p.line()));
        }

        @Override protected void onMeasure(int width, int height) {
            int w = MeasureSpec.getSize(width);
            setMeasuredDimension(w, Math.round(w * (float) HEIGHT / WIDTH));
        }

        @Override protected void onDraw(Canvas canvas) {
            ShortcutBoard.draw(canvas, controls, p, getWidth(), getHeight(), art, current, null);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX() * WIDTH / getWidth(), y = event.getY() * HEIGHT / getHeight();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN -> {
                    for (int i=controls.size()-1; i>=0; i--) {
                        Control c = controls.get(i);
                        float dx = c.dx(), dy = c.dy();
                        float t = c.action.paired() ? ((x-c.x)*dx + (y-c.y)*dy)/(dx*dx + dy*dy) : 0;
                        t = Math.max(-1, Math.min(1, t));
                        if (Math.hypot(x-c.x-t*dx, y-c.y-t*dy) > c.size/2f + 3) continue;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        grabX = x-c.x;
                        grabY = y-c.y;
                        select(c);
                        return true;
                    }
                    return false;
                }
                case MotionEvent.ACTION_MOVE -> {
                    current.x = x-grabX;
                    current.y = y-grabY;
                    current.fit();
                    invalidate();
                }
                case MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_UP ->
                    getParent().requestDisallowInterceptTouchEvent(false);
            }
            return true;
        }
    }
}
