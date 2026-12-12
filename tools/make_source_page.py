#!/usr/bin/env python3
"""Build the self-contained HTML hand-off page for the 1.4a build-log fixes.

The page carries four files: a unified diff against the 1.4 tree, a copy button
and a download button for each. The whole file is embedded as base64 so the
download is byte-exact; the diff is rendered here rather than in the browser so
the page has no dependencies and prints correctly.

    python3 tools/make_source_page.py [out.html]
"""

import base64
import difflib
import html
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# (path, what changed, [(new snippet, old snippet), ...])
# The pairs are applied in reverse to the current file to recover the 1.4 text,
# so the diff is generated rather than hand-written and cannot drift from the
# code. Each assertion fails loudly if a snippet stops matching.
FILES = [
    (
        "app/src/main/AndroidManifest.xml",
        "The remove-node went, and with it <code>xmlns:tools</code>, which had no "
        "other user. The APK no longer declares READ_CONTACTS at all.",
        [
            (
                '<manifest xmlns:android="http://schemas.android.com/apk/res/android">',
                '<manifest xmlns:android="http://schemas.android.com/apk/res/android"\n'
                '    xmlns:tools="http://schemas.android.com/tools">',
            ),
            (
                "    <!--\n"
                "        READ_CONTACTS used to be removed here with tools:node=\"remove\" to strip\n"
                "        a declaration that an older androidx.work merged in. Nothing on the\n"
                "        classpath declares it any more, and the manifest merger warns about a\n"
                "        remove-node that removes nothing, so the node is gone.\n"
                "    -->",
                '    <uses-permission\n'
                '        android:name="android.permission.READ_CONTACTS"\n'
                '        tools:node="remove" />',
            ),
        ],
    ),
    (
        "tools/AndroidManifest.template.xml",
        "Same two edits. This template generates the manifest above, so without it "
        "the warning returns the next time the aliases are regenerated.",
        [
            (
                '<manifest xmlns:android="http://schemas.android.com/apk/res/android">',
                '<manifest xmlns:android="http://schemas.android.com/apk/res/android"\n'
                '    xmlns:tools="http://schemas.android.com/tools">',
            ),
            (
                "    <!--\n"
                "        READ_CONTACTS used to be removed here with tools:node=\"remove\" to strip\n"
                "        a declaration that an older androidx.work merged in. Nothing on the\n"
                "        classpath declares it any more, and the manifest merger warns about a\n"
                "        remove-node that removes nothing, so the node is gone.\n"
                "    -->",
                '    <uses-permission\n'
                '        android:name="android.permission.READ_CONTACTS"\n'
                '        tools:node="remove" />',
            ),
        ],
    ),
    (
        "app/src/main/java/com/ys/calendar/reminder/ReminderReceiver.kt",
        "<code>DateX.zone()</code> returns a non-null <code>ZoneId</code>, so the guard "
        "in front of the clock-format call was a constant. It is gone, and the call is "
        "now a named local.",
        [
            (
                '        // DateX.zone() returns a non-null ZoneId, so the "!= null" guard that\n'
                "        // used to sit in front of this was always true and the compiler said so.\n"
                "        val use24h = android.text.format.DateFormat.is24HourFormat(context)\n"
                '        val whenText = if (allDay) "All day" else DateX.timeRange(start, start + 3_600_000L, use24h)',
                '        val whenText = if (allDay) "All day" else DateX.timeRange(start, start + 3_600_000L, DateX.zone() != null && android.text.format.DateFormat.is24HourFormat(context))',
            ),
        ],
    ),
    (
        "app/proguard-rules.pro",
        "No rule is added, because no rule helps: R8's note filter does not apply to a "
        "diagnostic that carries a rule instead of a class. What is added is the "
        "explanation, so the seven lines are not chased again.",
        [
            (
                "# A clean build prints seven lines like\n"
                "#   Info: Proguard configuration rule does not match anything:\n"
                "#     `-keepclassmembers class j$.util.concurrent.ConcurrentHashMap { int sizeCtl; ... }`\n"
                "# They are not warnings and they are not about this app. desugar_jdk_libs_configuration\n"
                '# ships those keep rules in desugar.json ("shrinker_config") for the j$ backport\n'
                "# classes it emits below minSdk 26. At minSdk 26 java.time is in the platform, so\n"
                "# those classes are never emitted and every rule in that block matches nothing.\n"
                "# They cannot be filtered: R8's -dontnote applies to diagnostics that carry a class,\n"
                '# and a "rule did not match" note does not. The desugaring itself is load-bearing\n'
                "# here (LocalDate.ofInstant is Java 9 and is retargeted to j$/time/DesugarLocalDate),\n"
                "# so the fix is not to turn it off — it is to ignore these seven lines.\n"
                "\n",
                "",
            ),
        ],
    ),
]


