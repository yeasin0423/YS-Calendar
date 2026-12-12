#!/usr/bin/env python3
"""
YS Calendar — launcher icon generator.

Produces the date-based icon set that the app toggles through during the day.

Design source: the user supplied reference icon (192 x 192 px):
    * rounded square, near-white face, 3 px light hairline at the edge
    * weekday initials, blue  #3482FF, cap height 29 px, centred at y = 38
    * day of month, near-black #1A1A1A, cap height 79 px, centred at y = 112
    * everything optically centred on the vertical axis

The reference face was pure white, which the user found too bright. The face is
therefore darkened to #ECEDEF (and the hairline to #DCDCE0) while keeping the
same perceived "paper" character.

For the launcher the icon is emitted as an adaptive icon (API 26+), so the
launcher supplies the mask: the face colour is the background layer and the
type sits in the foreground layer, laid out inside the 72 dp safe circle so
that circular, squircle and rounded-square masks all show it intact.

Outputs, for every day 1..31 x weekday 0..6:
    res/drawable/ic_fg_d{day}_{wd}.xml      foreground vector (weekday + day)
    res/mipmap-anydpi-v26/ic_launcher_d{day}_{wd}.xml   adaptive icon
and the activity-alias block in the manifest template.
"""

import os
import re
import sys

from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.misc.transform import Transform

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
FONT_DIR = os.path.join(ROOT, "tools", "fonts")

# ---------------------------------------------------------------- design tokens
FACE = "#EDEEF1"          # #FFFFFF -> #ECEDEF -> #E1E3E7 -> #EDEEF1 (brighter again on request)
HAIRLINE = "#DCDEE3"      # was #D9D9D9 -> #D2D5DB -> #DCDEE3
WEEKDAY_INK = "#3482FF"
DAY_INK = "#1A1A1A"

VIEWPORT = 108.0          # adaptive icon layer size in dp
REF = 192.0               # reference bitmap size
SCALE = 72.0 / 192.0      # reference px -> viewport units (adaptive safe zone)
OFFSET = (VIEWPORT - REF * SCALE) / 2.0

WEEKDAY_LABELS = ["SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT"]
WEEKDAY_TAG = ["sun", "mon", "tue", "wed", "thu", "fri", "sat"]

# reference measurements, in reference pixels
WEEKDAY_CAP = 29.0
WEEKDAY_CENTER_Y = (24 + 52) / 2.0
WEEKDAY_TARGET_W = 73.0
DAY_CAP = 79.0
DAY_CENTER_Y = (73 + 151) / 2.0

# Optical centring. The type block is moved left by the distance between its ink
# bounding box and its ink centre of mass (measured per date from the outlines),
# capped at OPTICAL_MAX of the 72-unit visible width — 2.2 %, about what a
# designer nudges by hand when a numeral block reads right-heavy.
OPTICAL_MAX = 1.8
OPTICAL_GAIN = 1.4


def load(path):
    font = TTFont(path)
    return font, font.getGlyphSet(), font["cmap"], font["head"].unitsPerEm, font["OS/2"].sCapHeight


def glyph_name(cmap, ch):
    return cmap.getBestCmap()[ord(ch)]


def outline(gs, name, size, upem, dx, baseline_y, tracking=0.0, glyphs=None):
    """Return (pathData, advanceWidth) for a glyph or a list of glyphs."""
    scale = size / upem
    pen = SVGPathPen(gs)
    x = dx
    for i, g in enumerate(glyphs if glyphs is not None else [name]):
        t = Transform(scale, 0, 0, -scale, x, baseline_y)
        gs[g].draw(TransformPen(pen, t))
        x += gs[g].width * scale + tracking
    return pen.getCommands()


def advance(gs, glyphs, size, upem, tracking):
    total = sum(gs[g].width for g in glyphs) * size / upem + tracking * (len(glyphs) - 1)
    return total


