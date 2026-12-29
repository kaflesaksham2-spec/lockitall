# Active Tasks

Board owner: COO (02). Last update: 2026-12-29, session 2 build (local only).

## Session 3 follow-up build (2026-12-29) - ranked list items

Founder request: "do all the things yourself ... and do all the things you listed".
Statuses are local/verified as shown. Website hosting was deployed (see item 6). No app release, no APK publish, no commit.

| # | Item | Status | Evidence / limits |
| --- | --- | --- | --- |
| 1 | Quick mission daily cap (2 a day, 5 pts each) | COMPLETED (local) | `CoachEngine`, `CoachRepo.claimQuickMission`, `ShieldService`; unit test passes |
| 2 | Run on a real phone or cloud phone | BLOCKED | No adb, no emulator system image, no device. Firebase Test Lab API is on but project billing is off, and the app is arm-only. Existing instrumented test APK compiled only (`assembleDebugAndroidTest`) |
| 3 | Privacy policy + terms for new features | COMPLETED (local) | `privacy.html`, `terms.html`, in-app consent text updated (study group, emergency unlock, AI providers, local-only ledger/stats, date 29 Dec 2026); smoke test checks text; not deployed |
| 4 | Dogfood for one week | NOT POSSIBLE here | Needs the founder's phone and a week of real use |
| 5 | Points ledger | COMPLETED (local) | `PointsLedger.kt`, records from `MinutesRepo`, card in Habits; phone only; unit test passes |
| 6 | Deploy site and worker, check /health live | PARTIAL | Site deployed with Firebase Hosting on 29 Dec (deploy complete; `https://lockitall.web.app`, `/changelog`, `/status`, `/terms`, new privacy all return 200). Worker NOT deployed: no wrangler, no Cloudflare login, no provider keys. Live worker answers 405 to `GET /health` (old code), so the live status page will warn until the worker is redeployed. Firestore rules not deployed |
| 7 | Shrink APK (R8 + resource shrink) | COMPLETED (local build only) | `assembleRelease` passed with `isMinifyEnabled` + `isShrinkResources`; APK 81,164,833 → 69,657,918 bytes (77.4 → 66.4 MB, -11.5 MB / -14.2%). Shrunk release is NOT device-tested, so not for publish |
| 8 | Release smoke script + CI | COMPLETED (local) | `scripts/site-smoke.test.mjs` 8/8 pass; CI runs worker tests, site smoke, YAML check; GitHub secret cannot be added here (no gh CLI / repo admin) |
| 9 | Accessibility check of new screens | PARTIAL | Website Try section checked in Chromium: 5 named controls, 2 live regions, labelled slider, contrast 7.5-15.8:1. Android screens still unviewed (no device) |
| 10 | Two-phone points sync guard | COMPLETED (local) | `CoachEngine.localBalanceChanged`, `SyncManager` keeps changed local balance and pushes it, remembers synced copy; unit test passes |
| 11 | Emergency unlock once a day | COMPLETED (local) | 2 free minutes once per day button on shield, logged in events; unit test passes; limits in terms |
| 12 | Local photo-check stats | COMPLETED (local) | `PhotoStats.kt` counts pass/fail/retake/AI busy/no connection on phone only; card in Habits; unit test passes |
| 13 | Find early testers | PARTIAL | Added "Can I help test LockItAll?" FAQ with GitHub issues link. Recruiting real people is not something I can do |

## Session 2 build update (2026-12-29) - all local, nothing deployed

Founder request: "build broo all the things". Built locally on the working tree. No deploy,
no release, no commit. Statuses below mean the code exists and the listed checks passed.
Android UI changes compile and unit tests pass, but no device test ran (no adb/emulator).