def read(path):
    with open(os.path.join(ROOT, path), "rb") as fh:
        return fh.read()


def previous_version(raw, pairs):
    """Recover the 1.4 text by reversing each edit, newest snippet first."""
    text = raw.decode("utf-8")
    for new, old in reversed(pairs):
        if new not in text:
            raise SystemExit("snippet not found in current file:\n" + new[:200])
        text = text.replace(new, old, 1)
    return text


def diff_rows(before, after, path):
    a = before.splitlines(keepends=True)
    b = after.splitlines(keepends=True)
    out = []
    for line in difflib.unified_diff(a, b, fromfile="a/" + path, tofile="b/" + path, n=4):
        body = html.escape(line.rstrip("\n"))
        if line.startswith("+++") or line.startswith("---"):
            cls = "meta"
        elif line.startswith("@@"):
            cls = "hunk"
        elif line.startswith("+"):
            cls = "add"
        elif line.startswith("-"):
            cls = "del"
        else:
            cls = "ctx"
        out.append(f'<span class="ln {cls}">{body or " "}</span>')
    return "\n".join(out)


EXCERPT = """  <div class="excerpt">-keepclassmembers class j$.util.concurrent.ConcurrentHashMap$TreeBin { int lockState; }
-keepclassmembers class j$.util.concurrent.ConcurrentHashMap { int sizeCtl; int transferIndex; ... }
-keepclassmembers class j$.util.concurrent.ConcurrentHashMap$CounterCell { long value; }
-keepclassmembers enum * { public static **[] values(); ... public static final !synthetic &lt;fields&gt;; }
-keepclassmembers class j$.util.IntSummaryStatistics { long count; long sum; int min; int max; }
-keepclassmembers class j$.util.LongSummaryStatistics { long count; long sum; long min; long max; }
-keepclassmembers class j$.util.DoubleSummaryStatistics { long count; double sum; double min; double max; }</div>"""

