# Test Report - Session 1 (2026-12-29)

Owner: QA Manager (36). Environment: Windows PC, Git Bash, project root
`C:/Users/nepod/Desktop/PROJECTS/lockitall`. Android SDK installed; **no device and no
emulator on `adb`**, so no Android UI test could run.

## Summary

| # | Check | Command / method | Result | Status |
| --- | --- | --- | --- | --- |
| 1 | Worker failover unit tests | `node --test workers/groq-proxy/test/failover.test.mjs` | 12 pass, 0 fail | VERIFIED (local) |
| 2 | Android JVM unit tests | `./gradlew :app:testDebugUnitTest --console=plain` | BUILD SUCCESSFUL, 6/6 pass | VERIFIED (local) |
| 3 | Android debug build | `./gradlew :app:assembleDebug --console=plain` | BUILD SUCCESSFUL (41 tasks up-to-date, 7 s) | VERIFIED (build) |
| 4 | Website JS syntax | `node --check public/app.js`, `node --check public/admin.js` | Both OK | VERIFIED (local) |
| 5 | Website in packaged Chromium (local server `http://127.0.0.1:8123/`) | Preview tools: reload, DOM clicks, timers, console/network log | Passed (details below) | VERIFIED (local preview) |
| 6 | Android app walkthrough (sign in, lock, earn, convert, shield) | Phone or emulator | Not run | BLOCKED (no device/emulator) |
| 7 | Android instrumented test `TargetTapTest` | `connectedDebugAndroidTest` | Not run | BLOCKED (no device/emulator); never run in this work |
| 8 | Worker deployed live test | `wrangler deploy` + real photo-check | Not run | BLOCKED (no Cloudflare login, no provider keys, model ids unverified) |
| 9 | Website deploy verification | Live https://lockitall.web.app | Not run | BLOCKED (founder approval) |
| 10 | Firestore rules tests | Emulator tests | Not run; no rules tests exist | NOT STARTED |
| 11 | Manual screen-reader / 200% zoom / 320 px reflow pass | Human or tool pass | Not run | NOT STARTED |
| 12 | Admin dashboard sign-in and data load | Browser + admin account | Not run (needs real admin sign-in; not exercised) | NOT STARTED |
| 13 | Cross-browser check (Firefox, Safari) | - | Not run | NOT STARTED |

## 1. Worker tests (12/12 pass)

File: `workers/groq-proxy/test/failover.test.mjs` (Node built-in test runner, no new
dependencies; provider and Google token endpoints are mocked, no real network or keys).

Covered:

- Prompt parsing finds the text and the image data URL.
- Gemini body strips the `data:` prefix, sets `temperature 0`.
- Gemini text extraction joins parts and tolerates an empty reply.
- Gemini answers first when its key is present (only one network call made).
- Missing keys are skipped; Groq answers when it is the only key.
- Gemini HTTP 503 + Groq hanging until timeout -> Cerebras answers; errors recorded
  as `gemini: gemini http 503` and `groq: timeout`.
- OpenRouter answers when it is the only working provider.
- Empty provider reply counts as failure and falls through.
- No keys -> `ok:false`, status 502, tried list empty.
- Handler: `OPTIONS` 204 with CORS, `GET` 405, no token 401.
- Handler: signed-in POST returns 200 with `X-LockItAll-Provider: groq` and OpenAI-shaped body.
- Handler: model outside allowlist -> 400.

First run found 1 real test failure caused by a missing default Gemini model in the
code (`no Gemini model set` even when a key existed). Fixed in `callGemini`
(default `gemini-2.5-flash`), rerun 12/12 pass.

## 2. Android JVM tests (6/6 pass)

File: `app/src/test/java/com/lockitall/app/data/BrainRulesTest.kt`. Added
`testImplementation("junit:junit:4.13.2")` to `app/build.gradle.kts`. No new runtime
dependency.

Covered:

- `HabitBrain.difficultyFor`: GENTLE when quiet (0-1 active days, low streak),
  STEADY in the middle, CHALLENGING only when 5+ active days and streak 5+.
