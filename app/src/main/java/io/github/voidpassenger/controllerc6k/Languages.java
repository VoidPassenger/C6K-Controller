package io.github.voidpassenger.controllerc6k;

import android.app.Activity;
import android.app.LocaleManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;

import java.util.Locale;

final class Languages {
    static final String[] TAGS = {"", "en", "pt-BR", "es", "fr", "it"};
    private static final String LEGACY = "language_tag";
    private static final String OLD_DEFAULT = "language_initialized";

    private Languages() {}

    static String selectedTag(Context context) {
        if (Build.VERSION.SDK_INT < 33) return Remote.prefs(context).getString(LEGACY, "");
        LocaleList list = context.getSystemService(LocaleManager.class).getApplicationLocales();
        if (list.isEmpty()) return "";
        for (String tag : TAGS) {
            if (Locale.forLanguageTag(tag).getLanguage().equals(list.get(0).getLanguage())) return tag;
        }
        return "";
    }

    // Version 2.4.0 wrote "en" on first launch. Consume its marker once so later
    // user choices (including English) stay under Android's control.
    static void initialize(Context base) {
        if (Build.VERSION.SDK_INT < 33) return;
        var prefs = Remote.prefs(base);
        boolean oldDefault = prefs.getBoolean(OLD_DEFAULT, false);
        if (!oldDefault && !prefs.contains(LEGACY)) return;
        LocaleManager manager = base.getSystemService(LocaleManager.class);
        LocaleList current = manager.getApplicationLocales();
        String legacy = prefs.getString(LEGACY, "");
        if (oldDefault && current.toLanguageTags().equals("en") && legacy.isEmpty()) {
            manager.setApplicationLocales(LocaleList.getEmptyLocaleList());
        } else if (!oldDefault && current.isEmpty() && !legacy.isEmpty()) {
            manager.setApplicationLocales(LocaleList.forLanguageTags(legacy));
        }
        prefs.edit().remove(OLD_DEFAULT).remove(LEGACY).apply();
    }

    static Context context(Context base) {
        if (Build.VERSION.SDK_INT >= 33) return base;
        String tag = selectedTag(base);
        if (tag.isEmpty()) return base;
        Locale locale = Locale.forLanguageTag(tag);
        if (locale.equals(base.getResources().getConfiguration().getLocales().get(0))) return base;
        Configuration override = new Configuration();
        override.setLocale(locale);
        return base.createConfigurationContext(override);
    }

    static String name(Context context, String tag) {
        if (tag.isEmpty()) return context.getString(R.string.system_language);
        Locale locale = Locale.forLanguageTag(tag);
        String name = locale.getDisplayName(locale);
        return name.substring(0, 1).toUpperCase(locale) + name.substring(1);
    }

    static String selection(Context context) {
        return name(context, selectedTag(context));
    }

    static void select(Activity activity, String tag) {
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager.class).setApplicationLocales(LocaleList.forLanguageTags(tag));
        } else {
            Remote.prefs(activity).edit().putString(LEGACY, tag).apply();
            activity.recreate();
        }
    }
}