CSS = """
:root{
  --bg:#0f1115; --surface:#161a21; --surface-2:#1c222b; --line:#262d38;
  --ink:#e8ecf2; --muted:#98a3b3; --faint:#6b7686;
  --accent:#4d8dff; --add:#1f3a2a; --add-ink:#8fe0ad;
  --del:#3d2028; --del-ink:#f0a0ae; --hunk:#1b2a3d; --hunk-ink:#8fb8ff;
}
*{box-sizing:border-box}
html,body{margin:0;padding:0;background:var(--bg);color:var(--ink);
  font:15px/1.65 -apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,"Helvetica Neue",Arial,sans-serif;
  -webkit-font-smoothing:antialiased}
.wrap{max-width:1020px;margin:0 auto;padding:56px 24px 96px}
.kicker{color:var(--accent);font-size:12.5px;font-weight:650;letter-spacing:.12em;text-transform:uppercase}
h1{font-size:36px;line-height:1.15;letter-spacing:-.02em;margin:12px 0 0;font-weight:700}
.lede{color:var(--muted);font-size:16.5px;margin:16px 0 0;max-width:70ch}
.lede b{color:var(--ink);font-weight:600}
.stats{display:flex;gap:10px;margin:30px 0 44px;flex-wrap:wrap}
.stat{background:var(--surface);border:1px solid var(--line);border-radius:14px;padding:14px 20px;min-width:150px}
.stat b{display:block;font-size:26px;letter-spacing:-.02em;line-height:1.2}
.stat span{color:var(--faint);font-size:12.5px}
.stat.ok b{color:#5fd39a}
.stat.warn b{color:#f0b45f}
h2{font-size:13px;letter-spacing:.1em;text-transform:uppercase;color:var(--faint);
  margin:44px 0 14px;font-weight:650}
.card{background:var(--surface);border:1px solid var(--line);border-radius:16px;overflow:hidden;margin:0 0 18px}
.head{display:flex;align-items:center;gap:14px;padding:13px 16px;border-bottom:1px solid var(--line);
  background:linear-gradient(180deg,#1a1f27,#171b22);flex-wrap:wrap}
.path{font:12.5px/1.5 ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;color:#c8d2e0;
  overflow-wrap:anywhere;flex:1 1 340px}
.acts{display:flex;gap:8px;margin-left:auto}
button{font:inherit;font-size:12.5px;font-weight:600;color:var(--ink);background:var(--surface-2);
  border:1px solid var(--line);border-radius:9px;padding:7px 13px;cursor:pointer;transition:.15s}
button:hover{border-color:#3a4553;background:#222a35}
button:active{transform:translateY(1px)}
button.done{color:#8fe0ad;border-color:#2c5741}
.why{padding:13px 16px;color:var(--muted);font-size:14px;border-bottom:1px solid var(--line);background:#141821}
.why code{font:12.5px ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;
  background:#1d232c;border:1px solid var(--line);border-radius:5px;padding:1px 5px;color:#c8d2e0}
pre{margin:0;padding:12px 0;overflow-x:auto;font:12.5px/1.75 ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;
  background:#12161d;tab-size:4}
.ln{display:block;padding:0 16px;white-space:pre}
.ln.meta{color:#68758a}
.ln.hunk{color:var(--hunk-ink);background:var(--hunk)}
.ln.add{color:var(--add-ink);background:var(--add)}
.ln.del{color:var(--del-ink);background:var(--del)}
.ln.ctx{color:#a6b2c2}
.note{background:var(--surface);border:1px solid var(--line);border-left:3px solid var(--accent);
  border-radius:12px;padding:18px 20px;color:var(--muted);font-size:14.5px}
.note b{color:var(--ink)}
.note code,footer code{font:12.5px ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;
  background:#1d232c;border:1px solid var(--line);border-radius:5px;padding:1px 5px;color:#c8d2e0}
.excerpt{margin:14px 0 0;background:#12161d;border:1px solid var(--line);border-radius:10px;
  padding:12px 14px;font:12px/1.8 ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;
  color:#9aa6b6;overflow-x:auto;white-space:pre}
footer{margin-top:52px;padding-top:22px;border-top:1px solid var(--line);color:var(--faint);font-size:13px}
"""

JS = """
const FILES = __DATA__;
const dec = new TextDecoder();
function bytesOf(name){
  const bin = atob(FILES[name]);
  const arr = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) arr[i] = bin.charCodeAt(i);
  return arr;
}
document.querySelectorAll('.acts').forEach(function (box) {
  const name = box.dataset.file;
  const base = name.split('/').pop();
  const copy = box.querySelector('[data-copy]');
  const dl = box.querySelector('[data-dl]');
  copy.addEventListener('click', async function () {
    const text = dec.decode(bytesOf(name));
    try {
      await navigator.clipboard.writeText(text);
    } catch (e) {
      const ta = document.createElement('textarea');
      ta.value = text; document.body.appendChild(ta); ta.select();
      document.execCommand('copy'); ta.remove();
    }
    const old = copy.textContent;
    copy.textContent = 'Copied'; copy.classList.add('done');
    setTimeout(function () { copy.textContent = old; copy.classList.remove('done'); }, 1400);
  });
  dl.addEventListener('click', function () {
    const url = URL.createObjectURL(new Blob([bytesOf(name)], {type: 'text/plain;charset=utf-8'}));
    const a = document.createElement('a');
    a.href = url; a.download = base; document.body.appendChild(a); a.click(); a.remove();
    setTimeout(function () { URL.revokeObjectURL(url); }, 4000);
  });
});
"""


def build(out_path):
    sections = []
    data = {}
    total_add = total_del = 0
    for path, why, pairs in FILES:
        raw = read(path)
        after = raw.decode("utf-8")
        before = previous_version(raw, pairs)
        rows = diff_rows(before, after, path)
        total_add += sum(1 for ln in rows.split("\n") if 'class="ln add"' in ln)
        total_del += sum(1 for ln in rows.split("\n") if 'class="ln del"' in ln)
        data[path] = base64.b64encode(raw).decode("ascii")
        sections.append(
            f'<section class="card">\n'
            f'  <div class="head">\n'
            f'    <div class="path">{html.escape(path)}</div>\n'
            f'    <div class="acts" data-file="{html.escape(path)}">\n'
            f"      <button data-copy>Copy file</button>\n"
            f"      <button data-dl>Download</button>\n"
            f"    </div>\n"
            f"  </div>\n"
            f'  <div class="why">{why}</div>\n'
            f"  <pre>{rows}</pre>\n"
            f"</section>"
        )

    page = f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>YS Calendar — build log cleanup</title>