def ink_bounds(gs, glyphs, size, upem, tracking=0.0):
    """Exact ink box of a run of glyphs, in viewport units, baseline at y = 0.

    Advance-width centring is what made single digits look off to the left: a
    "1" occupies a full tabular advance but only a fraction of it is ink. The
    box below is what the eye actually sees, so it is what gets centred.
    """
    from fontTools.pens.boundsPen import BoundsPen
    scale = size / upem
    pen = BoundsPen(gs)
    x = 0.0
    for g in glyphs:
        gs[g].draw(TransformPen(pen, Transform(scale, 0, 0, -scale, x, 0)))
        x += gs[g].width * scale + tracking
    return pen.bounds  # (x0, y0, x1, y1), y grows downwards


def contours(gs, glyphs, size, upem, tracking=0.0, steps=16):
    """Flattened closed contours of a run of glyphs, baseline y = 0, y downwards."""
    scale = size / upem
    out = []
    x = 0.0
    for g in glyphs:
        from fontTools.pens.recordingPen import RecordingPen
        rec = RecordingPen()
        gs[g].draw(TransformPen(rec, Transform(scale, 0, 0, -scale, x, 0)))
        cur = start = None
        pts = []

        def flush():
            nonlocal pts
            if len(pts) > 2:
                out.append(pts)
            pts = []

        for op, args in rec.value:
            if op == "moveTo":
                flush()
                cur = start = args[0]
                pts = [cur]
            elif op == "lineTo":
                pts.append(args[0])
                cur = args[0]
            elif op in ("curveTo", "qCurveTo"):
                p = list(args)
                if op == "qCurveTo" and len(p) > 2:
                    # A run of implied on-curve points: the last point is real,
                    # the rest are off-curve controls with implied midpoints.
                    end = p[-1]
                    ctrl = p[:-1]
                    prev = cur
                    for i, c in enumerate(ctrl):
                        nxt = end if i == len(ctrl) - 1 else (
                            (c[0] + ctrl[i + 1][0]) / 2.0, (c[1] + ctrl[i + 1][1]) / 2.0
                        )
                        prev = _quad(pts, prev, c, nxt, steps)
                    cur = prev
                elif op == "qCurveTo":
                    cur = _quad(pts, cur, p[0], p[1], steps)
                else:
                    cur = _cubic(pts, cur, p[0], p[1], p[2], steps)
            elif op == "closePath":
                if start is not None:
                    pts.append(start)
                    flush()
                cur = start
        flush()
        x += gs[g].width * scale + tracking
    return out


def ink_centroid(contours):
    """Area centroid of a set of contours (holes carry the opposite winding)."""
    ax = ay = a = 0.0
    for pts in contours:
        for i in range(len(pts) - 1):
            x0, y0 = pts[i]
            x1, y1 = pts[i + 1]
            cross = x0 * y1 - x1 * y0
            a += cross
            ax += (x0 + x1) * cross
            ay += (y0 + y1) * cross
    if abs(a) < 1e-9:
        return None
    return (ax / (3.0 * a), ay / (3.0 * a))


def _quad(out, p0, p1, p2, steps):
    for i in range(1, steps + 1):
        t = i / steps
        a = (1 - t) ** 2
        b = 2 * (1 - t) * t
        c = t * t
        out.append((a * p0[0] + b * p1[0] + c * p2[0], a * p0[1] + b * p1[1] + c * p2[1]))
    return p2


def _cubic(out, p0, p1, p2, p3, steps):
    for i in range(1, steps + 1):
        t = i / steps
        a = (1 - t) ** 3
        b = 3 * (1 - t) ** 2 * t
        c = 3 * (1 - t) * t * t
        d = t ** 3
        out.append((
            a * p0[0] + b * p1[0] + c * p2[0] + d * p3[0],
            a * p0[1] + b * p1[1] + c * p2[1] + d * p3[1],
        ))
    return p3


def clean(path):
    """Compact path data: 2 decimals, no redundant zeros, relative-free."""
    def fmt(m):
        v = round(float(m.group(0)), 2)
        s = ("%.2f" % v).rstrip("0").rstrip(".")
        return "0" if s in ("-0", "") else s
    out = re.sub(r"-?\d+\.\d+", fmt, path)
    out = out.replace(", ", " ").replace(",", " ")
    return re.sub(r"\s+", " ", out).strip()


