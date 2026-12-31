package io.github.voidpassenger.controllerc6k;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public final class TranslationsTest {
    private static final Pattern ARG = Pattern.compile("%[0-9]+\\$[sd]");

    public static void main(String[] args) throws Exception {
        Path res = Path.of(args[0]);
        checkIcons(res);
        Map<String, List<String>> reference = strings(res.resolve("values/strings.xml"));
        NodeList locales = elements(res.resolve("xml/locales_config.xml"), "locale");
        Set<String> configured = new HashSet<>();
        for (int i = 0; i < locales.getLength(); i++) {
            String tag = ((Element) locales.item(i)).getAttribute("android:name");
            if (!configured.add(tag)) throw new AssertionError("Duplicate locale: " + tag);
            if (tag.equals("en")) continue;
            String language = Locale.forLanguageTag(tag).getLanguage();
            Path file = res.resolve("values-" + language + "/strings.xml");
            Map<String, List<String>> current = strings(file);
            if (!reference.equals(current)) {
                Set<String> mismatches = new HashSet<>(reference.keySet());
                mismatches.addAll(current.keySet());
                mismatches.removeIf(key -> java.util.Objects.equals(reference.get(key), current.get(key)));
                throw new AssertionError(file + " missing or incompatible keys: " + mismatches);
            }
        }
        Set<String> picker = new HashSet<>(List.of(Languages.TAGS));
        picker.remove("");
        if (!configured.equals(picker)) throw new AssertionError("Language picker and locale config differ");
        System.out.println("OK: " + reference.size() + " strings, " + configured.size() + " languages");
    }

    private static NodeList elements(Path file, String tag) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().parse(file.toFile()).getElementsByTagName(tag);
    }

    private static void checkIcons(Path res) throws Exception {
        NodeList aliases = elements(res.resolveSibling("AndroidManifest.xml"), "activity-alias");
        Map<String, String> variants = new HashMap<>();
        int enabled = 0;
        for (int i = 0; i < aliases.getLength(); i++) {
            Element entry = (Element) aliases.item(i);
            if (!entry.getAttribute("android:targetActivity").equals(".LauncherActivity")) continue;
            String name = entry.getAttribute("android:name");
            if (!"false".equals(entry.getAttribute("android:enabled"))) {
                if (!name.equals(".DarkIcon")) throw new AssertionError(name + " enabled by default");
                enabled++;
            }
            if (variants.put(name, entry.getAttribute("android:icon")) != null)
                throw new AssertionError("Duplicate icon " + name);
        }
        if (enabled != 1) throw new AssertionError("Expected only the original default icon");
        if (!"@drawable/launcher_screen_dark".equals(variants.remove(".DarkIcon")))
            throw new AssertionError("Missing primary remote");
        for (String mode : List.of("Dark", "Light", "Amoled", "Purple")) {
            String file = "launcher_screen_" + mode.toLowerCase(Locale.ROOT);
            String alias = ".Screen" + mode + "Icon";
            if (!("@drawable/" + file).equals(variants.remove(alias))) throw new AssertionError(alias);
            Path remote = res.resolve("drawable/screen_" + mode.toLowerCase(Locale.ROOT) + ".xml");
            Element shell = (Element) elements(remote, "gradient").item(0);
            NodeList paths = elements(remote, "path");
            Element center = (Element) paths.item(paths.getLength() - 2);
            if (Double.parseDouble(shell.getAttribute("android:startY")) < 45
                    || !shell.getAttribute("android:startColor").equals(center.getAttribute("android:fillColor")))
                throw new AssertionError("OK and upper case colors must match in " + mode);
            if (elements(res.resolve("drawable/" + file + ".xml"), "adaptive-icon").getLength() != 1)
                throw new AssertionError(file);
        }
        for (Palette.Accent accent : Palette.Accent.values()) {
            String suffix = accent == Palette.Accent.RED ? "" : "_" + accent.name();
            for (String prefix : List.of("", "Orbit", "Screen")) for (boolean light : List.of(false, true)) {
                String alias = "." + prefix + (light ? "LightIcon" : "DarkIcon") + suffix;
                if (prefix.equals("Screen")) {
                    if (!suffix.isEmpty() && !("@drawable/launcher_screen_" + (light ? "light" : "dark")).equals(variants.remove(alias)))
                        throw new AssertionError("Missing legacy component " + alias);
                    continue;
                }
                if (alias.equals(".DarkIcon")) alias = ".OriginalDarkIcon";
                String path = variants.remove(alias);
                if (path == null || !path.startsWith("@drawable/")) throw new AssertionError(alias);
                Path file = res.resolve(path.substring(1) + ".xml");
                Element foreground = (Element) elements(file, "foreground").item(0);
                String art = foreground.getAttribute("android:drawable");
                if (!art.isEmpty()) file = res.resolve(art.substring(1) + ".xml");
                String ink = String.format(Locale.ROOT, "#%06X", (light ? accent.onLight : accent.onDark) & 0xFFFFFF);
                if (!java.nio.file.Files.readString(file).contains(ink))
                    throw new AssertionError("Missing " + ink + " in " + alias);
            }
        }
        if (!variants.isEmpty()) throw new AssertionError("Unexpected launcher aliases " + variants);
        System.out.println("OK: launcher colors, component names and default icon");
    }

    private static Map<String, List<String>> strings(Path file) throws Exception {
        Map<String, List<String>> formats = new HashMap<>();
        NodeList entries = elements(file, "string");
        for (int i = 0; i < entries.getLength(); i++) {
            Element element = (Element) entries.item(i);
            if ("false".equals(element.getAttribute("translatable"))) continue;
            String key = element.getAttribute("name");
            String value = element.getTextContent();
            if (value.isBlank() || formats.containsKey(key)) throw new AssertionError(file + " invalid " + key);
            List<String> args = ARG.matcher(value).results().map(MatchResult::group).sorted().toList();
            if (!args.isEmpty()) {
                Object[] sample = new Object[args.size()];
                for (String arg : args) {
                    int index = Integer.parseInt(arg.substring(1, arg.length() - 2));
                    sample[index - 1] = arg.endsWith("d") ? 100 : "TCL C6K";
                }
                String.format(Locale.ROOT, value, sample);
            }
            formats.put(key, args);
        }
        return formats;
    }
}
