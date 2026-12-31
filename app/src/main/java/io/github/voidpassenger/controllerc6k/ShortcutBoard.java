package io.github.voidpassenger.controllerc6k;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.List;
import static io.github.voidpassenger.controllerc6k.ShortcutLayout.*;

final class ShortcutBoard {
    interface Targets {
        void add(Action action, float x, float y, float side);
    }

    // One geometry for the editor, the bitmap and both halves of each clickable rocker.
    static void draw(Canvas canvas, List<Control> controls, Palette p, float width, float height,
                     ButtonStyle.Style style, Control selected, Targets targets) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float unit = Math.min(width / WIDTH, height / HEIGHT);
        for (Control c : controls) {
            float x = c.x / WIDTH * width, y = c.y / HEIGHT * height;
            float size = c.size * unit, r = size * .5f;
            boolean pair = c.action.paired(), power = c.action == Action.POWER;
            float dx = pair && !c.vertical ? size * .63f : 0;
            float dy = pair && c.vertical ? size * .63f : 0;
            canvas.save();
            canvas.translate(x, y);
            canvas.rotate(c.rotation);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(power ? p.powerBackground() : p.key());
            canvas.drawRoundRect(-dx-r, -dy-r, dx+r, dy+r, r, r, paint);
            if (pair) {
                paint.setColor(p.muted());
                paint.setStrokeWidth(unit);
                canvas.drawLine(-dy * .35f, -dx * .35f, dy * .35f, dx * .35f, paint);
                mark(canvas, c.end(true), p.text(), -dx, -dy, size, style);
                mark(canvas, c.end(false), p.text(), dx, dy, size, style);
            } else {
                mark(canvas, c.action, power ? p.power() : p.text(), 0, 0, size, style);
            }
            if (c == selected) {
                paint.setColor(p.highlight());
                paint.setStrokeWidth(unit * 2);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawRoundRect(-dx-r, -dy-r, dx+r, dy+r, r, r, paint);
            }
            canvas.restore();
            if (targets == null) continue;
            if (pair) {
                float xOff = c.dx() * unit, yOff = c.dy() * unit;
                float side = Math.min(size, 2 * Math.max(Math.abs(xOff), Math.abs(yOff)));
                targets.add(c.end(true), x - xOff, y - yOff, side);
                targets.add(c.end(false), x + xOff, y + yOff, side);
            } else {
                targets.add(c.action, x, y, size);
            }
        }
    }

    private static void mark(Canvas canvas, Action action, int tint, float x, float y, float diameter, ButtonStyle.Style style) {
        float r = diameter * .31f;
        Marks.draw(canvas, action.icon, tint, x-r, y-r, 2*r, style);
    }

    private ShortcutBoard() {}
}