| Task | What was built | Status | Evidence |
| --- | --- | --- | --- |
| T-106 | Worker total deadline 25 s + unit test | COMPLETED (local) | 16/16 worker tests pass |
| T-107 | `.github/workflows/ci.yml` (worker tests, Android unit tests, assembleDebug) | COMPLETED (local) | File written; never run on GitHub (no push). Needs `GOOGLE_SERVICES_JSON` secret |
| T-113 | Worker log line per provider failure/success + in-memory health stats | COMPLETED (local) | Worker tests pass; logs carry no keys, prompt or image |
| T-114 | Earn-while-you-wait: 60 s wait on shield, then quick mission +5 scrn points | COMPLETED (code) | `view_shield.xml`, `ShieldService.kt`; not device-tested |
| T-115 | Unlock bundle: 5 minutes for 45 scrn points | COMPLETED (local) | `CoachEngine.bundleCost`, `MinutesRepo`, `ConvertScreen`; unit tests pass |
| T-116 | Streak freeze bought for 50 scrn points (max 2) | COMPLETED (code) | `CoachRepo.buyStreakFreeze`, `CoachCards.kt`; unit tests for price/cap |
| T-117 | Morning 08:00 and evening 20:00 missions (+5 each, once a day) | COMPLETED (code) | `CoachEngine`, `CoachRepo`, `CoachCards.kt`; unit tests pass |
| T-118 | Loki weekly check-in card from real habit log | COMPLETED (code) | `CoachEngine.weeklyCheckin`; unit tests pass |
| T-119 | App time report: most-used locked app + minutes earned back | COMPLETED (code) | `UsageInsights.lockedUsage`, `CoachEngine.appReport`; unit tests pass; needs usage access on phone |
| T-120 | Dark/blurry photo retake check before AI call | COMPLETED (local) | `PhotoQuality.kt`; unit tests pass |
| T-121 | "Trying a backup..." progress state | COMPLETED (code) | `PhotoCheck.kt`, `HabitsScreen.kt`; not device-tested |
| T-122 | Plain failure text: Photo unclear / AI busy / No connection | COMPLETED (code) | `PhotoCheck.PhotoFail`; parser unit tests pass |
| T-123 | Interactive Lock/Earn/Convert demo on the site | COMPLETED (local) | Preview tested in packaged Chromium |
| T-124 | Earn-back calculator slider with real 10 = 1 math | COMPLETED (local) | Preview tested for 10, 30 and 120 minutes |
| T-125 | One-minute install video or GIF | BLOCKED | Needs a real device/emulator (T-101). Not faked |
| T-126 | Honest FAQ (free, data, AI fails, support) | COMPLETED (local) | `public/index.html`; 2 new questions added (support question + AI failure) |
| T-127 | Changelog page tied to `latest.json` | COMPLETED (local) | `public/changelog.html` + `info.js`; preview shows v1.7 and 7 lines |
| T-128 | Share streak card image (no profile, no feed) | COMPLETED (code) | `util/StreakCard.kt`; not device-tested |
| T-129 | Study group mode: 6-letter code, shared 10 active-day goal, no rankings | COMPLETED (local); live BLOCKED | `GroupRepo.kt`, `CoachCards.kt`, `firestore.rules`; needs rules deploy to work live, not tested live |
| T-130 | Worker `/health` + read-only status page | COMPLETED (local); live BLOCKED | Worker tests pass; `public/status.html`; worker not deployed |
| 3.3 | Supporter tip link | BLOCKED | No real tip URL/account; footer entry is hidden until `CONFIG.tipUrl` is set |
| 3.4 / widget | Widget now shows the next daily mission | COMPLETED (code) | `LockWidget.kt`; device test still BLOCKED |

## In progress

