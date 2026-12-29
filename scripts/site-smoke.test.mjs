// Site smoke tests for LockItAll: version agreement, links, scripts and policy text.
// Run: node --test scripts/site-smoke.test.mjs
// No new dependencies. The app version may be ahead of the published version
// (unreleased work); it may never be behind.
import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), "utf8");
const exists = (rel) => fs.existsSync(path.join(ROOT, rel));

function parseVersion(v) {
  return String(v).split(".").map((n) => parseInt(n, 10) || 0);
}
function versionAtLeast(a, b) {
  const x = parseVersion(a);
  const y = parseVersion(b);
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const d = (x[i] || 0) - (y[i] || 0);
    if (d !== 0) return d > 0;
  }
  return true;
}

const latest = JSON.parse(read("public/latest.json"));
const indexHtml = read("public/index.html");
const appJs = read("public/app.js");
const gradle = read("app/build.gradle.kts");

test("latest.json has valid fields and a matching APK URL", () => {
  assert.match(latest.version, /^\d+\.\d+$/);
  assert.ok(Number.isInteger(latest.versionCode) && latest.versionCode > 0);
  assert.ok(latest.apkUrl.startsWith("https://github.com/"));
  assert.ok(latest.apkUrl.endsWith(`/v${latest.version}/LockItAll-v${latest.version}.apk`));
  assert.equal(latest.sha256.length, 64);
  assert.ok(Array.isArray(latest.changelog) && latest.changelog.length > 0);
});

test("index.html and app.js advertise the published version", () => {
  assert.ok(indexHtml.includes(`Version ${latest.version}`), "index.html version text");
  assert.ok(indexHtml.includes(`LockItAll-v${latest.version}.apk`), "index.html APK file name");
  assert.ok(appJs.includes(`tag: "v${latest.version}"`), "app.js CONFIG tag");
  assert.ok(appJs.includes(`apkName: "LockItAll-v${latest.version}.apk"`), "app.js APK name");
  assert.ok(indexHtml.includes("What changed in " + latest.version), "index.html changelog heading");
});

test("Android app version is equal to or ahead of the published version (never behind)", () => {
  const name = /versionName\s*=\s*"([^"]+)"/.exec(gradle);
  const code = /versionCode\s*=\s*(\d+)/.exec(gradle);
  assert.ok(name && code, "version fields exist in build.gradle.kts");
  assert.ok(
    versionAtLeast(name[1], latest.version),
    `app version ${name[1]} is behind published ${latest.version}`
  );
  assert.ok(Number(code[1]) >= latest.versionCode, "versionCode is not behind latest.json");
});

test("all internal links and assets in public pages resolve", () => {
  const pages = fs.readdirSync(path.join(ROOT, "public")).filter((f) => f.endsWith(".html"));
  const missing = [];
  for (const page of pages) {
    const html = read(`public/${page}`);
    const re = /(?:href|src)="([^"#][^"]*)"/g;
    let m;
    while ((m = re.exec(html))) {
      const url = m[1];
      if (/^(https?:|mailto:|tel:|data:|javascript:)/i.test(url) || url.startsWith("//")) continue;
      const clean = url.split("#")[0].split("?")[0];
      if (!clean) continue;
      const target = clean.startsWith("/") ? `public/${clean.slice(1)}` : `public/${path.posix.normalize(path.join(path.posix.dirname(page), clean))}`;
      if (!exists(target)) missing.push(`${page} -> ${url}`);
    }
  }
  assert.deepEqual(missing, []);
});

test("javascript files pass a syntax check", () => {
  for (const f of ["public/app.js", "public/info.js"]) {
    const res = spawnSync(process.execPath, ["--check", path.join(ROOT, f)], { encoding: "utf8" });
    assert.equal(res.status, 0, `${f}: ${res.stderr}`);
  }
});

test("pages linked from the footer exist and the worker health page is wired", () => {
  assert.ok(indexHtml.includes('href="changelog.html"'));
  assert.ok(indexHtml.includes('href="status.html"'));
  assert.ok(exists("public/changelog.html"));
  assert.ok(exists("public/status.html"));
  const firebase = JSON.parse(read("firebase.json"));
  const csp = firebase.hosting.headers
    .flatMap((h) => h.headers)
    .find((h) => h.key === "Content-Security-Policy").value;
  assert.ok(csp.includes("https://lockitall-photo.lockitall.workers.dev"), "CSP allows worker health URL");
  assert.ok(read("public/info.js").includes("https://lockitall-photo.lockitall.workers.dev/health"));
});

test("policy pages describe study groups, emergency unlock and AI providers", () => {
  for (const page of ["public/privacy.html", "public/terms.html"]) {
    const html = read(page);
    assert.match(html, /study group/i, `${page} study group`);
    assert.match(html, /emergency unlock/i, `${page} emergency unlock`);
    assert.match(html, /Gemini|Cerebras|OpenRouter/, `${page} AI providers`);
    assert.match(html, /29 December 2026/, `${page} updated date`);
  }
});

test("every id that info.js looks up exists on the info pages", () => {
  const infoIds = [...read("public/info.js").matchAll(/getElementById\("([^"]+)"\)/g)].map((m) => m[1]);
  const pageIds = new Set(
    ["public/status.html", "public/changelog.html"]
      .flatMap((f) => [...read(f).matchAll(/\sid="([^"]+)"/g)].map((m) => m[1]))
  );
  const missing = infoIds.filter((id) => !pageIds.has(id));
  assert.deepEqual(missing, [], "info.js ids not found in status/changelog pages");
});

test("site pages have unique ids and labelled controls in the Try section", () => {
  const ids = [...indexHtml.matchAll(/\sid="([^"]+)"/g)].map((m) => m[1]);
  const dupes = ids.filter((id, i) => ids.indexOf(id) !== i);
  assert.deepEqual([...new Set(dupes)], [], "duplicate ids in index.html");
  // Every button has text or aria-label, and the calculator range has a label.
  const tryBlock = indexHtml.slice(indexHtml.indexOf('id="try"'), indexHtml.indexOf('id="faq"'));
  for (const m of tryBlock.matchAll(/<button\b[^>]*>([\s\S]*?)<\/button>/g)) {
    const open = m[0].slice(0, m[0].indexOf(">"));
    const text = m[1].replace(/<[^>]+>/g, "").trim();
    assert.ok(text.length > 0 || /aria-label=/.test(open), "button without an accessible name");
  }
  assert.ok(/<label[^>]*for="calc-minutes"/.test(tryBlock), "slider needs a label");
  assert.ok(/aria-live="polite"/.test(tryBlock), "demo needs a live region");
});