def build_combo(day, wd, fonts):
    num_font, num_gs, num_cmap, num_upem, num_cap = fonts["num"]
    lbl_font, lbl_gs, lbl_cmap, lbl_upem, lbl_cap = fonts["lbl"]

    center = VIEWPORT / 2.0

    # ---- day of month -------------------------------------------------------
    day_size = (DAY_CAP * SCALE) / (num_cap / num_upem)
    digits = [glyph_name(num_cmap, c) for c in str(day)]
    day_box = ink_bounds(num_gs, digits, day_size, num_upem)
    day_center_y = center + (DAY_CENTER_Y - REF / 2.0) * SCALE
    day_dx = center - (day_box[0] + day_box[2]) / 2.0
    day_baseline = day_center_y - (day_box[1] + day_box[3]) / 2.0
    day_path = clean(outline(num_gs, None, day_size, num_upem,
                             day_dx, day_baseline, glyphs=digits))

    # ---- optical correction -------------------------------------------------
    # The ink box is centred above, which is exact arithmetic and still read as
    # "pushed to the right" on the device. The box is symmetric, but the ink
    # inside it is not: a date usually ends in a stem or a crossbar and starts
    # in a curve, so the centre of mass sits right of the centre of the box and
    # the eye follows the mass. Shift by that measured difference, capped so a
    # lone "1" cannot be dragged into its own flag.
    centroid = ink_centroid(contours(num_gs, digits, day_size, num_upem))
    bias = (centroid[0] - (day_box[0] + day_box[2]) / 2.0) if centroid else 0.0
    # Only ever pull left. A date whose mass sits left of its box ("27") is not
    # what the eye complains about, and pushing it right would just trade one
    # complaint for another.
    optical_x = -min(OPTICAL_MAX, max(0.0, bias * OPTICAL_GAIN))
    day_dx += optical_x

    # ---- weekday initials ---------------------------------------------------
    label = WEEKDAY_LABELS[wd]
    lbl_size = (WEEKDAY_CAP * SCALE) / (lbl_cap / lbl_upem)
    letters = [glyph_name(lbl_cmap, c) for c in label]
    natural = advance(lbl_gs, letters, lbl_size, lbl_upem, 0.0)
    target = WEEKDAY_TARGET_W * SCALE
    tracking = (target - natural) / (len(letters) - 1)
    tracking = max(-0.05 * lbl_size, min(0.12 * lbl_size, tracking))
    lbl_box = ink_bounds(lbl_gs, letters, lbl_size, lbl_upem, tracking)
    lbl_center_y = center + (WEEKDAY_CENTER_Y - REF / 2.0) * SCALE
    # The label rides the same vertical axis as the numeral: two separately
    # centred lines look ragged the moment the numeral is nudged.
    lbl_dx = center - (lbl_box[0] + lbl_box[2]) / 2.0 + optical_x
    lbl_baseline = lbl_center_y - (lbl_box[1] + lbl_box[3]) / 2.0

    # The reference composition sits its type block slightly above the optical
    # centre. Keep the internal relationship (weekday above, numeral below) but
    # centre the block as a whole — that is what reads as "in the middle".
    top = min(lbl_box[1] + lbl_baseline, day_box[1] + day_baseline)
    bottom = max(lbl_box[3] + lbl_baseline, day_box[3] + day_baseline)
    shift = center - (top + bottom) / 2.0
    lbl_baseline += shift
    day_baseline += shift

    lbl_path = clean(outline(lbl_gs, None, lbl_size, lbl_upem,
                             lbl_dx, lbl_baseline,
                             tracking=tracking, glyphs=letters))
    day_path = clean(outline(num_gs, None, day_size, num_upem,
                             day_dx, day_baseline, glyphs=digits))

    fg = f"""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="{WEEKDAY_INK}"
        android:pathData="{lbl_path}" />
    <path
        android:fillColor="{DAY_INK}"
        android:pathData="{day_path}" />
</vector>
"""
    icon = f"""<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_face" />
    <foreground android:drawable="@drawable/ic_fg_d{day}_{WEEKDAY_TAG[wd]}" />
</adaptive-icon>
"""
    return fg, icon