<style>{CSS}</style>
</head>
<body>
<div class="wrap">
  <div class="kicker">YS Calendar · 1.4a</div>
  <h1>Build log cleanup</h1>
  <p class="lede">The release log you pasted had three kinds of line in it. Two were real
  and are fixed here. The other seven look like warnings, are not, and cannot be fixed
  from this project — so they are <b>explained</b> instead, with the evidence.</p>

  <div class="stats">
    <div class="stat ok"><b>0</b><span>warnings after the fix</span></div>
    <div class="stat warn"><b>7</b><span>R8 info lines, library-owned</span></div>
    <div class="stat"><b>4</b><span>files changed</span></div>
    <div class="stat"><b>+{total_add} / −{total_del}</b><span>lines</span></div>
  </div>

  <h2>The three lines</h2>
  <div class="note">
    <b>1 · the manifest warning.</b> A <code>tools:node="remove"</code> removes a
    declaration that some other manifest merges in. Nothing on the classpath declares
    <code>READ_CONTACTS</code> any more, so the node removed nothing and the merger said so.
    Deleted — and so is <code>xmlns:tools</code>, which then had no user. Verified in the
    artifact: <code>aapt2 dump permissions</code> on the release APK lists 14 uses-permission entries
    and <code>READ_CONTACTS</code> is not one of them.<br><br>
    <b>2 · the Kotlin warning.</b> <code>DateX.zone()</code> is
    <code>fun zone(): ZoneId</code>. A <code>ZoneId</code> cannot be null, so
    <code>DateX.zone() != null &amp;&amp; …</code> was a constant the compiler folded away.<br><br>
    <b>3 · the seven <code>Info:</code> lines.</b> They come from
    <code>desugar_jdk_libs_configuration-2.0.4.jar</code> →
    <code>desugar.json</code> → <code>"shrinker_config"</code>: keep rules for the
    <code>j$</code> backport classes that library emits <i>below</i> minSdk 26. At minSdk 26
    those classes are never emitted, so every rule in that block matches nothing and R8
    reports it once. Seven rules, seven lines, none of them about this app.
  </div>

  {EXCERPT}

  <p class="lede" style="margin-top:20px">Why not just silence them? Two reasons, both
  checked. <b>R8's note filter does not reach this diagnostic:</b>
  <code>-dontnote j$.**</code> still printed all seven, because the note carries a rule
  rather than a class. And <b>the desugaring cannot be dropped:</b> the release dex
  contains <code>Lj$/time/DesugarLocalDate;</code> — <code>LocalDate.ofInstant</code> is
  Java 9 and is being retargeted for API 26–32. Turning it off would trade seven info
  lines for a <code>NoSuchMethodError</code> on older devices.</p>

  <h2>The four files</h2>
  {''.join(sections)}

  <h2>How this was verified</h2>
  <div class="note">
    <code>./gradlew clean --no-build-cache</code> then
    <code>./gradlew assembleRelease --no-build-cache</code> → exit 0, no
    <code>Warning:</code> and no <code>w:</code> lines, seven <code>Info:</code> lines
    (expected), APK built.<br><br>
    Two traps, both of which produced a fake "fixed" log before they were caught:
    <code>org.gradle.caching=true</code> means a clean rebuild restores R8 output
    FROM-CACHE and prints <i>nothing at all</i>; and a Gradle daemon that dies of OOM also
    prints nothing. Check the exit code, not the absence of output.
  </div>

  <footer>
    Diffs above are generated from the working tree, so they cannot drift from the code.
    Each file is embedded whole — <b>Download</b> writes it back byte for byte,
    <b>Copy file</b> puts it on the clipboard. Nothing else in the project changed:
    versionName 1.4, versionCode 5.
  </footer>
</div>
<script>{JS.replace("__DATA__", json.dumps(data, ensure_ascii=False))}</script>
</body>
</html>
"""
    with open(out_path, "w", encoding="utf-8") as fh:
        fh.write(page)
    print(f"wrote {out_path}  ({len(page)/1024:.0f} KB, {len(FILES)} files, "
          f"+{total_add}/-{total_del})")


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "..", "source-1.4a.html")
    build(out)