| ID | Task | Owner role | Depends on | Done when | Status |
| --- | --- | --- | --- | --- | --- |
| T-101 | Walk the v1.8 app on a real Android device: sign in -> consent -> profile -> pick habit -> lock app -> earn -> convert -> shield timer | QA (37) + Engineering | Device or emulator with `adb` | Screen-by-screen notes and bug list | BLOCKED |
| T-102 | Deploy updated worker (`workers/groq-proxy`) with provider secrets and verified model ids | Infrastructure (47) + Deployment (46) | Cloudflare login, `GEMINI_API_KEY` / `GROQ_API_KEY` / `CEREBRAS_API_KEY` / `OPENROUTER_API_KEY`, model ids confirmed in each console | `wrangler deploy` output and a live photo-check test returning `X-LockItAll-Provider` | BLOCKED |
| T-103 | Publish v1.8: sign release APK, update `public/latest.json`, website version text and changelog, git tag | Release Manager (50) | T-101, founder approval | Download URL serves v1.8 APK; `latest.json` matches; tag exists | BLOCKED |
| T-104 | Deploy website to https://lockitall.web.app (current local changes: hero pause/play, beat targets, CSS/JS cache bump) | Deployment (46) | Founder approval | Live URL serves new markup; hero pause button works; CSP still clean | BLOCKED |
| T-105 | Add Android JVM tests for PhotoCheck verdict parsing, HabitBrain analyze output, Wrapped schedule, ReminderBrain copy | QA (37) + Engineering | None | `./gradlew :app:testDebugUnitTest` covers those cases and passes | IN PROGRESS |
| T-106 | Worker-wide deadline (~25 s) so four 12 s providers cannot exceed the 35 s Android read timeout | Backend (24) + AI Engineer (32) | None | New unit test for deadline; existing 12 tests pass | NOT STARTED |

## Ready (no blocker)

| ID | Task | Owner role | Done when |
| --- | --- | --- | --- |
| T-107 | Add `.github/workflows/ci.yml`: Node worker tests, Gradle unit tests, `assembleDebug` | DevOps (30) | Workflow file present and YAML valid; cannot be executed on GitHub without push (founder) |
| T-108 | Refresh `README.md` and `DESIGN.md` for v1.8 flow and light app theme | Product Docs (15) + Design Systems (19) | Docs match `ui/Theme.kt` and current screens; no stale v1.6 APK references in current-state sections |
| T-109 | Manual browser and screen-reader pass on website: focus order, 200% zoom, 320 px reflow, muted-text contrast | Accessibility (20) + QA | Written checklist with pass/fail per item and fixes for failures |
| T-110 | Website smoke script: broken internal links, `latest.json` JSON validity, version consistency between `latest.json`, `index.html`, `app/build.gradle.kts` | QA (37) | Script runs under `node --test` and reports the current v1.7/v1.8 mismatch as expected until release |
| T-111 | Restyle `public/admin.*` to match the site's design tokens; keep read-only behavior | Frontend (22) + Design (17) | Admin signs in, loads installs/users; axe-style contrast check passes |
| T-112 | Commit v1.8 work on a branch and open review notes | CTO (03) | Branch exists; working tree clean; CI-ready (only on founder request; do not push) |
| T-113 | Add provider health logging and a simple error budget in the worker (`console.log` provider, latency, failure reason; no PII) | Monitoring (48) + Backend (24) | Logs visible in `wrangler tail`; no tokens or image data logged |

## Backlog - founder brainstorm (accepted 2026-12-29, all NOT STARTED)

Source: `STRATEGY/ROADMAP.md` items 4.1-8.1. All are NOT STARTED; none are built or
tested. Rows marked **founder OK** wait for a founder decision first.

