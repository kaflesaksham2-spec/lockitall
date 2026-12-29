# Architecture

Owner: CTO (03). Last verified against the tree: 2026-12-29.

## System overview

```
+------------------------------+        +-------------------------------+
|  Android app (Kotlin/Compose)|        |  Website (static, Firebase)   |
|  app/                        |        |  public/                      |
|  - auth, habits, arcade      |        |  - index + privacy + terms    |
|  - shield overlay + timer    |        |  - admin read-only dashboard  |
|  - widget, reminders         |        |  - latest.json release info   |
+--------------+---------------+        +---------------+---------------+
               |                                        |
   local-first | DataStore + queue                      | Firestore SDK (admin)
               v                                        v
+------------------------------+        +-------------------------------+
|  Firebase Auth + Firestore   |<-------+  Firestore rules (229 lines)  |
|  users/{uid}/events|writes   |        |  admin read, per-user own data |
|  habitLog|wrapped             |        +-------------------------------+
+--------------+---------------+
               | ID token (Bearer, per photo check)
               v
+--------------------------------------------------------------+
|  Cloudflare Worker "lockitall-photo" (workers/groq-proxy)    |
|  tokeninfo check -> rate limit 20/min -> body<=6MB -> allow  |
|  -> failover: Gemini -> Groq -> Cerebras -> OpenRouter       |
|     (12 s each, skip missing key, OpenAI-shaped reply)       |
+------------------------------+-------------------------------+
                               |
                               v
              AI providers (keys are Worker secrets)

Offline path in the app: if the proxy cannot answer, ML Kit image labels
decide photo proof on the device (fail-closed: no matching label = FAIL).
```

## Android app (`app/`)

- **Language/UI:** Kotlin, Jetpack Compose, Material 3, single-activity
  (`MainActivity` -> `LockItAllApp`).
- **State and storage:** DataStore Preferences (`Prefs.kt`) for settings and flags;
  `UserData.kt` for local-first records with an offline write queue flushed to Firestore;
  `MinutesRepo` holds scrn points (`tokens`) and screen minutes.
- **Rate rule:** 10 scrn points = 1 minute. `ConvertScreen` turns points into minutes.
- **Shield:** `ShieldService` draws an overlay over blocked apps; the timer runs only
  while a blocked app is in front (`Service` + usage access). Settings and dialer are
  never blocked.
- **Earning:** habits (`HabitsScreen`), photo proof (`PhotoCheck`), push-up pose counter
  (ML Kit pose detection), arcade (`ArcadeScreen`, `ChanceGames`, `TargetTapGame`).
- **Habit brain:** `HabitBrain.kt` is a pure rule engine over local facts: XP = logs*15 +
  doneDays*5 + writes*10, 100 XP per level, difficulty GENTLE / STEADY / CHALLENGING,
  missions (with a 14-day "Not for me" hide), weekly quest, badges, insight.
- **Reminders and widget:** `ReminderScheduler` / `ReminderReceiver` / `ReminderBrain`
  (08:00-22:00 every 2 h, gentle copy); `LockWidget` home-screen widget.
- **UI kit:** `ui/Theme.kt` defines the light tokens (Ink #FFFFFF-family surfaces,
  Amber #58CC02 green buttons, Blue #1CB0F6 active tab, Flame #FF9600 streak,
  Vermilion #FF4B4B danger, 2 dp borders, 16 dp corners). `Components.kt` has
  `ChunkyButton`, `DuoCard`, `ProgressPill`, `BalanceChip`, `Tag`, `ResultPanel`.
  (Uncommitted v1.8 work, compiles, not yet seen on a device.)

## Website (`public/`)

- Pure static files, no build step, deployed by Firebase Hosting (`firebase.json`:
  cleanUrls, CSP, HSTS, no-cache for HTML/CSS/JS, 7-day cache for media/fonts).
- `app.js` runs three progressive blocks: hero 3D beat stage (with pause/play,
  arrow keys, polite live message), the 14-beat scroll-scrubbed journey, and
  reveal animations. Reduced-motion users get static content.
- Release info: `latest.json` (currently 1.7 / code 8); download button prefers the
  latest GitHub Release and falls back to `latest.json`.
- Admin (`admin.html/js/css`): Firebase compat SDK, email or Google sign-in; checks
  verified admin email in the client; the real gate is in `firestore.rules`.

## Photo-check proxy (`workers/groq-proxy`)

- Cloudflare Worker, `main = src/index.js`, vars `FIREBASE_PROJECT_ID`,
  `FIREBASE_PROJECT_NUMBER`, `GEMINI_MODEL`, `GROQ_MODEL`, `CEREBRAS_MODEL`,
  `OPENROUTER_MODEL`.
- Secrets (never in repo): `GEMINI_API_KEY`, `GROQ_API_KEY`, `CEREBRAS_API_KEY`,
  `OPENROUTER_API_KEY`.
- Contract: `POST /` with `Authorization: Bearer <Firebase ID token>` and OpenAI
  chat-completions body (`model` in allowlist, `messages` with `image_url` data URL and
  text part). Reply: OpenAI chat-completions JSON, plus `X-LockItAll-Provider` header.
- Guard rails: `tokeninfo` audience + expiry check, 20 requests/min per uid in memory,
  6 MB body cap, `temperature 0`, `max_tokens <= 120`, no streaming.
- Failover: `runFailover()` tries providers in order; skips missing keys; throws on
  non-2xx, empty reply, or 12 s timeout; returns 502 with per-provider reasons when all fail.
- Gemini adapter: builds `contents[].parts[]` with `inline_data`, normalizes text parts
  to `choices[0].message.content`.

## Data model (Firestore)

- `users/{uid}` - profile, tokens, goals, block list, monthly habits, settings.
- `users/{uid}/events`, `/writes`, `/habitLog`, `/wrapped` - synced records.
- `installs/{id}` - device/app info for admin overview.
- Shared custom habits and habit requests (admin-managed).
- Rules: each user owns their record; verified admin can read all and manage shared
  habits/requests. No public reads of user data.

## External services and cost

| Service | Used for | Plan / cost |
| --- | --- | --- |
| Firebase Auth, Firestore, Hosting | accounts, sync, website | Spark (free) per README |
| GitHub Releases | APK hosting | free |
| Cloudflare Workers | photo-check proxy | free tier assumed; not verified this session |
| Groq / Gemini / Cerebras / OpenRouter | vision photo checks | free tiers assumed; limits not verified; any paid tier needs founder approval |

## Known architecture limits

- 12 s per provider x 4 = up to 48 s, above the app's 35 s read timeout (follow-up T-106).
- Rate limit is per Worker isolate in memory, not global (acceptable at current scale).
- No CI, no staging environment, no uptime monitoring.
- `tokeninfo` is called on every photo check; a cached JWKS check would be faster later.
