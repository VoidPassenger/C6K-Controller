"""Regenerate the checked-in Android launcher assets when the palette or artwork changes.
Run with Python 3 from any directory. Normal APK builds need only the JDK and Android SDK.
"""
from pathlib import Path
from textwrap import indent
import re
from remote_icon import generate

main = Path(__file__).resolve().parents[1] / "app/src/main"
drawables = main / "res/drawable"
palette = (main / "java/io/github/voidpassenger/controllerc6k/Palette.java").read_text(encoding="utf-8")
accents = re.findall(r'(\w+)\(R.string.tint_\w+, 0xff(\w{6}), 0xff(\w{6}),', palette)
assert accents and accents[0][0] == "RED"
manifest = main / "AndroidManifest.xml"
xml = manifest.read_text(encoding="utf-8")
# The original six component names must survive upgrades, even if the user disabled DarkIcon.
start = xml.index('        <activity-alias android:name=".DarkIcon"')
end = xml.index('        <activity-alias android:name=".WidgetShortcut"')
generate(drawables)
aliases = {"DarkIcon": "launcher_screen_dark", "ScreenAmoledIcon": "launcher_screen_amoled",
           "ScreenPurpleIcon": "launcher_screen_purple", "OriginalDarkIcon": "launcher_dark"}

for name, dark, light in accents:
    for prefix, art in [("", "dpad"), ("Orbit", "orbit"), ("Screen", "screen")]:
        for mode, color, bg, red in [("dark", dark, "black", accents[0][1]), ("light", light, "white", accents[0][2])]:
            suffix = "" if name == "RED" else "_" + name.lower()
            alias = prefix + mode.title() + "Icon" + ("" if not suffix else "_" + name)
            file = "launcher_" + (prefix.lower() + "_" if prefix else "") + mode + suffix
            # Keep legacy component names alive for 2.6.1 upgrades until the first launch.
            if prefix == "Screen":
                aliases[alias] = "launcher_screen_" + mode
                continue
            if alias == "DarkIcon":
                continue
            if suffix:
                source = (drawables / f"{art}_{mode}.xml").read_text(encoding="utf-8")
                assert "#" + red.upper() in source
                vector = source.replace("#" + red.upper(), "#" + color.upper()).strip()
                variant = f'''<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt">
    <background android:drawable="@android:color/{bg}"/>
    <foreground>
        <aapt:attr name="android:drawable">
{indent(vector, "            ")}
        </aapt:attr>
    </foreground>
</adaptive-icon>
'''
                (drawables / (file + ".xml")).write_text(variant, encoding="utf-8")
            aliases[alias] = file

variants = []
for alias, file in aliases.items():
    enabled = '' if alias == "DarkIcon" else 'android:enabled="false" '
    variants.append(f'''        <activity-alias android:name=".{alias}" android:targetActivity=".LauncherActivity"
            {enabled}android:exported="true" android:icon="@drawable/{file}">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity-alias>
''')

manifest.write_text(xml[:start] + "".join(variants) + xml[end:], encoding="utf-8")
print(f"{len(variants)} launcher aliases")