| ID | Task | Owner role | Done when | Status |
| --- | --- | --- | --- | --- |
| T-114 | Earn-while-you-wait timer on the lock screen with one quick mission for 5 points (4.1) | Android (25) + Design (16) | Timer shows; mission appears; unit tests pass | NOT STARTED |
| T-115 | Unlock bundles 1 min = 10 points, 5 min = 45 points (4.2) | CPO (04) + Android (25) | Founder approves the rate; math tests pass; rate text clear | NOT STARTED; founder OK |
| T-116 | Streak freeze bought with points (4.3) | Android (25) + QA (37) | Frozen day keeps streak; points deducted once; tests pass | NOT STARTED |
| T-117 | Morning (08:00) and evening (20:00) missions (4.4) | Android (25) + Reminders | Missions show on time; quiet hours respected | NOT STARTED |
| T-118 | Loki weekly check-in card from real data only (4.5) | Android (25) + Data (BI 09) | Card uses logged numbers only; no invented values | NOT STARTED |
| T-119 | App time report: most-used locked app and minutes earned back (4.6) | Android (25) | Report matches logged usage; no new permissions | NOT STARTED |
| T-120 | Blur and dark photo warning before sending (5.1, part of 3.2) | Android (25) + QA (37) | Unclear photo asks for retake before the AI call | NOT STARTED |
| T-121 | "Trying a backup..." state while the worker fails over (5.2, part of 3.2) | Android (25) + Backend (24) | User sees the message during failover; no new error shown | NOT STARTED |
| T-122 | Plain error text: Photo unclear, AI busy, No connection (5.3, part of 3.2) | Android (25) + Product Docs (15) | Each AI error maps to one of the three messages; fail-closed stays | NOT STARTED |
| T-123 | Interactive try-the-loop demo on the website (6.1) | Frontend (22) + Design (16) | Visitor can tap Lock, Earn, Convert; works with keyboard; no console errors | NOT STARTED |
| T-124 | Earn-back calculator on the website (6.2) | Frontend (22) + CPO (04) | Slider shows real 10 = 1 math; no fake numbers | NOT STARTED |
| T-125 | One-minute install video or GIF of the real app loop (6.3) | Marketing/Design (16) + QA (37) | Real device recording exists; no made-up UI | NOT STARTED; BLOCKED on T-101 |
| T-126 | Honest FAQ: free? what data? what if AI fails? (6.4) | Product Docs (15) | Short plain answers on the site, matched to real behavior | NOT STARTED |
| T-127 | Changelog page tied to `latest.json` (6.5) | Frontend (22) + Release Manager (50) | Page lists versions; matches `latest.json` and `app/build.gradle.kts` | NOT STARTED |
| T-128 | Share a streak card image (7.1) | Android (25) + Design (16) | Founder approves; card shares as an image; no profile or feed | NOT STARTED; founder OK |
| T-129 | Classroom or study group mode with a shared goal (7.2) | CPO (04) + CTO (03) | Founder approves the scope; no rankings or public profiles | NOT STARTED; founder OK |
| T-130 | Read-only worker health page: last good provider, average response time (8.1) | Backend (24) + Monitoring (48) | Page loads; no tokens, image data, or user data shown | NOT STARTED |

## Completed this session

| ID | Task | Owner role | Evidence |
| --- | --- | --- | --- |
| C-001 | Project audit | BI (09) + Tech Research (10) | `INTELLIGENCE/PROJECT_AUDIT.md` |
| C-002 | Market, provider, accessibility research | Independent agents 06/07, 10/32, 20 | `INTELLIGENCE/MARKET_AND_TECH_RESEARCH.md` |
| C-003 | Company book and coordination files | COO (02) | This folder |
| C-004 | Worker provider failover with timeout, skip-missing-key, CORS preflight | Backend (24) + AI Engineer (32) | `workers/groq-proxy/src/index.js`, 12/12 tests pass |
| C-005 | Android JVM unit tests for difficulty and streak rules | QA (37) | `app/src/test/.../BrainRulesTest.kt`, 6/6 tests pass |
| C-006 | Hero stage accessibility: Pause/Play control, 36 px beat targets, arrow keys, polite live message | Frontend (22) + Accessibility (20) | `public/index.html`, `app.js`, `styles.css` |
| C-007 | Security review of worker and config | Security (39) | Notes in `ENGINEERING/TECHNICAL_DEBT.md`, `QUALITY/TEST_REPORT.md` |

## Waiting on founder

| ID | Decision | Why it needs the founder | Default if no answer |
| --- | --- | --- | --- |
| F-01 | Approve or decline the v1.8 release (APK sign + publish, website + `latest.json` update) | Production release and standing "NO RELEASE NO DEPLOY" rule | Work stays local; no release |
| F-02 | Approve or decline deploying the website update (and worker) now | Production change on https://lockitall.web.app and Cloudflare account | Nothing is deployed |
| F-03 | Provide or approve provider API keys and confirm Cloudflare worker access | Sensitive accounts and possible paid tiers | Only the Groq path stays usable, and only if its key exists |
| F-04 | Choose whether to commit the v1.8 work to git (local commit only) | The founder did not ask for a commit; working tree stays uncommitted | Leave uncommitted |