def rounded_rect(x, y, w, h, r):
    """Rounded rectangle as a closed path (cubic corners, k = 0.5523)."""
    k = 0.5523 * r
    return (
        f"M{x + r} {y} L{x + w - r} {y} "
        f"C{x + w - r + k} {y} {x + w} {y + r - k} {x + w} {y + r} "
        f"L{x + w} {y + h - r} "
        f"C{x + w} {y + h - r + k} {x + w - r + k} {y + h} {x + w - r} {y + h} "
        f"L{x + r} {y + h} "
        f"C{x + r - k} {y + h} {x} {y + h - r + k} {x} {y + h - r} "
        f"L{x} {y + r} "
        f"C{x} {y + r - k} {x + r - k} {y} {x + r} {y} Z"
    )


def build_static():
    """Neutral fallback icon: the same face with a minimal calendar glyph."""
    ring_outer = rounded_rect(26, 30, 56, 52, 13)
    ring_inner = rounded_rect(31.5, 35.5, 45, 41, 9)
    body = f"{ring_outer} {ring_inner}"
    header = rounded_rect(31.5, 35.5, 45, 13, 9)
    dots = ""
    for row in range(2):
        for col in range(3):
            cx, cy = 43.5 + col * 10.5, 60 + row * 11
            dots += rounded_rect(cx - 2.4, cy - 2.4, 4.8, 4.8, 2.4) + " "
    fg = f"""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:pivotX="54"
        android:pivotY="54"
        android:scaleX="0.84"
        android:scaleY="0.84">
    <path
        android:fillColor="{DAY_INK}"
        android:fillType="evenOdd"
        android:pathData="{body}" />
    <path
        android:fillColor="{DAY_INK}"
        android:pathData="M26 43 L82 43 L82 48.5 L26 48.5 Z" />
    <path
        android:fillColor="{WEEKDAY_INK}"
        android:pathData="{dots.strip()}" />
    </group>
</vector>
"""
    icon = f"""<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_face" />
    <foreground android:drawable="@drawable/ic_fg_static" />
</adaptive-icon>
"""
    d = os.path.join(RES, "drawable")
    with open(os.path.join(d, "ic_fg_static.xml"), "w") as fh:
        fh.write(fg)
    with open(os.path.join(RES, "mipmap-anydpi-v26", "ic_launcher_static.xml"), "w") as fh:
        fh.write(icon)


