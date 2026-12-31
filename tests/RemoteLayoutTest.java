package io.github.voidpassenger.controllerc6k;

import static io.github.voidpassenger.controllerc6k.ShortcutLayout.*;

public final class RemoteLayoutTest {
    public static void main(String[] args) {
        check(ReleaseInfo.newer("3.0.0", "2.7.3"), "3.0.0 update path");
        check(!ReleaseInfo.newer("3.0.0", "3.0.0"), "3.0.0 already installed");
        check(ReleaseInfo.newer("2.7.3", "2.7.2"), "2.7.2 update path");
        long now = 10000000L;
        check(UpdateSchedule.untilCheck(now, 0, true) == 0, "first opening");
        check(UpdateSchedule.untilCheck(now, now + 1, false) == 0, "clock moved backwards");
        check(UpdateSchedule.untilCheck(now, now - 119999, true) > 0, "rapid reopening");
        check(UpdateSchedule.untilCheck(now, now - 120000, true) == 0, "foreground return");
        check(UpdateSchedule.untilCheck(now, now - 120000, false) == 480000, "active timer");
        check(UpdateSchedule.untilCheck(now, now - 600000, false) == 0, "active check");
        check(UpdateSchedule.failureDelay(1) == 60000 && UpdateSchedule.failureDelay(20) == 600000, "retry delay");
        check(!UpdateSchedule.show("2.8.0", "2.8.0", now - 3000, now), "recent reminder");
        check(UpdateSchedule.show("2.8.1", "2.8.0", now - 3000, now), "new releases bypass reminders");
        check(UpdateSchedule.show("2.8.0", "2.8.0", now - 1800000, now), "return after snooze");
        check(UpdateSchedule.show("2.8.0", "2.8.0", now + 1, now), "clock moved backwards");
        System.out.println("OK: update checks, network retries and per-version reminders");
        check(ReleaseInfo.newer("2.7.1", "2.7.0"), "2.7.0 update path");
        check(ReleaseInfo.newer("2.7.0", "2.6.2"), "2.6.2 update path");
        check(ReleaseInfo.newer("2.6.2", "2.6.1"), "2.6.1 update path");
        check(ReleaseInfo.newer("2.6.1", "2.6.0"), "2.6.0 update path");
        check(Palette.at(3).selection() == Palette.Accent.VIOLET, "Purple accent default");
        check(Palette.darkHeader(3) && contrast(0xffffffff, Palette.header(3)) >= 7, "Purple header contrast");
        check(!Palette.darkHeader(0) && Palette.darkHeader(1) && !Palette.darkHeader(2), "Header polarity");
        check(ReleaseInfo.newer("2.6.0", "2.5.1"), "2.5.1 update path");
        for (int theme = 0; theme < 4; theme++) {
            Palette baseline = Palette.at(theme);
            for (Palette.Accent accent : Palette.Accent.values()) {
                Palette p = Palette.at(theme, accent);
                check(p.power() == baseline.power() && p.powerBackground() == baseline.powerBackground(),
                    "Changing accents must not recolor the power key");
                check(contrast(p.highlight(), p.panel()) >= 4.5 && contrast(p.highlight(), p.background()) >= 4.5
                    && contrast(p.highlight(), p.highlightSurface()) >= 4.5, "Label contrast " + theme + " " + accent);
                check(contrast(0xffffffff, p.action()) >= 4.5, "Action contrast " + accent);
            }
        }
        check(Palette.at(3).background() != Palette.at(0).background(), "Purple theme");
        System.out.println("OK: theme contrast and fixed power color");
        check(ReleaseInfo.newer("2.5.1", "2.5.0"), "2.5.0 update path");
        check(AppArtwork.wide(320, 180) && !AppArtwork.wide(512, 512), "TV banners and square icons");
        check(!AppArtwork.wide(0, 0) && !AppArtwork.wide(80, 160), "Invalid and portrait artwork");
        ReleaseInfo release = new ReleaseInfo("2.5.1", "00".repeat(32));
        check(release.matches(new byte[32]) && !release.matches(new byte[31]), "Downloaded APK digest");
        check(ReleaseInfo.newer("2.5.0", "2.4.0"), "2.4.0 update path");
        check(widgetPadSize(250, 150) == 132, "Full-size D-pad");
        check(widgetPadSize(210, 140) == 105, "Narrow widget");
        check(widgetPadSize(300, 100) == 0, "Compact fallback");
        for (int w = 180; w <= 420; w++) {
            for (int h = 52; h <= 260; h++) {
                int side = widgetPadSize(w, h);
                if (side == 0) continue;
                check(side % 3 == 0 && side >= 90 && side <= 132, "D-pad grid");
                check(side + 104 <= w && side + 16 <= h, "Widget margins");
            }
        }
        check(!ReleaseInfo.newer("2.50", "2.4.0"), "Release tags must contain three numbers");
        check(ReleaseInfo.newer("2.10.0", "2.9.9"), "Numeric version order");
        check(ReleaseInfo.newer("3.0.0", "2.99.99"), "Major upgrade");
        for (String version : new String[]{"2.4.0", "2.3.9", "2.4.1-beta", "3.0.0/other", "3.1", "3.01.0"})
            check(!ReleaseInfo.newer(version, "2.4.0"), "Ignore unsupported version " + version);
        check(ReleaseInfo.allowed("release-assets.githubusercontent.com"), "GitHub CDN");
        check(!ReleaseInfo.allowed("github.com.example.net"), "Untrusted host");
        String sha = "ab".repeat(32);
        check(sha.equals(ReleaseInfo.checksum(sha + "  C6K-Controller-2.5.0.apk\n", "2.5.0")), "APK hash");
        try {
            ReleaseInfo.checksum(sha + "  wrong.apk", "2.5.0");
            throw new AssertionError("Unexpected asset");
        } catch (IllegalArgumentException expected) {}
        System.out.println("OK: release versions, hosts and checksums");
        for (Remote.Mode mode : Remote.Mode.values()) {
            check(!Remote.usesIr(mode, Remote.Key.ASSISTANT), "Google TV in either mode");
        }
        check(Remote.usesIr(Remote.Mode.IR, Remote.Key.POWER), "Energia via IR");
        check(!Remote.usesIr(Remote.Mode.WIFI, Remote.Key.POWER), "Energia via Wi-Fi");
        check("149>>20".equals(Remote.wifiCommand(Remote.Key.POWER)), "Comando de energia");
        check(Remote.Key.ASSISTANT.ir == -1, "Código do Assistente");
        check(!Remote.Key.ASSISTANT.repeats(), "Assistant never auto-repeats");
        check(Remote.wifiCommand(Remote.Key.ASSISTANT) == null, "No MagiConnect assistant fallback");
        try {
            Remote.signal(Remote.Key.ASSISTANT);
            throw new AssertionError("Assistant attempted IR");
        } catch (IllegalArgumentException expected) {}
        check(preset(Style.TV).get(4).action == Action.CHANNEL && preset(Style.TV).get(5).action == Action.VOLUME
            && preset(Style.TV).get(4).x < preset(Style.TV).get(5).x, "TV channel left, volume right");
        check(decoded(Remote.signal(Remote.Key.POWER),0)==0xf2a0d5,"Quadro TCL de energia");
        check(decoded(Remote.signal(Remote.Key.VOL_UP),0)==0xf2f0d0,"Quadro TCL de volume");
        for (Remote.Key key : Remote.Key.values()) {
            if (key == Remote.Key.ASSISTANT) continue;
            check(Remote.signal(key).length == 52 && Remote.signal(key)[51] == 8000,
                    "Assistant mode does not affect " + key);
            int bits = decoded(Remote.signal(key),0);
            check(((bits >> 12) ^ (bits & 0xfff)) == 0xfff, "Complemento RCA");
            check(((bits >> 20) << 8 | bits & 0xff) == key.ir, "Scan do controle");
        }
        for (Remote.App app : Remote.APPS) {
            check(AppLibrary.valid(app.id()), "Pacote dos atalhos");
            check(AppLibrary.identify(app.id(), "Renomeado", "").key() == app.key(), "Tecla após renomear");
            check(("223>>OPEN>>"+app.id()).equals(Remote.wifiCommand(app.key())), "Pacote por Wi-Fi");
        }
        check(AppLibrary.identify("com.example.video","Netflix","").key()==null, "Nome não atribui código IR");
        check(!AppLibrary.valid("com.example>>OPEN>>bad") && !AppLibrary.valid("invalid"), "Pacote manual");
        check(AppLibrary.resolve(Remote.APPS[5], java.util.List.of(
            AppLibrary.identify("com.tcl.tv.plus","TCLtv+",""))).id().equals("com.tcl.tv.plus"), "Pacote da TV");
        for (Style style : new Style[]{Style.TV,Style.MEDIA}) {
            for (Control c : preset(style)) {
                check(c.action.paired() || c.action == Action.OPEN || c.action.key != null, "Atalho com ação");
            }
        }
        for (Action action : new Action[] {Action.CHANNEL, Action.VOLUME}) {
            Action increase = action == Action.CHANNEL ? Action.CH_UP : Action.VOL_UP;
            Action decrease = action == Action.CHANNEL ? Action.CH_DOWN : Action.VOL_DOWN;
            for (boolean vertical : new boolean[]{true, false}) {
                for (int angle = -180; angle <= 180; angle++) {
                    for (int size : new int[]{MIN, 32, MAX}) {
                        Control c = new Control(action, -100, HEIGHT+100, size, angle, vertical);
                        check(c.end(vertical) == increase && c.end(!vertical) == decrease, "Sentido da barra");
                        check(Math.abs(Math.hypot(c.dx(), c.dy()) - size*.63) < .001, "Separação dos botões");
                        float rx = size/2f + Math.abs(c.dx()), ry = size/2f + Math.abs(c.dy());
                        check(c.x >= rx && c.x+rx <= WIDTH && c.y >= ry && c.y+ry <= HEIGHT, "Limites da barra");
                    }
                }
            }
        }
        System.out.println("OK: IR, Wi-Fi, volume e canais em 361 ângulos");
    }

    private static double contrast(int a, int b) {
        double first = luminance(a) + .05, second = luminance(b) + .05;
        return Math.max(first, second) / Math.min(first, second);
    }

    private static double luminance(int rgb) {
        return .2126 * linear(rgb >> 16) + .7152 * linear(rgb >> 8) + .0722 * linear(rgb);
    }

    private static double linear(int value) {
        double v = (value & 255) / 255.0;
        return v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4);
    }

    private static int decoded(int[] frame, int offset) {
        int bits = 0;
        for (int bit=0; bit<24; bit++) bits = (bits << 1) | (frame[offset+3+bit*2] == 2000 ? 1 : 0);
        return bits;
    }

    private static void check(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
}
