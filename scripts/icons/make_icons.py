#!/usr/bin/env python3
"""Writes every file of the launcher icons, so that 2 drawings x 2 app designs x 8 colours stay in step.

Run from the root of the repository after a change here:  python3 scripts/icons/make_icons.py
It needs shapely (pip install shapely). The build does not need it, because what it writes is committed.
"""
import colorsys
import re
from pathlib import Path

from shapely import affinity
from shapely.geometry import Polygon, box
from shapely.ops import unary_union

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
ART = ROOT / "app/src/main/kotlin/com/splitandmerge/mkvslice/platform/icon/IconArt.kt"
MADE = "Written by scripts/icons/make_icons.py. Change that file, not this one."

# The names match IconDesign, AppLook and AppColor in the app
DESIGNS = ("film", "cards")
LOOKS = ("classic", "blocks")
COLOURS = {
    "blue": "#1A5FD0", "teal": "#006B5F", "green": "#2E7D32", "amber": "#9A7000",
    "orange": "#B3520A", "pink": "#B8338F", "purple": "#6B4FC8", "grey": "#5F6368",
}
DEFAULT = ("film", "classic", "teal")
DARK = "#141518"
# Corner rounding: full for Classic, small for the squarer Blocks
ROUNDING = {"classic": 1.0, "blocks": 0.2}


def shapes(design, k):
    """The drawing as (shape, tone) pairs on the 108 x 108 canvas of an adaptive icon."""
    def s(g, r):
        r = r * k
        return g.buffer(-r, join_style=1).buffer(r, join_style=1, quad_segs=12) if r > 0.05 else g

    if design == "film":  # a strip of film cut in two
        def strip(y0, y1, hy, x0, x1):
            holes = unary_union([s(box(x0 + 5 + i * 10.4, hy, x0 + 10.4 + i * 10.4, hy + 5.4), 1.2) for i in range(4)])
            return affinity.scale(s(box(x0, y0, x1, y1), 5).difference(holes), 0.92, 0.92, origin=(54, 54))

        return [(strip(31, 52, 35, 25, 71), "a"), (strip(56, 77, 67.6, 37, 83), "b")]

    # three cards fanned like parts
    front = s(box(27, 45, 65, 76), 6)
    mid = s(box(35, 37, 73, 68), 6)
    back = s(box(43, 29, 81, 60), 6)
    front_cut = front.difference(s(Polygon([(40, 52), (54, 60.5), (40, 69)]), 1.4))
    cards = [(back.difference(mid.buffer(2.6)), "c"), (mid.difference(front.buffer(2.6)), "b"), (front_cut, "a")]
    return [(affinity.scale(g, 0.95, 0.95, origin=(54, 54)), c) for g, c in cards]


def shade(hexa, light):
    r, g, b = (int(hexa[i:i + 2], 16) / 255 for i in (1, 3, 5))
    h, _, s = colorsys.rgb_to_hls(r, g, b)
    r, g, b = colorsys.hls_to_rgb(h, light, min(s, 0.72))
    return "#%02X%02X%02X" % (round(r * 255), round(g * 255), round(b * 255))


def tones(look, seed):
    if look == "classic":  # the colour fills the icon
        return {"a": "#FFFFFF", "b": shade(seed, 0.80), "c": shade(seed, 0.66)}
    return {"a": shade(seed, 0.64), "b": shade(seed, 0.82), "c": shade(seed, 0.47)}  # a dark icon


def path_data(geom):
    d = []
    for p in getattr(geom, "geoms", [geom]):
        for ring in [p.exterior, *p.interiors]:
            points = list(ring.coords)[:-1]
            d.append("M" + "L".join(f"{x:.2f},{y:.2f}" for x, y in points) + "Z")
    return "".join(d)


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8", newline="\n")


def vector(name, pieces):
    paths = "".join(
        f'    <path\n        android:fillColor="{colour}"\n        android:fillType="evenOdd"\n'
        f'        android:pathData="{path_data(g)}" />\n'
        for g, colour in pieces
    )
    write(RES / f"drawable/{name}.xml",
          f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {MADE} -->\n'
          '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
          '    android:width="108dp"\n    android:height="108dp"\n'
          '    android:viewportWidth="108"\n    android:viewportHeight="108">\n'
          f"{paths}</vector>\n")


