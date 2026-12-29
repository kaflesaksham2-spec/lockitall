# Roadmap

Owner: CEO + CPO. The CTO confirms technical cost. Dates are omitted on purpose:
each version ships when its release gate passes, not on a calendar promise.
Status labels: NOT STARTED / IN PROGRESS / BLOCKED / COMPLETED / VERIFIED.

## v1.8 - "Earn it back" (current working version, unreleased)

Theme: light Duolingo-style app, LockItUp habit brain, home-screen widget, reliable AI proof.

| # | Item | Status | Evidence / blocker |
| --- | --- | --- | --- |
| 1.1 | Light theme redesign of the Android app | COMPLETED (build), VERIFIED on device: NOT STARTED | `assembleDebug` passes; no emulator/adb |
| 1.2 | LockItUp habit brain (XP, levels, missions, badges) | COMPLETED | `data/HabitBrain.kt`; unit tests pass |
| 1.3 | Home-screen widget | COMPLETED (build) | `widget/LockWidget.kt`; not device-tested |
| 1.4 | Photo-check proxy failover Gemini -> Groq -> Cerebras -> OpenRouter | COMPLETED (local), deploy: BLOCKED | 12 worker unit tests pass; needs `wrangler deploy` + provider secrets + model ids checked |
| 1.5 | Website hero accessibility: pause/play, larger beat targets, arrow keys, live beat message | COMPLETED (local) | `public/app.js`, `public/index.html`, `public/styles.css`; not yet deployed |
| 1.6 | Run app on a phone/emulator through sign-in -> lock -> earn -> convert -> shield | BLOCKED | No `adb`/emulator on this PC |
| 1.7 | Sign and publish `LockItAll-v1.8.apk`; update `public/latest.json`, README, website copy | BLOCKED | Needs founder release approval (standing "NO RELEASE NO DEPLOY") |
| 1.8 | Deploy website to https://lockitall.web.app | BLOCKED | Needs founder approval; Firebase CLI is logged in and ready |
| 1.9 | Deploy Worker and set provider secrets | BLOCKED | Needs Cloudflare login and provider API keys |
| 1.10 | Commit v1.8 work on a branch and open a review | NOT STARTED | Working tree has ~60+ uncommitted files; committing is routine, but the founder did not ask for a commit. CTO to do it on request |

## v1.9 - "Trust and speed"

| # | Item | Status | Notes |
| --- | --- | --- | --- |
| 2.1 | Android JVM tests for PhotoCheck verdict parsing, HabitBrain analyze, Wrapped schedule, ReminderBrain copy | IN PROGRESS | Streak + difficulty rules tested now (6 tests); move pure parsing into testable functions |
| 2.2 | Worker-wide deadline so 4 slow providers cannot exceed the 35 s client timeout | NOT STARTED | Add ~25 s total budget in `runFailover` |
| 2.3 | Verify each provider's current vision model id in its console; retire dead Groq models | NOT STARTED | Requires API keys |
| 2.4 | Instrumented UI test run on a real device or CI emulator | NOT STARTED | `TargetTapTest` exists and has never run in this work |
| 2.5 | GitHub Actions workflow: Gradle unit tests + assembleDebug + worker node tests on push | NOT STARTED | No `.github/workflows` today |
| 2.6 | Manual browser + screen-reader pass on the website (focus order, 200% zoom, 320 px reflow, contrast of muted text) | NOT STARTED | Research items 1, 3, 10 |
| 2.7 | Refresh `README.md` and `DESIGN.md` for the light app theme and v1.8 flow | NOT STARTED | Docs still describe v1.6/dark theme |
| 2.8 | Restyle admin dashboard to match the site design system and fix focus/contrast issues | NOT STARTED | Keep it read-only |
| 2.9 | Website smoke test script (links, `latest.json` version vs app, no console errors) | NOT STARTED | Small Node script with no new dependencies |

## v2.0 - "Habit coach"

| # | Item | Status | Notes |
| --- | --- | --- | --- |
| 3.1 | Smarter weekly recap from real habit logs (no invented numbers) | NOT STARTED | Uses `UsageInsights.kt`, `WrappedRecap.kt` |
| 3.2 | Friendlier failure states in photo proof (retry, blur warning, "use offline labels") | NOT STARTED | Keep fail-closed rule |
| 3.3 | Optional supporter tip link on the website (only with founder approval, no paid tier yet) | NOT STARTED | Business research option 1 |
| 3.4 | Android home widget themes and one-tap habit logging from widget | NOT STARTED | Depends on device verification first |

