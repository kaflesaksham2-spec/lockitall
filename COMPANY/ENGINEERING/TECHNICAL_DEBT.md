# Technical Debt

Owner: CTO (03). Priority: P0 = blocks a safe release, P1 = next cycle, P2 = later.

| ID | Area | Debt | Impact | Priority | Proposed fix | Status |
| --- | --- | --- | --- | --- | --- | --- |
| TD-01 | QA | Android app has never run on a device/emulator in this work; the light theme, widget, and habit brain are unverified visually and behaviorally | A build-passing app can still crash or clip on a phone | P0 | Install debug APK on a phone/emulator; walk the main loop; fix and re-run | OPEN - BLOCKED (no adb/emulator) |
| TD-02 | QA | Only one instrumented test (`TargetTapTest`) exists and has never run; JVM tests cover only difficulty and streak | Regressions in PhotoCheck, HabitBrain, Wrapped, reminders go unnoticed | P0 | Add JVM tests for pure rules; run instrumented test on device/CI | IN PROGRESS |
| TD-03 | Release | ~60+ files changed/untracked on `main` with no v1.8 commit; no tag; `latest.json` and website remain v1.7 | Work can be lost; version mismatch if partially deployed | P1 | On founder request: commit on a branch, review, tag on release | OPEN |
| TD-04 | Release | Version strings disagree: `versionName 1.8` vs `latest.json` 1.7; README mentions v1.6 APKs; `DESIGN.md` describes the dark app theme | Confusing for users and future contributors | P1 | Update README/DESIGN with v1.8 release; keep `latest.json` until publish | OPEN |
| TD-05 | Worker | Four providers x 12 s = up to 48 s, above the app's 35 s read timeout | Slow failures look like offline to the app (falls back to ML Kit) | P1 | Add total deadline ~25 s in `runFailover`, keep per-provider 12 s | OPEN |
| TD-06 | Worker | Non-Groq model ids were not verified against live accounts (research returned uncertain late-2026 ids); Groq allowlist still names two Llama 4 models that could be retired | A bad model id = failed provider; allowlist could block newer app builds | P0 before worker deploy | Check each console; update `[vars]`; add a `wrangler tail` check | OPEN - BLOCKED (no keys) |
| TD-07 | Worker | Rate limiter is in-memory per isolate; no request logging, no metrics | Limits leak across isolates; outages are invisible | P1 | Log provider, latency, outcome (no PII/tokens); keep rate limit as best-effort | OPEN |
| TD-08 | Worker | Token verification calls Google `tokeninfo` on every request | Extra latency and external dependency | P2 | Cache public certs and verify JWT locally (Web Crypto) | OPEN |
| TD-09 | CI/CD | No `.github/workflows`; builds, tests and deploys are manual | Regressions only caught by hand | P1 | Add CI: node tests, Gradle unit tests, `assembleDebug`; keep deploy manual | OPEN |
| TD-10 | Website | No automated checks for broken links, JS errors, version consistency | Site can ship a dead link or stale version | P1 | Node smoke test (zero new dependencies) | OPEN |
| TD-11 | Website a11y | Manual browser/screen-reader pass not done: focus under sticky header, muted-text contrast, 200% zoom, 320 px reflow | Possible usability gaps for keyboard/low-vision users | P1 | Manual checklist pass + fixes | OPEN |
| TD-12 | Admin | `public/admin.*` uses old dark styling and client-side-only admin email check (rules are the real gate) | Visual inconsistency; fine security-wise if rules stay correct | P2 | Restyle; add rules tests later | OPEN |
| TD-13 | Android | `PhotoCheck.kt` verdict parsing and prompt live inside a suspend function with Android imports; hard to unit test | Parsing bugs invisible to JVM tests | P1 | Extract pure `parseVerdict(reply)` and test it | OPEN |
| TD-14 | Android | `README.md` / `DESIGN.md` documentation drift after light theme and habit brain | Onboarding confusion | P2 | Refresh docs after device verification | OPEN |
| TD-15 | Docs | Firestore rules have no emulator tests; admin/ownership edge cases are untested | A rules change could open data or break sync | P2 | Add Firebase Emulator rules tests | OPEN |
| TD-16 | Ops | No monitoring, crash-alert triage, or backup check for the keystore and Firestore data | Outages and key loss go unnoticed | P2 | Cheap uptime check + written backup checklist for founder | OPEN |
| TD-17 | Orchestration | Paperclip agent runner installed but server does not start; no model API keys | Blocks multi-agent automation, not the product | P2 | Optional: debug later or remove from scope | OPEN - BLOCKED |

## Paid off this session

| Debt | Fix | Evidence |
| --- | --- | --- |
| Single AI provider (single point of failure) | Server-side failover chain with timeout, skip-missing-key, normalized reply | `workers/groq-proxy/src/index.js`; 12 tests pass |
| No pure-logic unit tests in Android | Added `testImplementation junit:4.13.2` and `BrainRulesTest` (6 tests) | `./gradlew :app:testDebugUnitTest` passes |
| Hero autoplay had no pause control; beat taps 24 px; no arrow keys; no SR message for picked beats | Pause/Play button, 36 px targets, arrow keys, polite live region | `public/*` changed locally; browser verification pending |
| Worker had no CORS preflight | `OPTIONS` 204 + CORS headers | Worker tests pass |
