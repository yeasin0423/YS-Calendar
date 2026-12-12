#!/usr/bin/env python3
"""Wraps .github/workflows/build-release.yml into a single self-contained HTML
page with a download button, the way the release download page wraps the APK."""
import base64
import hashlib
import html
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, ".github", "workflows", "build-release.yml")
OUT = os.path.join(os.path.dirname(ROOT), "build-release.html")
TXT = os.path.join(os.path.dirname(ROOT), "build-release.txt")

raw = open(SRC, "rb").read()
text = raw.decode()
b64 = base64.b64encode(raw).decode()
sha = hashlib.sha256(raw).hexdigest()
size = len(raw)
lines = text.count("\n")

page = f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>build-release.yml — YS Calendar</title>
<style>
  :root{{
    --bg:#0e0f12; --surface:#171a1f; --surface-2:#1e2229; --line:#2a2f38;
    --text:#eef1f6; --muted:#8e97a6; --accent:#4d8dff; --accent-press:#3a76e0;
    --good:#3ecf8e;
  }}
  *{{box-sizing:border-box;-webkit-tap-highlight-color:transparent}}
  html,body{{margin:0;padding:0}}
  body{{
    background:radial-gradient(1200px 600px at 50% -10%, #1b2130 0%, var(--bg) 55%) no-repeat, var(--bg);
    color:var(--text);
    font:400 15px/1.55 -apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,"Helvetica Neue",Arial,sans-serif;
    padding:44px 20px 72px; min-height:100vh;
  }}
  .wrap{{max-width:820px;margin:0 auto}}
  header{{margin-bottom:30px}}
  .eyebrow{{display:inline-flex;align-items:center;gap:8px;font-size:12px;
    letter-spacing:.14em;text-transform:uppercase;color:var(--muted);margin-bottom:14px}}
  .dot{{width:7px;height:7px;border-radius:50%;background:var(--good);
    box-shadow:0 0 0 4px rgba(62,207,142,.13)}}
  h1{{font-size:30px;line-height:1.2;margin:0 0 10px;font-weight:650;letter-spacing:-.02em}}
  .sub{{color:var(--muted);margin:0;max-width:62ch}}
  .sub b{{color:#c9d1de;font-weight:500}}
  .card{{background:var(--surface);border:1px solid var(--line);border-radius:20px;
    padding:20px 22px;margin-bottom:14px;display:flex;gap:18px;align-items:center;flex-wrap:wrap}}
  .icon{{flex:0 0 52px;height:52px;border-radius:14px;display:grid;place-items:center;
    background:linear-gradient(160deg,#24304a,#1a1f2b);border:1px solid #2f3a4f;
    font-size:11px;letter-spacing:.09em;font-weight:700;color:#a3b4cc}}
  .meta{{flex:1;min-width:200px}}
  .name{{font-weight:600;font-size:16px;letter-spacing:-.01em;word-break:break-all}}
  .desc{{color:var(--muted);font-size:13px;margin-top:3px}}
  .actions{{display:flex;gap:10px;flex-wrap:wrap;margin:18px 0 26px}}
  button{{font:inherit;font-weight:600;border-radius:12px;padding:12px 20px;cursor:pointer;
    border:1px solid transparent;transition:background .15s,border-color .15s}}
  .primary{{background:var(--accent);color:#fff}}
  .primary:hover{{background:var(--accent-press)}}
  .ghost{{background:var(--surface-2);color:var(--text);border-color:var(--line)}}
  .ghost:hover{{border-color:#3b4453}}
  .hint{{color:var(--muted);font-size:13px;line-height:1.9;margin:4px 0 24px}}
  .hint code{{background:var(--surface-2);border:1px solid var(--line);border-radius:6px;
    padding:2px 7px;font-size:12.5px;color:#c9d1de;white-space:nowrap}}
  .hint b{{color:#c9d1de;font-weight:500}}
  pre{{background:var(--surface);border:1px solid var(--line);border-radius:16px;
    padding:18px;overflow:auto;max-height:560px;margin:0;
    font:400 12.5px/1.6 ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;
    color:#cfd7e3;tab-size:2}}
  .k{{color:#7ea6ff}} .c{{color:#6b7585}} .s{{color:#9ad8a9}}
  .hash{{color:var(--muted);font:400 12px/1.5 ui-monospace,Menlo,Consolas,monospace;
    word-break:break-all;margin-top:22px}}
  .ok{{color:var(--good);font-size:13px;margin-left:10px;opacity:0;transition:opacity .2s}}
  .ok.show{{opacity:1}}
</style>
</head>
<body>
<div class="wrap">
  <header>
    <div class="eyebrow"><span class="dot"></span>GitHub Actions workflow</div>
    <h1>build-release.yml</h1>
    <p class="sub">Builds the <b>unsigned</b> release APK on a runner and leaves it as a workflow
    artifact. No key is used in CI — you sign it locally with <b>apksigner</b> and install.</p>
  </header>

  <div class="card">
    <div class="icon">YML</div>
    <div class="meta">
      <div class="name">build-release.yml</div>
      <div class="desc">{size:,} bytes · {lines} lines · workflow_dispatch · JDK 17 · Gradle 8.9</div>
    </div>
  </div>

  <div class="actions">
    <button class="primary" id="dl">Download build-release.yml</button>
    <button class="ghost" id="copy">Copy to clipboard</button>
    <span class="ok" id="ok">copied</span>
  </div>

  <p class="hint">Put it at <code>.github/workflows/build-release.yml</code>, commit, then
  <b>Actions → Build unsigned release APK → Run workflow</b>.</p>

  <pre id="code">{html.escape(text)}</pre>

  <div class="hash">sha256&nbsp;&nbsp;{sha}</div>
</div>

<script>
const B64 = "{b64}";
const NAME = "build-release.yml";

function bytes() {{
  const bin = atob(B64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}}

document.getElementById("dl").addEventListener("click", () => {{
  const url = URL.createObjectURL(new Blob([bytes()], {{ type: "text/yaml" }}));
  const a = document.createElement("a");
  a.href = url; a.download = NAME;
  document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 4000);
}});

document.getElementById("copy").addEventListener("click", async () => {{
  const text = new TextDecoder().decode(bytes());
  try {{
    await navigator.clipboard.writeText(text);
  }} catch (e) {{
    const ta = document.createElement("textarea");
    ta.value = text; document.body.appendChild(ta); ta.select();
    document.execCommand("copy"); ta.remove();
  }}
  const ok = document.getElementById("ok");
  ok.classList.add("show");
  setTimeout(() => ok.classList.remove("show"), 1400);
}});
</script>
</body>
</html>
"""

open(OUT, "w").write(page)
open(TXT, "w").write(text)
print(f"{OUT}  {len(page):,} bytes")
print(f"{TXT}  {size:,} bytes")
print(f"sha256 {sha}")