## Idea backlog - founder brainstorm (accepted 2026-12-29, all NOT STARTED)

Source: 23 ideas proposed to the founder. The founder said "add all the things", then
"build broo all the things". Session 2 built items 4.1-8.1 locally (see
`OPERATIONS/ACTIVE_TASKS.md`, session 2 table, for evidence and exact limits). Nothing is
deployed, released or device-tested. The founder OK for the bundle rate, share card and
study group is recorded in D-014. Still blocked: install video (T-125, no device) and the
supporter tip link (no real URL). An idea that already exists above is a cross-reference,
not a duplicate.

### App ideas (v2.1+)

| # | Item | Status | Notes |
| --- | --- | --- | --- |
| 4.1 | Earn-while-you-wait: short timer on the lock screen; when it ends, offer one quick mission for 5 points | NOT STARTED | Task T-114 |
| 4.2 | Unlock bundles: "1 minute for 10 points" or "5 minutes for 45 points" | NOT STARTED; needs founder OK | Task T-115. 45 points for 5 minutes is a discount on the 10 = 1 rule. Founder must approve the rate |
| 4.3 | Streak freeze bought with points: keep the streak for one missed day | NOT STARTED | Task T-116. Align with the existing freeze logic in `UserData`; never pay with money |
| 4.4 | Morning and evening missions: one easy mission at 08:00 and one at 20:00 | NOT STARTED | Task T-117. Respect quiet hours (08:00-22:00) |
| 4.5 | Loki's weekly check-in card from real data only | NOT STARTED | Task T-118. No invented numbers; fits 3.1 |
| 4.6 | App time report: most-used locked app and minutes earned back | NOT STARTED | Task T-119. Uses `UsageInsights.kt`; no new permissions |

### Photo proof ideas

| # | Item | Status | Notes |
| --- | --- | --- | --- |
| 5.1 | Blur and dark photo warning: check the photo on the phone before sending | NOT STARTED | Task T-120. Part of 3.2 |
| 5.2 | "Trying a backup..." message while the worker moves to the next provider | NOT STARTED | Task T-121. Part of 3.2; the worker already fails over (1.4) |
| 5.3 | Plain error text: "Photo unclear", "AI busy", "No connection" | NOT STARTED | Task T-122. Part of 3.2; keep the fail-closed rule |

### Website ideas

| # | Item | Status | Notes |
| --- | --- | --- | --- |
| 6.1 | Interactive try-the-loop demo on the page (Lock, Earn, Convert in 15 seconds) | NOT STARTED | Task T-123. Builds on the hero beat stage |
| 6.2 | Earn-back calculator: slider for daily screen time, shows minutes earned back | NOT STARTED | Task T-124. Show the real 10 = 1 math only |
| 6.3 | One-minute install video or GIF of the real app loop | NOT STARTED; BLOCKED | Task T-125. Needs a working device or emulator first (T-101) |
| 6.4 | Honest FAQ: free? what data? what if AI fails? | NOT STARTED | Task T-126. Short, plain answers; no hype |
| 6.5 | Changelog page: one line per version, tied to `latest.json` | NOT STARTED | Task T-127. Helps the release gate check versions agree |

### Growth ideas

| # | Item | Status | Notes |
| --- | --- | --- | --- |
| 7.1 | Share a streak card (points and streak as a small image) | NOT STARTED; needs founder OK | Task T-128. No public profiles, no feed, no rankings |
| 7.2 | Classroom or study group mode with a shared goal | NOT STARTED; needs founder OK | Task T-129. No rankings; the vision excludes social features, so the founder must decide first |

Cross-references (already on the roadmap): widget as the hook (3.4, needs T-101 first),
supporter tip link (3.3, needs founder OK), offline fallback labels wording (3.2).

### Engineering ideas

| # | Item | Status | Notes |
| --- | --- | --- | --- |
| 8.1 | Read-only worker health page: last good provider, average response time | NOT STARTED | Task T-130. No tokens, no image data, no user data |

Cross-references (already on the roadmap): CI on push (2.5 / T-107), worker total time
budget (2.2 / T-106), provider failure logging (T-113).

## Release gate (must all be true before a version is published)

1. `./gradlew :app:testDebugUnitTest :app:assembleDebug` passes.
2. `node --test workers/groq-proxy/test/failover.test.mjs` passes.
3. The app has been walked through the main loop on a real device or emulator.
4. `latest.json`, website version text, APK file name, and git tag agree.
5. QA report exists and lists what was not tested.
6. Founder gives explicit approval to publish/deploy.