- `UserData.streak`: counts a run ending today or yesterday (current to best = 3 to 3);
  a one-day gap with 1 freeze keeps current streak 3 while best unbroken run stays 2;
  with 0 freezes current is 1; empty input returns 0 to 0.

First run found 1 failing expectation written by QA (expected best streak 3 across a
gap). Reading `UserData.streak` showed `best` is the longest unbroken run by design, so
the test was corrected to `3 to 2`. The production function was not changed to fit a
wrong test.

## 3. Android build

`./gradlew :app:assembleDebug --console=plain` exited 0 with `BUILD SUCCESSFUL`.
`./gradlew :app:testDebugUnitTest --console=plain` compiled app Kotlin + tests and
passed in 13 s (second run). `versionName 1.8`, `versionCode 9`. **No release APK was
built, signed, or published.**

## 4. Website preview check (local, packaged Chromium)

Page saved as `public/index.html` with `styles.css?v=8` and `app.js?v=9`; served by the
local static server on `127.0.0.1:8123` (HTTP 200).

Observed with real DOM clicks and awaited timers:

- Initial state: pause button text `Pause`, `aria-label="Pause the automatic loop"`.
- After clicking Pause: text `Play`, label `Play the automatic loop`.
- Beat `CONVERT` clicked while paused: word `CONVERT`, counter `04`, live region
  `CONVERT: Turn scrn points into screen time. 10 scrn points = 1 minute.`
- Waited 2.6 s while paused: word still `CONVERT`, counter still `04` (loop stopped).
- After clicking Play and waiting 2.7 s: button text `Pause`, word `SPEND`, counter `05`
  (loop resumed).
- Computed beat height: `36px` (was 24 px).
- Console messages during the session: none. Network: page, fonts, CSS, JS, and the
  GitHub v1.7 release lookup returned 200 (APK link data for the current published v1.7).

Not checked in the browser: mobile/phone width layout, reduced-motion emulation,
keyboard Tab/Arrow sequence with a real keyboard, 200% zoom, screen reader output.

## Defects found and fixed in this session

| # | Defect | Where | Fix | Check |
| --- | --- | --- | --- | --- |
| 1 | Photo check depended on one AI provider | `workers/groq-proxy/src/index.js` | 4-provider failover chain, skip missing keys, 12 s timeout, CORS preflight | 12 worker tests pass |
| 2 | Gemini key present but no model var -> provider skipped silently | same | Default `gemini-2.5-flash` when `GEMINI_MODEL` is empty | Worker test "gemini answers first" passes |
| 3 | Hero autoplay loop had no pause control (WCAG 2.2.2) | `public/index.html`, `app.js`, `styles.css` | Pause/Play button; hidden when reduced motion is requested | Preview click test |
| 4 | Beat buttons 24 px tall; no keyboard arrows; no screen-reader message on picked beat | same | 36 px targets, arrow/Home/End keys, polite live region updated only on user click | Computed style + preview click test |
| 5 | No pure-logic JVM tests in the Android module | `app/src/test/**` | Added JUnit 4 test dependency and 6 tests | `testDebugUnitTest` passes |

## Open quality risks

1. The new light theme, widget, and habit brain have never been rendered on a phone.
   Layout clipping, contrast, and widget sizing are unverified.
2. `PhotoCheck.kt` verdict parsing and the new photo quality check are now covered by JVM tests (session 2). `HabitBrain.analyze` still needs an Android context and has no direct JVM test.
3. Provider model ids for Gemini/Cerebras/OpenRouter are unverified (TD-06).
4. Worker total deadline (25 s) is in place and tested; live provider timing is still unverified because the worker is not deployed (TD-05).
5. Website has no automated link/version smoke test (TD-10).
6. New session 2 app code (bundle, missions, freeze, report, share card, group, shield quick mission, photo retake/backup text) compiles and its pure rules have JVM tests, but none of it has been seen on a phone. Group mode and worker `/health` need a rules deploy / worker deploy to work live.

## Release recommendation

