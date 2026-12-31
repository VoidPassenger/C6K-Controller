package io.github.voidpassenger.controllerc6k;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

final class Marks {
    private static final int BLUE = 0xff4285f4, RED = 0xffea4335, YELLOW = 0xfffbbc05, GREEN = 0xff34a853;
    static void draw(Canvas canvas, String name, int color, float x, float y, float size) {
        draw(canvas, name, color, x, y, size, ButtonStyle.Style.CLASSIC);
    }

    static void draw(Canvas canvas, String name, int color, float x, float y, float size, ButtonStyle.Style style) {
        boolean bold = style == ButtonStyle.Style.BOLD;
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(size / 24, size / 24);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStrokeWidth(bold ? 2.6f : 1.8f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);
        if (style == ButtonStyle.Style.LINE) {
            if (!name.equals("mic") && !name.equals("123") && !name.equals("power")) p.setStrokeWidth(1.65f);
            name = switch (name) {
                case "apps", "input", "menu", "mute", "home", "back", "tv", "settings",
                    "up", "down", "right", "chevron_left", "keyboard", "info" -> "line_" + name;
                default -> name;
            };
        }
        if (bold) name = switch (name) {
            case "back", "home", "menu", "apps", "mute", "input", "tv", "info", "up", "down", "right", "chevron_left" -> "alt_" + name;
            default -> name;
        };
        switch (name) {
            case "palette" -> {
                Path outline = new Path();
                outline.moveTo(12,3);
                outline.cubicTo(1,3,0,17,9,20.5f);
                outline.cubicTo(13,22,15,20,13.6f,17.6f);
                outline.cubicTo(12,14,15,13.6f,17.5f,13.6f);
                outline.cubicTo(24,13.6f,21,3,12,3);
                canvas.drawPath(outline,p);
                p.setStyle(Paint.Style.FILL);
                canvas.drawCircle(7,12,1.35f,p);
                canvas.drawCircle(10,7.7f,1.35f,p);
                canvas.drawCircle(15.3f,8.1f,1.35f,p);
            }
            case "app_icon" -> {
                canvas.drawRoundRect(3,3,21,21,5,5,p);
                canvas.drawCircle(12,12,4.5f,p);
                p.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12,12,1.6f,p);
            }
            case "line_apps" -> {
                canvas.drawRoundRect(3,3,10,10,2,2,p);
                canvas.drawRoundRect(3,14,10,21,2,2,p);
                canvas.drawRoundRect(14,14,21,21,2,2,p);
                canvas.drawCircle(17.5f,6.5f,3.5f,p);
            }
            case "line_menu" -> {
                for (int yPos = 5; yPos < 21; yPos += 7) {
                    line(canvas, p, 8, yPos, 21, yPos);
                    canvas.drawPoint(3.5f, yPos, p);
                }
            }
            case "line_mute" -> {
                line(canvas,p,2.5f,9,6,9,12,4,12,20,6,15,2.5f,15,2.5f,9);
                line(canvas,p,16,9.5f,21,14.5f);
                line(canvas,p,21,9.5f,16,14.5f);
            }
            case "line_input" -> {
                canvas.drawRoundRect(3,4,21,17,3,3,p);
                line(canvas,p,8,20.5f,16,20.5f);
                line(canvas,p,8,10.5f,15.5f,10.5f);
                line(canvas,p,12.5f,7.5f,15.5f,10.5f,12.5f,13.5f);
            }
            case "line_back" -> line(canvas,p,15.5f,4,7.5f,12,15.5f,20);
            case "line_home" -> {
                Path house = new Path();
                house.moveTo(4,10); house.lineTo(12,3); house.lineTo(20,10);
                house.lineTo(20,18); house.quadTo(20,21,17,21);
                house.lineTo(7,21); house.quadTo(4,21,4,18); house.close();
                canvas.drawPath(house, p);
                line(canvas,p,9.5f,16.5f,14.5f,16.5f);
            }
            case "line_settings" -> {
                line(canvas,p,3,7,6,7); line(canvas,p,12,7,21,7);
                line(canvas,p,3,17,12,17); line(canvas,p,18,17,21,17);
                canvas.drawCircle(9,7,3,p); canvas.drawCircle(15,17,3,p);
            }
            case "line_tv" -> {
                canvas.drawRoundRect(2.5f,6,21.5f,20,4,4,p);
                line(canvas,p,9,2.5f,12,6,15,2.5f);
                line(canvas,p,10.5f,10,15,13,10.5f,16,10.5f,10);
            }
            case "line_info" -> {
                canvas.drawRoundRect(3,3,21,21,6,6,p);
                line(canvas,p,11,11,12,11,12,16);
                line(canvas,p,10,16,14,16);
                canvas.drawPoint(12,7.5f,p);
            }
            case "line_keyboard" -> {
                canvas.drawRoundRect(2,4.5f,22,19.5f,3,3,p);
                for (int i=0; i<5; i++) canvas.drawPoint(5+3.5f*i,9,p);
                for (int i=0; i<4; i++) canvas.drawPoint(6.75f+3.5f*i,12,p);
                line(canvas,p,8,15,16,15);
            }
            case "line_up", "line_down", "line_right", "line_chevron_left" -> {
                canvas.rotate(switch (name) {
                    case "line_up" -> 0;
                    case "line_down" -> 180;
                    case "line_right" -> 90;
                    default -> -90;
                },12,12);
                line(canvas,p,6,15,12,9,18,15);
            }
            case "update" -> {
                canvas.drawArc(3, 3, 21, 21, -62, 314, false, p);
                line(canvas, p, 12, 6, 12, 16);
                line(canvas, p, 8, 12, 12, 16, 16, 12);
            }
            case "language" -> {
                canvas.drawCircle(12, 12, 9, p);
                canvas.drawOval(8, 3, 16, 21, p);
                canvas.drawLine(3, 12, 21, 12, p);
            }
            case "alt_apps" -> {
                p.setStyle(Paint.Style.FILL);
                for (int i=0; i<4; i++) canvas.drawCircle(7+10*(i%2), 7+10*(i/2), 4, p);
            }
            case "alt_menu" -> {
                p.setStyle(Paint.Style.FILL);
                for (int cy=5; cy<21; cy+=7) canvas.drawCircle(12, cy, 2.4f, p);
            }
            case "alt_home" -> {
                p.setStrokeWidth(2.1f);
                line(canvas,p,3,11,12,3,21,11,20,11,20,20,4,20,4,11,3,11);
                line(canvas,p,10,15,14,15);
            }
            case "alt_back" -> {
                line(canvas, p, 9, 4, 3, 10, 9, 16);
                Path path = new Path();
                path.moveTo(4, 10); path.lineTo(14, 10); path.quadTo(21, 10, 21, 19);
                canvas.drawPath(path,p);
            }
            case "alt_input" -> {
                p.setStrokeWidth(2.1f);
                line(canvas,p,9,5,9,3,21,3,21,21,9,21,9,19);
                p.setStyle(Paint.Style.FILL);
                line(canvas,p,2,10,10,10,10,6,17,12,10,18,10,14,2,14,2,10);
            }
            case "alt_tv" -> {
                p.setStyle(Paint.Style.FILL);
                Path screen = new Path(); screen.setFillType(Path.FillType.EVEN_ODD);
                screen.addRoundRect(1,3,23,18,3,3, Path.Direction.CW);
                screen.moveTo(10,6); screen.lineTo(16,10.5f); screen.lineTo(10,15); screen.close();
                canvas.drawPath(screen,p); canvas.drawRoundRect(6,19,18,21,1,1,p);
            }
            case "alt_mute" -> {
                p.setStyle(Paint.Style.FILL);
                line(canvas,p,2,9,6,9,12,4,12,20,6,15,2,15,2,9);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.2f);
                line(canvas,p,16,9,22,15); line(canvas,p,22,9,16,15);
            }
            case "alt_info" -> {
                Path info = new Path();
                info.setFillType(Path.FillType.EVEN_ODD);
                info.addCircle(12,12,10,Path.Direction.CW);
                info.addCircle(12,7,1.6f,Path.Direction.CW);
                info.addRoundRect(10.7f,10,13.3f,18.4f,1,1,Path.Direction.CW);
                p.setStyle(Paint.Style.FILL); canvas.drawPath(info,p);
            }
            case "alt_up", "alt_down", "alt_right", "alt_chevron_left" -> {
                int degrees = switch(name) {
                    case "alt_up" -> 0;
                    case "alt_down" -> 180;
                    case "alt_right" -> 90;
                    default -> -90;
                };
                canvas.rotate(degrees,12,12);
                p.setStyle(Paint.Style.FILL);
                line(canvas,p,4,17,12,6,20,17,4,17);
            }
            case "pencil" -> {
                line(canvas, p, 4, 16, 16, 4, 20, 8, 8, 20, 3.5f, 20.5f, 4, 16);
                line(canvas, p, 13, 7, 17, 11);
            }
            case "play_pause" -> {
                p.setStyle(Paint.Style.FILL);
                line(canvas, p, 3, 5, 13, 12, 3, 19, 3, 5);
                canvas.drawRoundRect(14, 5, 16.7f, 19, 1, 1, p);
                canvas.drawRoundRect(19, 5, 21.7f, 19, 1, 1, p);
            }
            case "forward", "rewind" -> {
                if (name.equals("rewind")) canvas.rotate(180, 12, 12);
                p.setStyle(Paint.Style.FILL);
                for (int a : new int[]{3, 12}) line(canvas, p, a, 5, a+9, 12, a, 19, a, 5);
            }
            case "power" -> {
                canvas.drawArc(4, 4, 20, 20, -58, 296, false, p);
                line(canvas, p, 12, 2.5f, 12, 11);
            }
            case "menu" -> {
                for (int i = 6; i <= 18; i += 6) line(canvas, p, 4, i, 20, i);
            }
            case "input" -> {
                line(canvas, p, 8, 8.5f, 8, 5.5f, 20, 5.5f, 20, 18.5f, 8, 18.5f, 8, 15.5f);
                line(canvas, p, 5, 12, 13.4f, 12);
                line(canvas, p, 10.7f, 9.3f, 13.4f, 12, 10.7f, 14.7f);
            }
            case "mute" -> {
                line(canvas, p, 10.2f, 7.9f, 14.8f, 4.8f, 14.8f, 11.8f);
                line(canvas, p, 6.5f, 9.1f, 4.5f, 9.1f, 4.5f, 14.9f, 8.1f, 14.9f,
                    14.8f, 19.2f, 14.8f, 16.5f);
                line(canvas, p, 4.2f, 4.2f, 19.8f, 19.8f);
            }
            case "back" -> { line(canvas, p, 20, 12, 4, 12); line(canvas, p, 11, 5, 4, 12, 11, 19); }
            case "home" -> {
                p.setStyle(Paint.Style.FILL);
                line(canvas, p, 3, 11, 12, 3, 21, 11, 19, 12, 19, 21, 14, 21,
                    14, 15, 10, 15, 10, 21, 5, 21, 5, 12, 3, 11);
            }
            case "tv" -> {
                canvas.drawRoundRect(3.5f, 8, 20.5f, 20, 2, 2, p);
                line(canvas, p, 7, 3.5f, 12, 8, 17, 3.5f);
            }
            case "123" -> {
                label(canvas, p, "123", 12, 12.5f, 12f, Typeface.DEFAULT_BOLD);
                int[] dots = {RED, GREEN, YELLOW, BLUE};
                for (int i = 0; i < dots.length; i++) {
                    p.setColor(dots[i]);
                    canvas.drawCircle(4.7f + i * 4.9f, 18.6f, 1.5f, p);
                }
            }
            case "up" -> line(canvas, p, 6, 14.5f, 12, 8.5f, 18, 14.5f);
            case "down" -> line(canvas, p, 6, 9.5f, 12, 15.5f, 18, 9.5f);
            case "right" -> line(canvas, p, 9, 6, 15, 12, 9, 18);
            case "chevron_left" -> line(canvas, p, 15, 6, 9, 12, 15, 18);
            case "open" -> {
                canvas.drawRoundRect(4, 3, 20, 21, 3, 3, p);
                line(canvas, p, 9, 15, 15, 9);
                line(canvas, p, 10, 9, 15, 9, 15, 14);
            }
            case "labels" -> {
                line(canvas, p, 4, 7, 4, 5, 20, 5, 20, 7);
                line(canvas, p, 12, 5, 12, 19);
                line(canvas, p, 9, 19, 15, 19);
            }
            case "pulse" -> line(canvas, p, 2, 12, 6, 12, 9, 5, 14, 19, 17, 12, 22, 12);
            case "lock" -> {
                canvas.drawRoundRect(5, 10, 19, 21, 3, 3, p);
                canvas.drawArc(8, 3, 16, 15, 180, 180, false, p);
                line(canvas, p, 12, 14, 12, 17);
            }
            case "bell" -> {
                android.graphics.Path bell = new android.graphics.Path();
                bell.moveTo(4, 17);
                bell.cubicTo(8, 13, 3, 5, 12, 4);
                bell.cubicTo(21, 5, 16, 13, 20, 17);
                bell.close();
                canvas.drawPath(bell, p);
                line(canvas, p, 12, 3, 12, 4);
                line(canvas, p, 11, 20, 13, 20);
            }
            case "vibrate" -> {
                canvas.drawRoundRect(8, 3, 16, 21, 2, 2, p);
                line(canvas,p,5,7,5,17); line(canvas,p,19,7,19,17);
                line(canvas,p,2,10,2,14); line(canvas,p,22,10,22,14);
            }
            case "dpad" -> {
                canvas.drawCircle(12, 12, 9, p);
                canvas.drawCircle(12, 12, 2.8f, p);
                p.setStyle(Paint.Style.FILL);
                canvas.drawCircle(6, 12, .9f, p); canvas.drawCircle(18, 12, .9f, p);
                canvas.drawCircle(12, 6, .9f, p); canvas.drawCircle(12, 18, .9f, p);
            }
            case "gamepad" -> {
                Path shell = new Path();
                shell.moveTo(6, 7); shell.lineTo(18, 7); shell.quadTo(22, 9, 22, 16);
                shell.quadTo(22, 20, 18, 18); shell.lineTo(15, 15); shell.lineTo(9, 15);
                shell.lineTo(6, 18); shell.quadTo(2, 20, 2, 16); shell.quadTo(2, 9, 6, 7);
                canvas.drawPath(shell, p);
                line(canvas,p,5.5f,11.5f,9.5f,11.5f); line(canvas,p,7.5f,9.5f,7.5f,13.5f);
                p.setStyle(Paint.Style.FILL);
                canvas.drawCircle(16, 12, 1, p); canvas.drawCircle(18.5f, 10, 1, p);
            }
            case "disc" -> { canvas.drawCircle(12, 12, 8.5f, p); canvas.drawCircle(12, 12, 2, p); }
            case "borderless" -> {
                line(canvas,p,3,8,3,3,8,3); line(canvas,p,16,3,21,3,21,8);
                line(canvas,p,3,16,3,21,8,21); line(canvas,p,16,21,21,21,21,16);
                canvas.drawCircle(12,12,3,p);
            }
            case "device" -> {
                canvas.drawRoundRect(3, 7, 21, 17, 2, 2, p);
                line(canvas,p,7,12,12,12);
                p.setStyle(Paint.Style.FILL); canvas.drawCircle(17, 12, 1.2f, p);
            }
            case "computer" -> {
                canvas.drawRoundRect(3, 4, 21, 16, 2, 2, p);
                line(canvas,p,12,16,12,20); line(canvas,p,7,20,17,20);
            }
            case "plus" -> { line(canvas, p, 5, 12, 19, 12); line(canvas, p, 12, 5, 12, 19); }
            case "minus" -> line(canvas, p, 5, 12, 19, 12);
            case "info" -> {
                canvas.drawCircle(12, 12, 8.5f, p);
                line(canvas, p, 12, 11, 12, 16);
                p.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12, 8.1f, 1, p);
            }
            case "settings" -> {
                Path gear = new Path();
                float[] radii = {8, 9.7f, 9.7f, 8};
                for (int i = 0; i < 32; i++) {
                    double angle = i * Math.PI / 16 - Math.PI / 2 - Math.PI / 32;
                    float radius = radii[i % 4];
                    float dx = 12 + radius * (float) Math.cos(angle);
                    float dy = 12 + radius * (float) Math.sin(angle);
                    if (i == 0) gear.moveTo(dx, dy); else gear.lineTo(dx, dy);
                }
                gear.close();
                canvas.drawPath(gear, p);
                canvas.drawCircle(12, 12, 3.1f, p);
            }
            case "mic" -> {
                p.setColor(BLUE); p.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(9.2f, 2.3f, 14.8f, 14.3f, 2.8f, 2.8f, p);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(YELLOW); canvas.drawArc(5, 6, 19, 19, 151, 29, false, p);
                p.setColor(RED); canvas.drawArc(5, 6, 19, 19, 0, 151, false, p);
                p.setColor(GREEN); line(canvas, p, 12, 19, 12, 22);
            }
            case "apps" -> {
                for (int i = 0; i < 4; i++) {
                    float a = 4 + (i % 2) * 10, b = 4 + (i / 2) * 10;
                    canvas.drawRoundRect(a, b, a + 6, b + 6, 1.3f, 1.3f, p);
                }
            }
            case "keyboard" -> {
                canvas.drawRoundRect(2.5f, 5, 21.5f, 19, 2, 2, p);
                for (int i = 0; i < 4; i++) line(canvas, p, 6 + i * 3.6f, 9, 7 + i * 3.6f, 9);
                line(canvas, p, 8, 14, 16, 14);
            }
            case "wifi" -> {
                p.setStrokeWidth(2.2f);
                Path waves = new Path();
                waves.moveTo(2.5f, 8.6f); waves.quadTo(12, 1, 21.5f, 8.6f);
                waves.moveTo(5.5f, 12.1f); waves.quadTo(12, 6.9f, 18.5f, 12.1f);
                waves.moveTo(8.5f, 15.5f); waves.quadTo(12, 12.4f, 15.5f, 15.5f);
                canvas.drawPath(waves, p);
                p.setStyle(Paint.Style.FILL); canvas.drawCircle(12, 19.1f, 1.55f, p);
            }
            case "ir" -> {
                canvas.drawArc(5, 3, 23, 21, -53, 106, false, p);
                canvas.drawArc(6, 7, 17.5f, 17, -52, 104, false, p);
                p.setStyle(Paint.Style.FILL); canvas.drawCircle(7, 12, 2.1f, p);
            }
            case "dot" -> { p.setStyle(Paint.Style.FILL); canvas.drawCircle(12, 12, 2.35f, p); }
            case "ok" -> label(canvas, p, "OK", 12, 16, 11.5f, Typeface.DEFAULT_BOLD);
            case "check" -> line(canvas, p, 5, 12, 10, 17, 19, 7);
            case "close" -> { line(canvas,p, 6,6,18,18); line(canvas,p,18,6,6,18); }
            case "stop" -> { p.setStyle(Paint.Style.FILL); canvas.drawRoundRect(6,6,18,18,2,2,p); }
            case "netflix" -> {
                p.setStyle(Paint.Style.FILL);
                p.setAlpha(166);
                canvas.drawRect(6, 2.5f, 9.7f, 21.7f, p);
                canvas.drawRect(14.3f, 2.5f, 18, 21.7f, p);
                p.setAlpha(255);
                line(canvas,p,6,2.5f,9.7f,2.5f,18,21.7f,14.3f,21.7f,6,2.5f);
            }
            case "youtube" -> {
                p.setStyle(Paint.Style.FILL);
                Path play = new Path();
                play.setFillType(Path.FillType.EVEN_ODD);
                play.addRoundRect(1, 4.5f, 23, 19.5f, 4.5f, 4.5f, Path.Direction.CW);
                play.moveTo(10, 8.2f); play.lineTo(16, 12); play.lineTo(10, 15.8f); play.close();
                canvas.drawPath(play, p);
            }
            case "tcl" -> {
                label(canvas, p, "TCL", 12, 12.8f, 11f, Typeface.DEFAULT_BOLD);
                label(canvas, p, "CHANNEL", 12, 18.5f, 4.6f, Typeface.DEFAULT_BOLD);
            }
            case "google" -> {
                canvas.drawRoundRect(3, 4, 21, 16, 3, 3, p);
                label(canvas, p, "TV", 12, 13, 7.7f, Typeface.DEFAULT_BOLD);
                label(canvas, p, "Google", 12, 22, 5.9f, Typeface.DEFAULT);
            }
        }
        canvas.restore();
    }

    private static void label(Canvas c, Paint p, String text, float x, float baseline, float size, Typeface face) {
        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(face); p.setTextSize(size); c.drawText(text, x, baseline, p);
    }

    private static void line(Canvas c, Paint p, float... points) {
        Path path = new Path();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i+1]);
        c.drawPath(path, p);
    }

    private Marks() {}
}
