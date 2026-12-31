package io.github.voidpassenger.controllerc6k;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;

final class AppLibrary {
    private static final String CARDS = "app_cards_v1";
    private static final String CATALOG = "tv_apps_v1";

    static boolean valid(String id) {
        return id.length() <= 200 && id.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+");
    }

    static Remote.App identify(String id, String name, String url) {
        for (Remote.App known : Remote.APPS) {
            if (known.id().equals(id) || known.key() == Remote.Key.TCL &&
                (id.equals("com.tcl.tv.plus") || id.equals("com.tcl.tv.tclchannel") || id.equals("com.tcl.tvplus")))
                return new Remote.App(id, name, known.logo(), known.key(), url);
        }
        return new Remote.App(id, name, "pkg-" + id, null, url);
    }

    // Only the TV's own catalog may supply alternate package names for a physical key.
    static Remote.App fromTv(String id, String name, String url) {
        Remote.App app = identify(id, name, url);
        if (app.key() != null) return app;
        String normalized = brandName(name);
        for (Remote.App known : Remote.APPS) {
            if (brandName(known.name()).equals(normalized))
                return new Remote.App(id, name, known.logo(), known.key(), url);
        }
        return app;
    }

    private static String brandName(String name) {
        return name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "")
            .replace("disneyplus","disney").replace("tclchannelplus","tclchannel");
    }

    static List<Remote.App> cards(SharedPreferences prefs) {
        List<Remote.App> saved = read(prefs.getString(CARDS, null), false);
        return saved.isEmpty() ? new ArrayList<>(Arrays.asList(Remote.APPS)) : saved;
    }

    static void save(SharedPreferences prefs, List<Remote.App> apps) {
        prefs.edit().putString(CARDS, encode(apps)).apply();
    }

    static List<Remote.App> catalog(SharedPreferences prefs) {
        if (!prefs.getString("tv_ip", "").equals(prefs.getString("catalog_ip", ""))) return new ArrayList<>();
        return read(prefs.getString(CATALOG, null), true);
    }

    static void cache(SharedPreferences prefs, List<Remote.App> apps, String ip) {
        prefs.edit().putString(CATALOG, encode(apps)).putString("catalog_ip", ip).apply();
    }

    static Remote.App resolve(Remote.App card, List<Remote.App> catalog) {
        for (Remote.App installed : catalog) {
            if (installed.id().equals(card.id()))
                return new Remote.App(installed.id(), card.name(), installed.logo(), installed.key(), installed.artwork());
        }
        for (Remote.App installed : catalog) {
            if (card.key() != null && card.key() == installed.key())
                return new Remote.App(installed.id(), card.name(), installed.logo(), installed.key(), installed.artwork());
        }
        return card;
    }

    static boolean same(Remote.App first, Remote.App second) {
        return first.id().equals(second.id()) || first.key() != null && first.key() == second.key();
    }

    private static String encode(List<Remote.App> apps) {
        JSONArray array = new JSONArray();
        for (Remote.App app : apps) array.put(new JSONArray().put(app.id()).put(app.name()).put(app.artwork()));
        return array.toString();
    }

    private static List<Remote.App> read(String raw, boolean tv) {
        List<Remote.App> list = new ArrayList<>();
        if (raw == null) return list;
        try {
            JSONArray array = new JSONArray(raw);
            for (int i=0; i<array.length(); i++) {
                JSONArray entry = array.getJSONArray(i);
                String id = entry.getString(0);
                if (valid(id)) list.add(tv ? fromTv(id, entry.getString(1), entry.optString(2))
                    : identify(id, entry.getString(1), entry.optString(2)));
            }
        } catch (JSONException ignored) { list.clear(); }
        return list;
    }

    private AppLibrary() {}
}
