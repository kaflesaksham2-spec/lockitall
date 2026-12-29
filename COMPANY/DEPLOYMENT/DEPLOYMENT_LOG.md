# Deployment Log

Owner: Deployment Manager (46) + Release Manager (50). No secrets are recorded here.

## Status at end of session 1 (2026-12-29)

| Target | Current live state | This session | Status |
| --- | --- | --- | --- |
| Website (Firebase Hosting, project `lockitall`) | https://lockitall.web.app serves published v1.7 site (from last founder deploy; not re-checked live) | Not deployed | BLOCKED - founder approval (D-007) |
| Release APK | v1.7 published on GitHub Releases; `public/latest.json` = 1.7 (code 8) | No v1.8 APK built/signed/published | BLOCKED - device QA + founder approval |
| Photo-check Worker (`lockitall-photo`) | Last deployed version unknown; repo code now has failover chain | Not deployed | BLOCKED - Cloudflare login, provider secrets, model ids unverified |
| Firestore rules | Unchanged from repo (no rules edit this session) | Not deployed | NOT NEEDED / not deployed |
| `public/latest.json` | v1.7 | Not changed | Kept aligned with published release (D-006) |

**No production system was changed. No data was written or deleted. No paid service was used.**

## What was verified (read-only) before stopping

- `firebase login:list`: CLI is logged in as `kaflesaksham2@gmail.com` (the admin account).
- `.firebaserc`: default project `lockitall`.
- `firebase.json`: hosting public dir `public`, cleanUrls, CSP and security headers,
  no-cache for HTML/CSS/JS, 7-day cache for media. `firestore` rules/indexes paths set.
- Local website served at `127.0.0.1:8123` and checked in the packaged browser (see `QUALITY/TEST_REPORT.md`).
- Worker: `wrangler.toml` has `main`, compatibility date, public vars and model ids;
  `.wrangler` contains only a `tmp` cache, so no deploy record exists locally.
- No `.github/workflows` exists; there is no automated deploy pipeline.

## Why deployment was not run

1. **Standing founder instruction:** "NO RELEASE NO DEPLOY" applies to LockItAll app
   releases. The founder's mission text allows deployment when authorized, but authorizing
   a first production publish is exactly the escalation case in the charter ("production
   changes with significant risk").
2. **Release is not ready:** v1.8 has no device QA, no signed APK, and `latest.json`
   and website text still say v1.7. Deploying the website alone would publish new UI
   (hero pause/play, larger beat targets) while the download remains v1.7 - that part is
   harmless and ready, but it is still a production change.
3. **Worker is missing runtime inputs:** provider keys are Worker secrets not present in
   the repo, Cloudflare auth was not verified, and non-Groq model ids are unverified.

## Runbook when the founder approves

### A. Website hosting (ready now)

```bash
cd C:/Users/nepod/Desktop/PROJECTS/lockitall
# optional pre-check: firebase hosting:channel:deploy preview   (temporary preview URL)
firebase deploy --only hosting
# verify:
#   https://lockitall.web.app/  -> hero Pause button, styles.css?v=8, app.js?v=9
#   browser console has no errors; download button still serves v1.7 APK
```

Expected change: hero stage Pause/Play control, 36 px beat targets, keyboard arrows,
polite beat announcement. No Firestore rules change is included in this deploy.

### B. v1.8 release (after device QA passes)

1. Install on a phone/emulator and walk sign-in -> consent -> profile -> habits ->
   block list -> earn (habit + arcade) -> convert -> shield timer. Record results in
   `QUALITY/TEST_REPORT.md`.
2. Build signed release APK with the existing keystore config (values stay in
   `keystore.properties`, never in logs):
   `./gradlew :app:assembleRelease --console=plain`
3. Verify the APK signature (`apksigner verify`) and copy it to
   `LockItAll-v1.8.apk`; compute SHA-256 and byte size.
4. Update `public/latest.json` (`version: "1.8"`, `versionCode: 9`, new APK URL, sha256,
   sizeBytes, publishedAt, changelog), the website version text, and `README.md`.
5. Create GitHub Release `v1.8` and upload the APK (external publish: founder action).
6. `firebase deploy --only hosting` and check the download and install on a device.
7. Commit and tag the release in git.

### C. Worker deploy (after keys exist)

```bash
cd workers/groq-proxy
wrangler login
wrangler secret put GEMINI_API_KEY      # repeat for GROQ_API_KEY, CEREBRAS_API_KEY, OPENROUTER_API_KEY
wrangler deploy
wrangler tail                           # observe provider, status, latency; no tokens/images in logs
```

Before deploy: open each provider console and set the right vision model id in
`[vars]` (`GEMINI_MODEL`, `GROQ_MODEL`, `CEREBRAS_MODEL`, `OPENROUTER_MODEL`). Leave a
model var empty to skip that provider. Cost check: confirm every enabled provider is on
a free tier the founder accepts; paid tiers need explicit founder approval.

Live test after deploy: send a photo-check request with a real Firebase ID token and a
test photo, expect 200 and `X-LockItAll-Provider`; then check the app's photo task
end-to-end on a phone.

### D. Rollback

- Hosting: `firebase hosting:rollback` (or redeploy the previous commit's `public/`).
- Worker: `wrangler rollback` (Cloudflare keeps recent deployments).
- APK: revert `public/latest.json` to v1.7 and re-deploy hosting; old GitHub release stays.

## Open deployment items

- TD-09 CI workflow; TD-06 model ids; TD-07 logging; TD-16 uptime monitoring and keystore backup check.
- Confirm the Worker's deployed URL and whether `lockitall-photo.<subdomain>.workers.dev`
  matches the `PHOTO_CHECK_URL` value in the founder's `local.properties` (not printed here).
