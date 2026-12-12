#!/usr/bin/env python3
"""
YS Calendar — release packaging.

One command turns the Gradle output into the three things that actually get
handed over:

    YS-Calendar-<ver>.apk            the signed APK
    YS-Calendar-<ver>-source.zip     the project, without build/ or .gradle/
    YS-Calendar-<ver>-download.html  both files embedded as base64

The HTML exists because APK and ZIP attachments are frequently blocked by mail
clients, chat apps and browsers. A .html file is always allowed, and the payload
travels inside it: open it, press the button, get a byte-identical file.

Usage:
    ./gradlew :app:assembleRelease
    python3 tools/package.py

The APK must already be built; this script only reads it.
"""

import base64
import hashlib
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WORKSPACE = os.path.dirname(ROOT)
TOOLS = os.path.join(ROOT, "tools")

APK_DIR = os.path.join(ROOT, "app", "build", "outputs", "apk", "release")
# -Punsigned drops the debug signing config, and AGP then names the output
# app-release-unsigned.apk. Both are valid hand-offs; unsigned wins if present.
APK_UNSIGNED = os.path.join(APK_DIR, "app-release-unsigned.apk")
APK_SIGNED = os.path.join(APK_DIR, "app-release.apk")
TEMPLATE = os.path.join(TOOLS, "download-template.html")
README = os.path.join(ROOT, "README.md")
NOTES = os.path.join(ROOT, "YS-Calendar-notes.txt")

EXCLUDE_DIRS = {"build", ".gradle", ".kotlin", ".idea"}
EXCLUDE_FILES = {"local.properties"}


def version() -> str:
    """Read versionName from the Gradle file rather than duplicating it here."""
    text = open(os.path.join(ROOT, "app", "build.gradle.kts")).read()
    m = re.search(r'versionName\s*=\s*"([^"]+)"', text)
    if not m:
        sys.exit("could not read versionName from app/build.gradle.kts")
    return m.group(1)


def sha256(path: str) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def human(num: int) -> str:
    return f"{num / 1048576:.2f} MB" if num >= 1048576 else f"{num / 1024:.0f} KB"


def b64(path: str) -> str:
    with open(path, "rb") as fh:
        return base64.b64encode(fh.read()).decode("ascii")


def zip_source(dest: str) -> int:
    """Zip the project the way it should arrive: no build output, no caches."""
    count = 0
    with zipfile.ZipFile(dest, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for base, dirs, files in os.walk(ROOT):
            dirs[:] = [d for d in dirs if d not in EXCLUDE_DIRS]
            for name in files:
                if name in EXCLUDE_FILES or name.endswith((".iml", ".hprof")):
                    continue
                full = os.path.join(base, name)
                rel = os.path.relpath(full, ROOT)
                z.write(full, os.path.join(os.path.basename(ROOT), rel))
                count += 1
    return count


def main() -> None:
    # Pick whichever output is newer: a stale app-release.apk from an earlier
    # signed build must not win over a fresh unsigned one, or the reverse.
    candidates = [p for p in (APK_UNSIGNED, APK_SIGNED) if os.path.exists(p)]
    if not candidates:
        sys.exit(f"missing {APK_SIGNED}\nrun: ./gradlew :app:assembleRelease [-Punsigned]")
    apk_src = max(candidates, key=os.path.getmtime)
    unsigned = apk_src == APK_UNSIGNED

    ver = version()
    suffix = "-unsigned" if unsigned else ""
    apk = os.path.join(WORKSPACE, f"YS-Calendar-{ver}{suffix}.apk")
    src = os.path.join(WORKSPACE, f"YS-Calendar-{ver}-source.zip")
    page = os.path.join(WORKSPACE, f"YS-Calendar-{ver}-download.html")

    shutil.copyfile(apk_src, apk)

    file_count = zip_source(src)
    kt_count = sum(1 for n in zipfile.ZipFile(src).namelist() if n.endswith(".kt"))

    values = {
        "{{VERSION}}": ver,
        "{{APK_NAME}}": os.path.basename(apk),
        "{{APK_SIZE}}": human(os.path.getsize(apk)),
        "{{APK_SHA}}": sha256(apk),
        "{{APK_KIND}}": "unsigned release — sign before installing" if unsigned else "signed release",
        "{{ZIP_NAME}}": os.path.basename(src),
        "{{ZIP_SIZE}}": human(os.path.getsize(src)),
        "{{ZIP_SHA}}": sha256(src),
        "{{KT_COUNT}}": str(kt_count),
        "{{README_SIZE}}": human(os.path.getsize(README)),
        "{{NOTES_SIZE}}": human(os.path.getsize(NOTES)),
        "{{APK_B64}}": b64(apk),
        "{{ZIP_B64}}": b64(src),
        "{{README_B64}}": b64(README),
        "{{NOTES_B64}}": b64(NOTES),
    }

    html = open(TEMPLATE, encoding="utf-8").read()
    for key, val in values.items():
        html = html.replace(key, val)

    leftover = re.findall(r"\{\{[A-Z_0-9]+\}\}", html)
    if leftover:
        sys.exit(f"unfilled placeholders: {sorted(set(leftover))}")

    with open(page, "w", encoding="utf-8") as fh:
        fh.write(html)

    print(f"version        {ver}")
    print(f"apk            {apk}  {human(os.path.getsize(apk))}  {values['{{APK_SHA}}'][:16]}")
    print(f"source         {src}  {human(os.path.getsize(src))}  {file_count} files, {kt_count} .kt")
    print(f"download page  {page}  {human(os.path.getsize(page))}")


if __name__ == "__main__":
    main()
