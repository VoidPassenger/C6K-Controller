package io.github.voidpassenger.controllerc6k;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import java.util.ArrayList;

enum LauncherIcon {
    SCREEN(R.string.icon_screen, "Screen"),
    ORBIT(R.string.icon_orbit, "Orbit"),
    ORIGINAL(R.string.icon_original, "");

    final int label;
    private final String prefix;

    LauncherIcon(int label, String prefix) {
        this.label = label;
        this.prefix = prefix;
    }

    static LauncherIcon selected(SharedPreferences prefs) {
        try { return valueOf(prefs.getString("launcher_icon", SCREEN.name())); }
        catch (IllegalArgumentException invalid) { return SCREEN; }
    }

    // Use the actual launcher resource for every preview, including disabled variants.
    int image(Context context, Palette palette) {
        return image(context, palette.selection());
    }

    int image(Context context, Palette.Accent accent) {
        int theme = Remote.prefs(context).getInt("theme", 0);
        try {
            return context.getPackageManager().getActivityInfo(component(context, theme, accent),
                PackageManager.MATCH_DISABLED_COMPONENTS).getIconResource();
        } catch (PackageManager.NameNotFoundException missing) {
            return R.drawable.launcher_screen_dark;
        }
    }

    private ComponentName component(Context context, int theme, Palette.Accent accent) {
        String id;
        if (this == SCREEN) {
            id = switch (theme) {
                case 1 -> "ScreenLightIcon";
                case 2 -> "ScreenAmoledIcon";
                case Palette.PURPLE -> "ScreenPurpleIcon";
                default -> "DarkIcon";
            };
        } else if (this == ORIGINAL && theme != 1 && accent == Palette.Accent.RED) {
            id = "OriginalDarkIcon";
        } else {
            String suffix = accent == Palette.Accent.RED ? "" : "_" + accent.name();
            id = prefix + (theme == 1 ? "LightIcon" : "DarkIcon") + suffix;
        }
        return new ComponentName(context, context.getPackageName() + "." + id);
    }

    void apply(Context context, int theme, Palette.Accent accent) {
        PackageManager pm = context.getPackageManager();
        ComponentName next = component(context, theme, accent);
        ArrayList<ComponentName> disable = new ArrayList<>();
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setPackage(context.getPackageName());
        boolean enable = true;
        for (ResolveInfo entry : pm.queryIntentActivities(intent, 0)) {
            ComponentName current = new ComponentName(entry.activityInfo.packageName, entry.activityInfo.name);
            if (current.equals(next)) enable = false;
            else if (LauncherActivity.class.getName().equals(entry.activityInfo.targetActivity)) disable.add(current);
        }
        if (!enable && disable.isEmpty()) return;
        if (Build.VERSION.SDK_INT >= 33) {
            ArrayList<PackageManager.ComponentEnabledSetting> changes = new ArrayList<>();
            if (enable) changes.add(new PackageManager.ComponentEnabledSetting(next,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP));
            for (ComponentName old : disable) changes.add(new PackageManager.ComponentEnabledSetting(old,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP));
            pm.setComponentEnabledSettings(changes);
        } else {
            // Enable first so older launchers always have a working entry.
            if (enable) pm.setComponentEnabledSetting(next,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
            for (ComponentName old : disable) pm.setComponentEnabledSetting(old,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        }
    }
}
