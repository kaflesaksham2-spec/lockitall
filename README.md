# LockItAll

Free Android screen-time blocker. Lock chosen apps, then earn scrn points with real-world habit tasks (push-ups, touch grass, make your bed and more) or in a small arcade. Convert scrn points to screen time in the Convert tab: 10 scrn points = 1 minute in a blocked app.

- App: **LockItAll** (`com.lockitall.app`), Kotlin, Material 3, dark "arcade cabinet" look (amber accent, Barlow Condensed headings, flat panels).
- Android 8.0+ (minSdk 26), targetSdk 36.
- An account is required and lives inside the app: Google or any personal email + password (Firebase Authentication). scrn points, screen time, block list, 13+ setting, goals and daily task progress sync to the user's own Firestore record. The app header shows the sync state. No ads and no payments at this time.
- Balance is held in scrn points (`MinutesRepo.tokens`) and screen time minutes (`MinutesRepo.screenMinutes`). Convert scrn points to screen time: 10 scrn points = 1 minute. Push-ups check a straight body line and count proper reps. Photo tasks run two checks: on-device ML Kit labels and a Groq API check (`data/PhotoCheck.kt`).
- Website: https://lockitall.web.app (Firebase Hosting, Spark plan). The site has no accounts.
- GitHub: https://github.com/kaflesaksham2-spec/lockitall

## Folder map

