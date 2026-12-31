"""Native 108 dp Android vectors inspired by the supplied diagonal controller.
All faces share one orthogonal grid, rotated once as a group. No accent inputs.
"""
from math import cos, sin, pi

# Surround, case top / bottom, edge, key top / bottom, ink, depth, D-pad wheel and center outline.
THEMES = {
    "dark": ("101012","F6F7FB","D5D6DE","FFFFFF","FFFFFF","E2E3EB","31313B","5B5B67","C4C5CF","A0A1AD"),
    "light": ("F6F7FB","292B34","111217","494C58","484B56","252731","FCFCFF","000000","363843","646775"),
    "amoled": ("000000","E3E3E3","BBBBBB","FFFFFF","FFFFFF","CDCDCD","000000","393939","ADADAD","888888"),
    "purple": ("180C24","633592","321150","8757B2","8651B6","5F2D8B","FDF8FF","210D36","502375","9A6EC1"),
}


def face(colors):
    bg, top, bottom, edge, key_top, key_bottom, ink, shade, wheel, ring = colors
    paths = []

    def num(x):
        return str(round(x, 3))

    def circle(x, y, r):
        return f"M{x},{num(y-r)}a{r},{r} 0,1 1,0 {num(2*r)}a{r},{r} 0,1 1,0 -{num(2*r)}Z"

    def fill(data, color, alpha=1):
        paths.append(f'<path android:fillColor="#{color}" android:fillAlpha="{alpha}" android:pathData="{data}"/>')

    def stroke(data, color, width):
        paths.append(f'<path android:strokeColor="#{color}" android:strokeWidth="{width}" '
                     f'android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{data}"/>')

    def surface(data, start, end, y1, y2):
        paths.append(f'''<path android:pathData="{data}">
            <aapt:attr name="android:fillColor">
                <gradient android:startX="54" android:endX="54" android:startY="{y1}" android:endY="{y2}"
                    android:startColor="#{start}" android:endColor="#{end}"/>
            </aapt:attr>
        </path>''')

    # A straight-sided face, centered in the adaptive mask with room for the top edge.
    outline = "M25,116V38A11,11 0,0 1,36 27H72A11,11 0,0 1,83 38V116Z"
    # Keep the area behind Power and Mute flat. The OK face uses this exact swatch.
    surface(outline, top, bottom, 46, 91)
    stroke(outline, edge, .84)
    for x, y in [(38,39),(70,39),(38,54.5),(54,54.5),(70,54.5)]:
        fill(circle(x, y+1.05, 6.35), shade, .34)
        fill(circle(x, y+.37, 6.23), shade, .75)
        surface(circle(x, y, 5.94), key_top, key_bottom, y-5.94, y+5.94)

    fill("M34.3,38H35.7L38.1,36V42L35.7,40H34.3Z", ink)
    stroke("M39.5,37.85L41.8,40.15M41.8,37.85L39.5,40.15", ink, 1.1)
    stroke("M68.25,36.82A2.95,2.95 0,1 0,71.75 36.82M70,35.7V38.7", "EF4256", 1.18)
    fill("M35.9,51.3H40.1V57.9L38,56.1L35.9,57.9Z", ink)
    stroke(circle(53.4,53.95,2.16)+" M55,55.55L57.15,57.7", ink, 1.28)
    gear = []
    for i in range(8):
        for delta, r in [(-.5,2.72),(-.22,2.72),(-.19,3.64),(.19,3.64),(.22,2.72)]:
            a = (i+delta)*pi/4
            gear.append(num(70+r*cos(a))+","+num(54.5+r*sin(a)))
    paths.append(f'<path android:fillColor="#{ink}" android:fillType="evenOdd" android:pathData="M{"L".join(gear)}Z {circle(70,54.5,1.27)}"/>')
    # The center matches the case at the top row of keys, including in the adaptive crop.
    surface(circle(54,89,24), wheel, bottom, 65, 100)
    fill(circle(54,70.8,1.15), ink)
    center = circle(54,88,13.4)
    fill(center, top)
    stroke(center, ring, .88)
    artwork = ("\n        ").join(paths)
    return f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <group android:pivotX="54" android:pivotY="54" android:rotation="-23">
        {artwork}
    </group>
</vector>
'''


def generate(drawables):
    (drawables.parent / "values/remote_icon.xml").write_text("<resources>\n" +
        "".join(f'    <color name="remote_{mode}">#{c[0]}</color>\n' for mode, c in THEMES.items())
        + "</resources>\n", encoding="utf-8")
    for mode, colors in THEMES.items():
        (drawables / f"screen_{mode}.xml").write_text(face(colors), encoding="utf-8")
        icon = f'''<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/remote_{mode}"/>
    <foreground android:drawable="@drawable/screen_{mode}"/>
</adaptive-icon>
'''
        (drawables / f"launcher_screen_{mode}.xml").write_text(icon, encoding="utf-8")