def main():
    build_static()
    fonts = {
        "num": load(os.path.join(FONT_DIR, "Roboto-Medium.ttf")),
        "lbl": load(os.path.join(FONT_DIR, "Roboto-Bold.ttf")),
    }

    drawable_dir = os.path.join(RES, "drawable")
    mipmap_dir = os.path.join(RES, "mipmap-anydpi-v26")
    os.makedirs(drawable_dir, exist_ok=True)
    os.makedirs(mipmap_dir, exist_ok=True)

    # drop previously generated icons
    for d, pre in ((drawable_dir, "ic_fg_d"), (mipmap_dir, "ic_launcher_d")):
        for f in os.listdir(d):
            if f.startswith(pre) and f.endswith(".xml"):
                os.remove(os.path.join(d, f))

    count = 0
    for day in range(1, 32):
        for wd in range(7):
            fg, icon = build_combo(day, wd, fonts)
            with open(os.path.join(drawable_dir, f"ic_fg_d{day}_{WEEKDAY_TAG[wd]}.xml"), "w") as fh:
                fh.write(fg)
            with open(os.path.join(mipmap_dir, f"ic_launcher_d{day}_{WEEKDAY_TAG[wd]}.xml"), "w") as fh:
                fh.write(icon)
            count += 1

    # ---- manifest alias block ----------------------------------------------
    # The alias matching the day the APK was generated is enabled in the
    # manifest, so a freshly installed app already shows the right date even
    # before its first launch (a never-launched app receives no broadcasts).
    import datetime
    build_day = datetime.date.today()
    build_tag = f"d{build_day.day}_{WEEKDAY_TAG[build_day.weekday() + 1 if build_day.weekday() < 6 else 0]}"

    lines = []
    for day in range(1, 32):
        for wd in range(7):
            tag = f"d{day}_{WEEKDAY_TAG[wd]}"
            enabled = "true" if tag == build_tag else "false"
            lines.append(f"""        <activity-alias
            android:name=".alias.{tag}"
            android:enabled="{enabled}"
            android:exported="true"
            android:icon="@mipmap/ic_launcher_{tag}"
            android:label="@string/launcher_name"
            android:targetActivity=".MainActivity">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
                <category android:name="android.intent.category.APP_CALENDAR" />
            </intent-filter>
        </activity-alias>""")

    with open(os.path.join(RES, "values", "icon_alias.xml"), "w") as fh:
        fh.write(
            '<?xml version="1.0" encoding="utf-8"?>\n'
            "<!-- Generated by tools/gen_icons.py: the alias enabled in the manifest. -->\n"
            "<resources>\n"
            f'    <string name="default_icon_alias" translatable="false">com.ys.calendar.alias.{build_tag}</string>\n'
            "</resources>\n"
        )


    # ---- application icon ---------------------------------------------------
    # android:icon is a resource, not code: Settings > Apps and the recents card
    # read it straight from the APK, so it can never follow the clock at
    # runtime. Stamping it with the build day means a freshly installed app
    # shows the right date there, and each release refreshes it.
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        with open(os.path.join(mipmap_dir, name), "w") as fh:
            fh.write(f"""<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_face" />
    <foreground android:drawable="@drawable/ic_fg_d{build_day.day}_{WEEKDAY_TAG[build_day.weekday() + 1 if build_day.weekday() < 6 else 0]}" />
</adaptive-icon>
""")

    # ---- Kotlin lookup table -----------------------------------------------
    # The in-app badge draws the same vector the launcher does, so the splash,
    # the permission screen and the home screen can never disagree about a
    # glyph. A generated table beats getIdentifier() at runtime: it is checked
    # by the compiler and costs nothing to resolve.
    pkg_dir = os.path.join(ROOT, "app", "src", "main", "java", "com", "ys", "calendar", "ui", "components")
    os.makedirs(pkg_dir, exist_ok=True)
    rows = []
    for day in range(1, 32):
        cells = ", ".join(f"R.drawable.ic_fg_d{day}_{WEEKDAY_TAG[wd]}" for wd in range(7))
        rows.append(f"        intArrayOf({cells}),")
    kt = """package com.ys.calendar.ui.components

import com.ys.calendar.R

/**
 * Generated by tools/gen_icons.py — do not edit.
 *
 * Maps a calendar date to the foreground vector the launcher is showing, so the
 * in-app badge is the real icon rather than a redrawing of it.
 */
object IconVectors {

    private val table: Array<IntArray> = arrayOf(
%s
    )

    /** [dayOfWeek] is 1 = Monday … 7 = Sunday, as java.time reports it. */
    fun foreground(dayOfMonth: Int, dayOfWeek: Int): Int {
        val day = dayOfMonth.coerceIn(1, 31) - 1
        val wd = dayOfWeek %% 7
        return table[day][wd]
    }
}
""" % "\n".join(rows)
    with open(os.path.join(pkg_dir, "IconVectors.kt"), "w") as fh:
        fh.write(kt)

    template = os.path.join(ROOT, "tools", "AndroidManifest.template.xml")
    manifest = os.path.join(ROOT, "app", "src", "main", "AndroidManifest.xml")
    with open(template) as fh:
        body = fh.read()
    with open(manifest, "w") as fh:
        fh.write(body.replace("{{ALIASES}}", "\n\n".join(lines)))

    print(f"generated {count} icon pairs, manifest aliases: {count}")
    print(f"face {FACE}  weekday {WEEKDAY_INK}  day {DAY_INK}")


if __name__ == "__main__":
    main()