| Path | What it is |
| --- | --- |
| `app/` | Android app source (Kotlin + Compose + shield overlay XML) |
| `public/` | Website files that Firebase Hosting uploads (`index.html`, `styles.css`, `app.js`, `privacy.html`, `terms.html`, `fonts/`) |
| `firebase.json`, `.firebaserc` | Firebase config: Hosting (clean URLs, cache headers), Firestore rules, Auth providers (project `lockitall`) |
| `firestore.rules`, `firestore.indexes.json` | Firestore rules for `users/{uid}` (each user's own scrn points and block list) |
| `app/google-services.json` | Firebase config for the Android app (package `com.lockitall.app`). Not in git. Get it again with `firebase apps:sdkconfig android 1:537534140568:android:0eec675674ab4bf9f040ed -o app/google-services.json` |
| `lockitall-release.jks` | Release signing keystore - **keep private, back it up** (not in git) |
| `keystore.properties` | Passwords for the keystore - **keep private** (not in git) |
| `LockItAll-v1.4.apk` | Signed release APK (upload this to GitHub Releases; not in git) |
| `LockItAll-v1.4-debug.apk` | Debug APK for USB install (not in git) |

Never commit `keystore.properties`, `*.jks`, `local.properties`, `.firebase/`, `app/google-services.json` or APK files. They are listed in `.gitignore`.

---

## Milestone 1 - Run the app on your phone over USB

### A. On the phone (one time)

1. Open **Settings** -> **About phone**.
2. Tap **Build number** 7 times. Type your PIN if asked. A toast says "You are now a developer".
3. Go back and open **Settings** -> **System** -> **Developer options** (on some phones: **Settings** -> **Developer options**).
4. Turn on **USB debugging**.
5. Connect the phone to the PC with the USB cable.
6. A popup on the phone says "Allow USB debugging?". Tap **Allow**. (Tick "Always allow from this computer".)
7. If the popup does not show: pull down the notification bar on the phone, tap the USB notification, and choose **File transfer** instead of "Charging only".

### B. On the PC (Command Prompt or PowerShell)

The SDK was installed to `C:\Users\nepod\AppData\Local\Android\Sdk`, so adb is here:

```bat
cd C:\Users\nepod\Desktop\PROJECTS\lockitall
set PATH=C:\Users\nepod\AppData\Local\Android\Sdk\platform-tools;%PATH%
adb devices
adb install -r LockItAll-v1.4-debug.apk
```

`adb devices` must list your phone with the word `device`. If it says `unauthorized`, check the phone screen and tap **Allow**.

### C. Rebuild the debug APK yourself (optional)

```bat
cd C:\Users\nepod\Desktop\PROJECTS\lockitall
gradlew.bat assembleDebug
```

Or open the folder in Android Studio and press the green Run button. The debug APK appears at `app\build\outputs\apk\debug\app-debug.apk` (copy it over `LockItAll-v1.4-debug.apk` if you want).

Optional: with a phone connected by USB (or an emulator running), `gradlew.bat connectedDebugAndroidTest` runs a small test that checks Target Tap (win = +1 minute, timeout = no change).

### D. What to tap on the phone

1. Open **LockItAll** from the app drawer.
2. **Sign in** (required)
   - Shield artwork sits at the top. Two buttons sit low on the screen: **Continue with Google** and **Continue with email**.
   - Email uses one form for both sign-in and sign-up, with any personal email address. Enter the email and a password of 8 or more characters. A new email creates the account. An existing email signs in. "Forgot password?" sends a reset link to that email.
   - The button used last time shows a small **Last used** badge.
   - Privacy Policy and Terms links are at the bottom of the screen.
3. **Setup screen**
   - Tap **Open Usage Access settings** -> tap **LockItAll** in the list -> turn on **Permit usage access** -> press Back. Step 1 now shows "Done".
   - Tap **Open Display settings** -> turn on **Allow display over other apps** for LockItAll -> press Back. Step 2 shows "Done".
   - (Optional) Tap **Allow notifications** -> **Allow**.
   - Tap **Continue to block list**.
   - At the bottom of the Setup screen you can see your email, **Sign out**, and **Delete account** (removes the synced record and the sign-in account).
3. **Block list**
   - You see your installed apps with icons and names. System background apps are hidden.
   - Turn on the switch next to one app you want to block (for example a browser or a game). It saves automatically.
   - Settings, the phone dialer, emergency screens and launchers are not in the list and are never blocked.
4. **Habits tab** (bottom bar -> Habits). Most tasks pay once a day; push-ups and steps pay as you go. Pick your own goal for push-ups and steps. The top bar shows scrn points and screen time minutes.
   - **Push-ups**: allow the camera. Set the phone so your whole body is in view. The front camera checks a straight body line (shoulder-hip-leg angle 160° or more, knees if feet are cut off) and counts proper reps with smoothing and hysteresis so one bad frame does not reset the rep. If the camera misses one, use **+1 rep** (or **−1**) by hand. `r` reps = `10 x r` scrn points. Finish to claim.
   - **Touch grass**, **Make your bed**, **Clean your room**: allow the camera, take a photo. The app shows the phone check (ML Kit labels) and the AI check (Groq). The AI check uses a strict prompt and its verdict decides when you are online; the phone labels are the offline fallback only. Pass -> scrn points is paid. The photo is deleted after the check.
   - **Daily steps**: allow the activity permission. Pick a step goal. Every 1,000 steps pays 10 scrn points up to your goal. Tap **Claim**. Needs a step sensor.
   - **Reading** (5 min), **Deep breathing** (2 min): start the timer and wait. Leaving the task cancels it.
   - **Journaling** (120 characters), **Gratitude** (3 lines): type, then claim. The words are never saved.
5. **Arcade tab** (bottom bar -> Arcade)
   - **Minigames**: Target Tap. Tap 12 smaller targets in 9 seconds. Win -> +10 scrn points (1 minute).
   - **Skill**: Stop the Bar. Win 3 of 4 tries; the zone shrinks and the bar speeds up. Win -> +10 scrn points (1 minute).
   - **Chance**: turn on **I am 13 or older** to see the games. Each game has its own tab: Blackjack, Mines, Dice, Crash, Double or Nothing and High Stakes. All chance games use only virtual scrn points, never money. Wager any amount from 1 scrn point up to your whole balance (type it, use −/+, or tap 1, 10, 50, 100 or MAX).
     - **Blackjack**: beat the dealer without going over 21. Dealer stands on 17. Blackjack pays 3:2, a normal win pays 1:1, and a push returns the wager.
     - **Mines**: five mines hide in a 5x5 grid. Reveal up to 10 safe tiles to raise the multiplier from 1.20x to 17.00x, then cash out before hitting a mine.
     - **Dice**: roll two pip dice shown on screen. Under 7 or Over 7 pays 2.30x; Seven pays 5.76x (payout includes the wager).
     - **Crash**: a plane climbs a curved trail while the multiplier rises from 1.00x. Tap Cash out before the plane flies away to keep wager times multiplier. If it flies away first, the wager is lost.
     - **Double or Nothing**: wager any amount from 1 scrn point up to your balance (45% win chance). Win -> +wager scrn points. Lose -> -wager scrn points.
     - **High Stakes Mode**: wager the whole balance. Confirm the warning "You can lose all your scrn points." Win -> balance doubles. Lose -> 0 scrn points.
6. **Convert tab** (bottom bar -> Convert)
   - Convert scrn points into screen time: 10 scrn points = 1 minute. Pick 1, 5, 10, 15 or 30 minutes and tap Convert.
   - The shield spends screen time only while a blocked app is open.
7. **Test the shield**
   - Earn scrn points (one push-up, or one Target Tap win), then convert them to screen time in the Convert tab.
   - Go to the home screen (Home button). The timer is paused.
   - Open the blocked app. It opens normally and a small amber pill in the top-right shows "X min left". It counts down by 1 each minute while this app is in front.
   - Press Home: the pill disappears and the countdown pauses. Open a non-blocked app: same, paused.
   - To see the shield quickly, convert 1 minute of screen time, open the blocked app, and wait 1 minute (or use all your screen time). When screen time is 0 and a blocked app is in front, the full-screen shield appears: LockItAll logo, "You are out of screen time", the scrn points balance, **Habits: earn scrn points**, **Convert scrn points to screen time**.
   - Tap **Habits: earn scrn points**: LockItAll opens on the Habits tab. Earn scrn points, then convert them in the Convert tab: the shield closes. Go back to the blocked app and it opens with the timer pill ("1 min left").
   - The shield has a "Chance games (13+)" button only when the balance is at least 1 scrn point.
   - Escape hatches: press Home, open Settings, turn off "Display over other apps" for LockItAll, or uninstall it. LockItAll stops and never blocks Settings, the dialer or emergency screens.

---

## Milestone 2 - Signed release APK and GitHub Release

### Keystore (never lose these)

- File: `C:\Users\nepod\Desktop\PROJECTS\lockitall\lockitall-release.jks`
- Key alias: `lockitall`
- Store password and key password: stored in `keystore.properties` in the project folder (not in git).

**Back it up now.** Copy `lockitall-release.jks` and `keystore.properties` to a USB stick, a password manager, or a private cloud folder that is NOT a public GitHub repo.

**Why you must never lose them:**
- Android only installs an update if it is signed with the same key. If you lose the keystore or password, you can never update LockItAll for people who installed it. They would have to uninstall and lose their minutes and block list.
- If someone else gets the keystore and password, they can sign fake "LockItAll" updates. Keep both secret.

### Build the release APK again

```bat
cd C:\Users\nepod\Desktop\PROJECTS\lockitall
gradlew.bat assembleRelease
copy app\build\outputs\apk\release\app-release.apk LockItAll-v1.4.apk
```

The signed file is `LockItAll-v1.4.apk` in the project folder (versionCode 5, versionName "1.4"). Photo checks call the Cloudflare Worker proxy in `workers/groq-proxy` (URL from `PHOTO_CHECK_URL` in `local.properties`). The app sends the signed-in user's Firebase ID token. The Worker verifies the token, rate-limits each user, and forwards the request to Groq with `GROQ_API_KEY` stored as a Worker secret. Without a URL or sign-in, the AI check is skipped and only the on-phone check runs. `local.properties` is not committed.

### Put the APK on GitHub Releases

Firebase Hosting refuses `.apk` files, so the APK lives on GitHub. The repo already exists: https://github.com/kaflesaksham2-spec/lockitall. The website's download buttons point to the release asset `LockItAll-v1.4.apk` on tag `v1.4` (set in `public/app.js`).

**The v1.4 release is published.** https://github.com/kaflesaksham2-spec/lockitall/releases/tag/v1.4 has the asset `LockItAll-v1.4.apk` (80,522,221 bytes, SHA-256 `1f4965f824360f621227b305441b28d988fb9d6a9b0f66f83a406fe0b6e956f9`). The site's download buttons point to it directly, and the check in `public/app.js` finds the release, so the buttons keep the direct link.

To ship a new build, raise `versionCode` and `versionName` in `app/build.gradle.kts`, raise `tag` and `apkName` in `public/app.js` and the `data-apk` links in `public/index.html`, update `public/latest.json`, build the APK, publish a release with that tag, and upload the APK to it. Then redeploy hosting with `firebase deploy --only hosting` and deploy rules with `firebase deploy --only firestore:rules` if rules changed.

---

## Milestone 3 - Website on Firebase Hosting

The site is in `public\`: `index.html`, `styles.css`, `app.js`, `privacy.html`, `terms.html` and `fonts\` (Barlow Condensed, self-hosted, OFL license). No images, no frameworks, no build step. The website has no accounts. Sign-in happens only inside the app. Hosting uses clean URLs, so `/privacy` and `/terms` serve the two policy pages.

### First time on a new PC

```bat
npm install -g firebase-tools
firebase login
cd C:\Users\nepod\Desktop\PROJECTS\lockitall
```

`firebase login` opens the browser. Sign in with the Google account that owns the `lockitall` project.

### Deploy

```bat
cd C:\Users\nepod\Desktop\PROJECTS\lockitall
firebase deploy --only hosting
```

If you change the feedback rules, deploy them too:

```bat
firebase deploy --only firestore
```

If you change sign-in providers in `firebase.json`, deploy them too:

```bat
firebase deploy --only auth
```

Deploy the three areas in separate commands if one command times out. Live URL: https://lockitall.web.app

### Accounts and sync (Firebase)

- Sign-in is inside the app only. Providers: Email/Password (any personal email address) and Google, enabled through `firebase.json` -> `"auth"`. The website has no accounts.
- Android app in Firebase: **LockItAll**, package `com.lockitall.app`, app id `1:537534140568:android:0eec675674ab4bf9f040ed`. The release and debug SHA-1 and SHA-256 keys are registered on that app, so Google sign-in works with both APKs.
- `app/google-services.json` is the config for that app and is not committed. Keep the copy in the project folder.
- Each user's synced data is stored in Firestore at `users/{uid}` in the `(default)` database (`asia-south1`): `tokens`, `screenMinutes`, `blockedApps`, `age13`, `pushupGoal`, `stepsGoal`, `habitDays` (habit id -> last paid date) and `updatedAt`.
- `firestore.rules`: only the signed-in owner can read, create, update or delete their own record. Writes may hold only the fields above, with type and size checks (`tokens` 0 to 1000000, `blockedApps` list of up to 300, `habitDays` map of up to 20 entries, `updatedAt` server time). The newer fields are optional so older app versions can still write their core record. Everything else is denied. Old records with `minutes` are read once and moved to `tokens` (1 minute = 10 scrn points).
- On sign-in the app reads the user's record and applies it to the phone (offline: it retries quietly every 8 seconds). After that every change to synced data is pushed within about half a second. The header shows `SYNCED TO ACCOUNT`, `SYNCING…`, or `OFFLINE · WILL SYNC`; Setup shows the same state. The journal words and raw step count stay on the phone only.
- Photo check: Cloudflare Worker `lockitall-photo` (`https://lockitall-photo.lockitall.workers.dev`) verifies the Firebase ID token, rate-limits each user to 20 checks a minute, and then calls `Groq API` (`api.groq.com/openai/v1`, model `meta-llama/llama-4-scout-17b-16e-instruct` with `meta-llama/llama-4-maverick-17b-128e-instruct` as fallback) with `GROQ_API_KEY` as a Worker secret. The key is not in the app. To rotate it: `npx wrangler secret put GROQ_API_KEY --config workers/groq-proxy/wrangler.toml`. The privacy page and Terms say that proof photos go through the proxy to Groq's API.
- The sign-in screen maps Firebase error codes to plain messages. One email form handles sign-in and sign-up. "Forgot password?" sends a reset email.
- Sign out clears the account data from the phone (scrn points, screen time, block list, 13+ setting, goals, daily task progress) and stops the shield. Delete account removes the synced record and the sign-in account.
- Phone OTP (SMS) is not used: since September 2024 Google requires a linked Cloud Billing account (Blaze, paid) for Firebase phone sign-in, and Spark cannot send SMS.

### Free Spark plan notes

- Hosting: 10 GB stored, about 360 MB a day of transfer. The page is light (about 60 KB plus fonts).
- Auth: free for Email/Password and Google sign-in.
- Firestore: free daily reads/writes/deletes are plenty for one small record per user. No Cloud Functions are needed.
- Ads: none at this time.
- Groq API: free tier, no billing. If the free quota runs out, photo tasks fall back to the on-phone check.
- Photo-check proxy: Cloudflare Workers free plan (100,000 requests a day). If it is down, photo tasks fall back to the on-phone check.
- APK files are not allowed on Firebase Hosting. That is why the download button points to GitHub Releases.

### Contact email

The Privacy Policy and Terms pages show `kaflesaksham2@gmail.com` for questions and deletion requests. Change it in `public\privacy.html` and `public\terms.html`, then deploy again.