def adaptive(name, design, look, colour):
    ground = f"icon_ground_{colour}" if look == "classic" else "icon_ground_dark"
    write(RES / f"mipmap-anydpi-v26/{name}.xml",
          f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {MADE} -->\n'
          '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
          f'    <background android:drawable="@color/{ground}" />\n'
          f'    <foreground android:drawable="@drawable/ic_{design}_{look}_{colour}" />\n'
          f'    <monochrome android:drawable="@drawable/ic_{design}_mono" />\n'
          "</adaptive-icon>\n")


def camel(*words):
    return "".join(w.title() for w in words)


def main():
    every = [(d, l, c) for d in DESIGNS for l in LOOKS for c in COLOURS]

    for design in DESIGNS:
        vector(f"ic_{design}_mono", [(g, "#FFFFFF") for g, _ in shapes(design, ROUNDING["classic"])])
    for design, look, colour in every:
        tone = tones(look, COLOURS[colour])
        vector(f"ic_{design}_{look}_{colour}", [(g, tone[t]) for g, t in shapes(design, ROUNDING[look])])
        adaptive(f"ic_{design}_{look}_{colour}", design, look, colour)
    # What Android's own lists show, which can't follow the choice
    adaptive("ic_launcher", *DEFAULT)
    adaptive("ic_launcher_round", *DEFAULT)

    grounds = "".join(f'    <color name="icon_ground_{c}">{v}</color>\n' for c, v in {**COLOURS, "dark": DARK}.items())
    write(RES / "values/icon_colors.xml",
          f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {MADE} -->\n<resources>\n{grounds}</resources>\n')

    # The opening screen of Android 12 and later, with the chosen icon on it
    styles = "".join(
        f'    <style name="Theme.App.Splash.{camel(d, l, c)}">\n'
        f'        <item name="windowSplashScreenAnimatedIcon">@mipmap/ic_{d}_{l}_{c}</item>\n    </style>\n'
        for d, l, c in every
    )
    write(RES / "values/icon_splash.xml",
          f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {MADE} -->\n<resources>\n{styles}</resources>\n')

    # One launcher entry for each icon. Only one is switched on at a time
    aliases = "".join(
        f"""
        <activity-alias
            android:name=".Icon{camel(d, l, c)}"
            android:targetActivity=".MainActivity"
            android:enabled="{str((d, l, c) == DEFAULT).lower()}"
            android:exported="true"
            android:icon="@mipmap/ic_{d}_{l}_{c}"
            android:roundIcon="@mipmap/ic_{d}_{l}_{c}">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity-alias>
"""
        for d, l, c in every
    )
    block = f"        <!-- icons: start. {MADE} -->\n{aliases}        <!-- icons: end -->\n"
    text = MANIFEST.read_text(encoding="utf-8")
    text, found = re.subn(r" *<!-- icons: start.*?<!-- icons: end -->\n", lambda _: block, text, flags=re.S)
    if not found:
        raise SystemExit("AndroidManifest.xml has no '<!-- icons: start -->' ... '<!-- icons: end -->' lines")
    write(MANIFEST, text)

    def table(prefix, form):
        rows = []
        for d in DESIGNS:
            for l in LOOKS:
                items = "".join(f"        {prefix}.{form(d, l, c)},\n" for c in COLOURS)
                rows.append(f"    intArrayOf(\n{items.rstrip(',' + chr(10))}\n    )")
        return ",\n".join(rows)

    write(ART, f"""// {MADE}
package com.splitandmerge.mkvslice.platform.icon

import com.splitandmerge.mkvslice.R

// One row for each drawing and app design, in the order of IconDesign, AppLook and AppColor
private val drawings = arrayOf(
{table("R.drawable", lambda d, l, c: f"ic_{d}_{l}_{c}")}
)

private val splashes = arrayOf(
{table("R.style", lambda d, l, c: f"Theme_App_Splash_{camel(d, l, c)}")}
)

private val LauncherIcon.row get() = design.ordinal * 2 + look.ordinal

/** The drawing without its ground, on the 108 x 108 canvas of an adaptive icon. */
val LauncherIcon.drawing: Int get() = drawings[row][color.ordinal]

val LauncherIcon.splashTheme: Int get() = splashes[row][color.ordinal]

/** What the drawing lies on, as 0xAARRGGBB. */
val LauncherIcon.ground: Long
    get() = if (look.ordinal == 0) 0xFF000000L or (color.seed.toLong() and 0xFFFFFFL) else 0xFF{DARK[1:]}L
""")
    print(f"{len(every)} icons written")


if __name__ == "__main__":
    main()
