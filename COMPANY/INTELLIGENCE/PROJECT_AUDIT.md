# Project Audit - LockItAll

Audit date: 2026-12-29. Auditor role: Business Intelligence + Technical Research + Code Review.
Everything below was checked against the files in the repository unless marked as inference.

## 1. What the application is

LockItAll is a **free Android screen-time blocker** (`com.lockitall.app`) written in Kotlin
with Jetpack Compose and Material 3. It blocks the apps a user picks, then makes the user
earn screen time:

- **Habits**: real-world tasks (push-ups counted by the front camera, photo-proof tasks
  such as "touch grass" or "make your bed"). Photos are checked by AI through a proxy
  first; on-device ML Kit labels decide only when the AI cannot answer.
- **Arcade**: two skill games and six chance games that pay scrn points.
- **Convert**: 10 scrn points = 1 minute of screen time.
- **Spend**: a timer runs only while a blocked app is on screen; leaving the app pauses it.

It ships with a static marketing and install website on Firebase Hosting
(https://lockitall.web.app), a read-only admin dashboard, and a Cloudflare Worker that
hides the AI provider key.

## 2. What problem it solves

Apps are designed to capture attention. Classic blockers only say "no", which people
override. LockItAll turns earning screen time into a small real-world win, so time on the
phone is paid for with something healthy.

## 3. Intended users

Verified from the app flow (sign-in, date of birth, habits, admin email in rules):

- **Android users (8.0+)** who want to cut down on distracting apps. Students and young
  adults are the likely core, because of the arcade, Loki mascot, and Wrapped recap.
- **The single owner/admin** (`kaflesaksham2@gmail.com`, email verified): read-only view
  of installs and users, plus habit management in rules.
- No ads, no payments, no multi-tenant admin.

## 4. Founder's original vision (from repo evidence)

Sources: `README.md`, `DESIGN.md`, git history (`7c75bf5` -> `202b957`), website copy.

1. A free, private screen-time blocker, not a subscription product.
2. Earn screen time through habits or the arcade; simple visible rate of 10 points = 1 minute.
3. An account inside the app (Google or email/password) with local-first data and sync.
4. A dark "arcade cabinet" identity with Loki the mascot and a 3D-word hero stage.
5. A website that explains the loop, gives the APK download, and has legal pages.
6. Honest release cadence: v1.5 -> v1.6 -> v1.7, each with a signed APK and changelog.

## 5. What exists today (verified)

### Android app (`app/`) - 40 Kotlin files, 35 resource files

| Feature | Files | State |
| --- | --- | --- |
| Sign-in (Google + email/password, Firebase Auth) | `data/AuthRepo.kt`, `ui/SignInScreen.kt` | In code; builds |
| Consent, profile, date of birth, habit picker | `ui/ConsentScreen.kt`, `ProfileSetupScreen.kt`, `HabitPickerScreen.kt` | In code; builds |
| Block list, shield overlay, usage stats | `data/HabitRepo.kt`, `service/ShieldService.kt`, `ui/BlockListScreen.kt` | In code; not device-tested this session |
| Convert scrn points to minutes | `data/MinutesRepo.kt`, `ui/ConvertScreen.kt` | In code; builds |
| Habits, journal, gratitude, Wrapped recap | `ui/HabitsScreen.kt`, `data/UserData.kt`, `data/WrappedRecap.kt`, `ui/WrappedDialog.kt` | In code; builds |
| LockItUp habit brain (XP, levels, missions, badges) | `data/HabitBrain.kt` (new, uncommitted) | Pure rules now unit-tested (6 tests) |
| Photo proof check (AI, then ML Kit fallback) | `data/PhotoCheck.kt` | In code; calls proxy URL from `local.properties` |
| Push-up counter (ML Kit pose detection) | `ui/HabitsScreen.kt` and camera helpers | In code; not device-tested |
| Reminders 08:00-22:00 every 2 h | `service/ReminderBrain.kt`, `ReminderScheduler.kt`, `ReminderReceiver.kt` | In code; builds |
| Home-screen widget | `widget/LockWidget.kt`, `res/layout/lock_widget.xml` | New, uncommitted; not device-tested |
| Read-only admin screen | `ui/AdminScreen.kt`, `data/AdminRepo.kt` | In code; builds |
| Update checker | `data/UpdateChecker.kt` + `public/latest.json` | In code |
| Export and delete local data | `data/UserData.kt` | In code |
| Duolingo-style light theme redesign | `ui/Theme.kt`, `ui/Components.kt`, drawables, `MainActivity.kt` | New, uncommitted; compiles; **not viewed on a device** |

Build facts: `versionCode 9`, `versionName "1.8"`, `minSdk 26`, `targetSdk 36`.
`./gradlew :app:testDebugUnitTest` passed 6/6 tests; `./gradlew :app:assembleDebug`
passed after the redesign (see `QUALITY/TEST_REPORT.md`).

### Website (`public/`) - 20 files in the root folder

- `index.html`, `styles.css`, `app.js`: dark arcade landing page with a 6-beat 3D word
  hero stage (LOCK / EARN / PLAY / CONVERT / SPEND / REPEAT), a 14-beat scroll journey,
  install steps, FAQ, and download logic that reads `latest.json` / GitHub releases.
- `privacy.html`, `terms.html`, `404.html`, fonts, icons, `site.webmanifest`, `og-image.png`.
- `admin.html`, `admin.js`, `admin.css`: separate dark read-only dashboard using Firebase
  compat SDK with email or Google sign-in; checks verified admin email client-side and
  relies on Firestore rules for the real gate.
- `latest.json`: version **1.7** (versionCode 8), APK URL on GitHub Releases v1.7, changelog.
- CSP and security headers (HSTS, nosniff, X-Frame-Options DENY, Referrer-Policy,
  Permissions-Policy) are configured in `firebase.json`.

### Backend and data

- **Cloudflare Worker** `workers/groq-proxy` (name `lockitall-photo`): verifies the Firebase
  ID token through Google `tokeninfo`, rate-limits 20 checks/minute per user, caps body at
  6 MB, allows only Groq Llama 4 Scout/Maverick model ids, forces `temperature 0` and
  `max_tokens <= 120`. Keys are Worker secrets.
  **Before this session it had one provider (Groq). This session added a failover chain
  Gemini -> Groq -> Cerebras -> OpenRouter with 12 s per provider (see Decision D-001).**
- **Firestore** (`firestore.rules`, 229 lines): per-user ownership of `users/{uid}` and its
  subcollections `events`, `writes`, `habitLog`, `wrapped`; shared custom habits and habit
  requests; verified admin read and limited management.
- **Firebase Auth**: email/password and Google sign-in. No other cloud backend.

### Deployment setup

- `.firebaserc` -> project `lockitall`. Firebase CLI is installed and logged in as
  `kaflesaksham2@gmail.com` (checked with `firebase login:list`).
- No CI/CD: `.github/workflows` does not exist. Builds and deploys are manual.
- No release automation: `latest.json`, APK, git tag, and website text are updated by hand.
- The Worker has `wrangler.toml` but `.wrangler` has only a `tmp` cache; no deploy record exists.

## 6. What is incomplete, weak, or missing

| # | Finding | Severity | Evidence |
| --- | --- | --- | --- |
| 1 | Android UI (new light theme, widget, habit brain) never ran on a phone or emulator in this work | High | No `adb`/emulator available; only compile + assemble evidence |
| 2 | Only one instrumented test (`TargetTapTest`); it needs a device and was not run | High | `app/src/androidTest/.../TargetTapTest.kt`; no `app/src/test` before this session |
| 3 | Photo check had a single AI provider (one outage = fallback to loose ML Kit labels) | High | `workers/groq-proxy/src/index.js` before this session; fixed now, not deployed |
| 4 | Version mismatch: app is 1.8 (unreleased), website `latest.json` and copy are 1.7 | Medium | `app/build.gradle.kts`, `public/latest.json` |
| 5 | Docs mismatch: `README.md` still describes v1.6 APKs and the dark arcade app look; `DESIGN.md` describes the dark theme, while the app moved to a light theme (uncommitted) | Medium | `README.md`, `DESIGN.md`, `ui/Theme.kt` |
| 6 | About 60 changed/untracked files sit uncommitted on `main`; no commit for v1.8 work | Medium | `git status --short` |
| 7 | No CI, no automated release pipeline, no lint gate | Medium | `.github/workflows` missing |
| 8 | Hero autoplay loop had no pause control, beat taps were 24 px tall, no keyboard arrows, no screen-reader message on beat pick | Medium | Found by Accessibility research; fixed this session (local only) |
| 9 | Worker provider model ids (Gemini, Cerebras, OpenRouter) and retired Groq model risk are not verified against live accounts | Medium | Research notes; no API keys or network calls to providers |
| 10 | Admin panel uses a different dark visual language than the new light app | Low | `public/admin.css` |
| 11 | No automated test for website (links, JS errors, reduced motion) | Low | No test files in `public/` |
| 12 | Paperclip orchestration server does not start; no model API keys configured | Low for product | `~/.paperclip` onboarding stalled; process stopped |

## 7. What makes the product valuable

- One clear loop: block -> earn -> convert -> spend -> repeat. Most competitors stop at
  blocking or timers.
- Real-world actions verified with the camera, not self-reported timers.
- Simple math (10 points = 1 minute), visible at every step.
- Local-first data with export and delete, no ads, no data selling.
- Low running cost: Firebase Spark + one small Cloudflare Worker.

## 8. What "finished" should look like

- An Android build a first-time user can install, sign in to, pick apps to block, earn
  points with a habit or a game, convert, and see the shield work - with no crashes.
- A website that matches the current release, explains the loop in one screen, is
  keyboard/screen-reader friendly, respects reduced motion, and offers a working download.
- A photo-check proxy that survives one AI provider outage and never leaks its keys.
- Every claim backed by a test or a verified URL.

See `INTELLIGENCE/MARKET_AND_TECH_RESEARCH.md` for the external research, and
`STRATEGY/ROADMAP.md` for what was chosen to build next.