**Do not publish v1.8 yet.** Required before release: device walkthrough (T-101),
worker model-id check and deploy (T-102), version alignment and APK signing (T-103),
then founder approval. The website update is ready locally and safe to deploy once the
founder approves (T-104).

## Session 2 checks (2026-12-29) - brainstorm build, local only

- `node --test workers/groq-proxy/test/failover.test.mjs`: **16 pass, 0 fail** (new: total
  budget, failure log lines, `/health` no-secrets, health stats after a photo check).
- `./gradlew :app:testDebugUnitTest --console=plain`: **BUILD SUCCESSFUL, 14 tests, 0 fail**
  (6 in BrainRulesTest + 8 in CoachRulesTest: bundle cost, missions by hour, weekly
  check-in, freeze price/cap, app report, dark/blurry photo check, verdict parser, group code).
- `./gradlew :app:assembleDebug --console=plain`: **BUILD SUCCESSFUL**.
- `node --check public/app.js`, `public/info.js`: **OK**.
- Local site in packaged Chromium at `http://127.0.0.1:8123/`: loop demo Lock -> Earn ->
  Convert and Reset passed with real clicks; calculator showed correct text for 10, 30 and
  120 minutes; changelog page read `latest.json` (v1.7, 7 lines); status page shows the
  "Checking…" state (worker not deployed, so no live answer); no console errors.
- **Not viewed / not run:** any new Android screen on a phone or emulator; share sheet;
  group create/join live (rules not deployed); worker `/health` live; install video (blocked);
  status page success state (needs a deployed worker); screen-reader/zoom pass on new site sections.

## Session 3 checks (2026-12-29) - follow-up list

| Check | Result | Notes |
| --- | --- | --- |
| `node --test workers/groq-proxy/test/failover.test.mjs` | 16/16 pass | unchanged worker code |
| `./gradlew :app:testDebugUnitTest` | 19/19 pass | 6 BrainRules + 8 CoachRules + 5 FollowupRules (quick cap, emergency unlock, sync guard, ledger, photo stats) |
| `./gradlew :app:assembleDebug` | success | debug APK 87,992,388 bytes |
| `./gradlew :app:assembleDebugAndroidTest` | success | test APK 1,066,482 bytes; not run (no device/emulator) |
| `./gradlew :app:assembleRelease` (R8 + shrinkResources) | success | APK 81,164,833 -> 69,657,918 bytes (77.4 -> 66.4 MB, -14.2%); signed with the local release key; **not run on a device** |
| `node --test scripts/site-smoke.test.mjs` | 9/9 pass | version agreement, links, JS syntax, info.js ids, policy text, Try controls |
| CI YAML parse (PyYAML) | ok | workflow still never run on GitHub; needs `GOOGLE_SERVICES_JSON` secret |
| Local Try section accessibility (Chromium) | pass | all 5 controls have names, 2 live regions, labelled slider, contrast 7.5-15.8:1 |
| `firebase deploy --only hosting` | success (two deploys) | first deploy exposed a bug: `info.js` guarded on missing id `status-body`, so the status page stayed on "Checking..." forever. Fixed to `status-note`, cache query bumped to `?v=4`, smoke test added for info.js ids, redeployed |
| Live site `curl` | 200 on `/`, `/changelog`, `/status`, `/terms`, `/privacy` | privacy shows 29 December 2026; index has Try, calculator, tester FAQ, Version 1.7 |
| Live worker `/health` | 405 | old worker code still live; new worker with `/health` was NOT deployed (no wrangler, no Cloudflare login, no provider keys) |
| Firestore rules | not deployed | groups rules wait for release |

Open risks from this session:
1. The shrunk release APK has no device run. R8 keep rules cover Firebase, ML Kit,
   GMS and ODML, but sign-in, photo checks, pose detection and widget must be tried on a
   phone before publishing.
2. Live status page now reports that it cannot reach the photo check service, because
   the live worker has no `/health` route yet. Zero data risk; it clears after the
   worker deploy.
3. Emergency unlock and quick mission cap are only unit-tested, not tapped on a phone.
4. Study group live test and two-phone sync test still need real devices and Firestore rules.
