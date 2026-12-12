#!/usr/bin/env python3
"""Renders the generated foreground vector at several horizontal offsets so the
optical centre can be judged at real size, instead of trusted to arithmetic."""
import io
import os
import re
import sys

import cairosvg
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAW = os.path.join(ROOT, "app", "src", "main", "res", "drawable")

FACE = "#EDEEF1"


def paths(day, tag):
    src = open(os.path.join(DRAW, f"ic_fg_d{day}_{tag}.xml")).read()
    out = []
    for m in re.finditer(r'android:fillColor="(#[0-9A-Fa-f]{6})"\s*\n?\s*android:pathData="([^"]+)"', src):
        out.append((m.group(1), m.group(2)))
    if not out:
        for m in re.finditer(r'android:pathData="([^"]+)"', src):
            out.append(("#1A1A1A", m.group(1)))
    return out


def render(day, tag, shift_units, px=256):
    """shift_units: horizontal offset in 108-viewport units (negative = left)."""
    body = "".join(
        f'<path d="{d}" fill="{c}" fill-rule="evenodd"/>' for c, d in paths(day, tag)
    )
    svg = f"""<svg xmlns="http://www.w3.org/2000/svg" width="{px}" height="{px}" viewBox="18 18 72 72">
    <rect x="18" y="18" width="72" height="72" fill="{FACE}"/>
    <g transform="translate({shift_units} 0)">{body}</g>
    </svg>"""
    png = cairosvg.svg2png(bytestring=svg.encode(), output_width=px, output_height=px)
    return Image.open(io.BytesIO(png)).convert("RGB")


def main():
    rows = [(24, "thu"), (31, "sat"), (1, "sun"), (11, "tue"), (9, "wed")]
    shifts = [0.0, -0.6, -1.1, -1.6, -2.2]
    cell, pad = 220, 10
    sheet = Image.new("RGB", (cell * len(shifts) + pad * (len(shifts) + 1),
                              cell * len(rows) + pad * (len(rows) + 1)), (214, 218, 223))
    dr = ImageDraw.Draw(sheet)
    for c, s in enumerate(shifts):
        dr.text((pad + c * (cell + pad) + 6, 2), f"shift {s:+.1f}u", fill=(30, 30, 30))
    for r, (day, tag) in enumerate(rows):
        for c, s in enumerate(shifts):
            im = render(day, tag, s, px=cell - 20)
            x = pad + c * (cell + pad) + 10
            y = pad + r * (cell + pad) + 14
            sheet.paste(im, (x, y))
            cx = x + (cell - 20) // 2
            dr.line([(cx, y), (cx, y + cell - 20)], fill=(230, 60, 60), width=1)
    out = sys.argv[1] if len(sys.argv) > 1 else "/tmp/icon_center.png"
    sheet.save(out)
    print(out, sheet.size)


if __name__ == "__main__":
    main()
