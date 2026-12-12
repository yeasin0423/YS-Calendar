#!/usr/bin/env python3
"""Contact sheet of every date icon, with the tile centre drawn, so the optical
centring can be judged across all 31 days at once."""
import io
import os
import re
import sys

import cairosvg
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAW = os.path.join(ROOT, "app", "src", "main", "res", "drawable")
FACE = "#EDEEF1"
TAGS = ["sun", "mon", "tue", "wed", "thu", "fri", "sat"]


def render(day, px=150):
    import datetime
    wd = datetime.date(2026, 1, day).weekday()
    tag = TAGS[0] if wd == 6 else TAGS[wd + 1]
    src = open(os.path.join(DRAW, f"ic_fg_d{day}_{tag}.xml")).read()
    paths = re.findall(r'android:fillColor="(#[0-9A-Fa-f]{6})"\s*\n?\s*android:pathData="([^"]+)"', src)
    body = "".join(f'<path d="{d}" fill="{c}" fill-rule="evenodd"/>' for c, d in paths)
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{px}" height="{px}" '
           f'viewBox="18 18 72 72"><rect x="18" y="18" width="72" height="72" fill="{FACE}"/>'
           f'{body}</svg>')
    png = cairosvg.svg2png(bytestring=svg.encode(), output_width=px, output_height=px)
    return Image.open(io.BytesIO(png)).convert("RGB")


def main():
    cell, cols, pad = 150, 7, 6
    rows = 5
    sheet = Image.new("RGB", (cols * (cell + pad) + pad, rows * (cell + pad) + pad), (205, 210, 216))
    dr = ImageDraw.Draw(sheet)
    for i in range(1, 32):
        r, c = divmod(i - 1, cols)
        im = render(i, cell)
        x, y = pad + c * (cell + pad), pad + r * (cell + pad)
        sheet.paste(im, (x, y))
        dr.line([(x + cell // 2, y), (x + cell // 2, y + cell)], fill=(230, 60, 60), width=1)
    out = sys.argv[1] if len(sys.argv) > 1 else "/tmp/icons_all.png"
    sheet.save(out)
    print(out, sheet.size)


if __name__ == "__main__":
    main()
