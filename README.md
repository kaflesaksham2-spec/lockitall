# LockItAll

Free Android screen-time blocker. Lock chosen apps behind a small arcade. Win or wager "minutes" to unlock them.

- App: **LockItAll** (`com.lockitall.app`), Kotlin, Material 3, dark "arcade cabinet" look (amber accent, Barlow Condensed headings, flat panels).
- Android 8.0+ (minSdk 26), targetSdk 36.
- An account is required and lives inside the app: Google or any personal email + password (Firebase Authentication). Minutes and the block list sync to the user's own Firestore record. No ads and no payments at this time.
- Website: https://lockitall.web.app (Firebase Hosting, Spark plan). The site has no accounts.
- GitHub: https://github.com/kaflesaksham2-spec/lockitall

## Folder map

| Path | What it is |
| --- | --- |
| `app/` | Android app source (Kotlin + Compose + shield overlay XML) |
| `public/` | Website files that Firebase Hosting uploads (`index.html`, `styles.css`, `app.js`, `privacy.html`, `terms.html`, `fonts/`) |
| `firebase.json`, `.firebaserc` | Firebase config: Hosting (clean URLs, cache headers), Firestore rules, Auth providers (project `lockitall`) |
| `firestore.rules`, `firestore.indexes.json` | Firestore rules for `users/{uid}` (each user's own minutes and block list) |
| `app/google-services.json` | Firebase config for the Android app (package `com.lockitall.app`). Not in git. Get it again with `firebase apps:sdkconfig android 1:537534140568:android:0eec675674ab4bf9f040ed -o app/google-services.json` |
| `lockitall-release.jks` | Release signing keystore - **keep private, back it up** (not in git) |
| `keystore.properties` | Passwords for the keystore - **keep private** (not in git) |
| `LockItAll-v1.apk` | Signed release APK (upload this to GitHub Releases; not in git) |
| `LockItAll-v1-debug.apk` | Debug APK for USB install (not in git) |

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
adb install -r LockItAll-v1-debug.apk
```

`adb devices` must list your phone with the word `device`. If it says `unauthorized`, check the phone screen and tap **Allow**.

### C. Rebuild the debug APK yourself (optional)

```bat
cd C:\Users\nepod\Desktop\PROJECTS\lockitall
gradlew.bat assembleDebug
```

Or open the folder in Android Studio and press the green Run button. The debug APK appears at `app\build\outputs\apk\debug\app-debug.apk` (copy it over `LockItAll-v1-debug.apk` if you want).

Optional: with a phone connected by USB (or an emulator running), `gradlew.bat connectedDebugAndroidTest` runs a small test that checks Target Tap (win = +10 minutes, timeout = no change).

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
4. **Arcade tab** (bottom bar -> Arcade)
   - Top bar shows the balance: **0 MINS** at the start.
   - **Minigames**: tap **Start**, tap 10 targets in 10 seconds. Win -> balance goes up by 10. "Play again" restarts at once.
   - **Skill**: tap **Start**, tap **STOP!** when the bar is inside the green zone. Win 2 of 3 tries. The green zone shrinks each try. Win -> +15 minutes.
   - **Chance**: read the "Just for fun" note. Turn on **I am 13 or older** to see the games.
     - **Double or Nothing**: pick 5 or 10 minutes (45% win chance), tap **Play**. Win -> balance + wager. Lose -> balance - wager.
     - **High Stakes Mode**: tap **Start High Stakes**, read the warning "You can lose all your minutes.", confirm or cancel. Win -> balance doubles. Lose -> balance goes to 0.
5. **Test the shield**
   - Earn some minutes first (for example win Target Tap twice -> 20 minutes).
   - Go to the home screen (Home button). The timer is paused.
   - Open the blocked app. It opens normally and a small amber pill in the top-right shows "20 min left". It counts down by 1 each minute while this app is in front.
   - Press Home: the pill disappears and the countdown pauses. Open a non-blocked app: same, paused.
   - To see the shield quickly, earn exactly 10 minutes (one Target Tap win), then wager them in Double or Nothing until the balance is 0, or just wait until the minutes run out while the blocked app is open. When the balance hits 0 and a blocked app is in front, the full-screen shield appears: LockItAll logo, "You are out of minutes", the balance chip, **Play Arcade (+10)**, **Skill Challenge (+15)**.
   - Tap **Play Arcade (+10)**: LockItAll opens on the arcade. Win Target Tap: the shield closes. Go back to the blocked app and it opens with the timer pill ("10 min left").
   - The shield has a "Double or Nothing" button only when the balance is above 0. In normal use the shield appears at 0 minutes, so that button is hidden. It is wired and shows whenever the shield is drawn with a balance above 0.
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
copy app\build\outputs\apk\release\app-release.apk LockItAll-v1.apk
```

The signed file is `LockItAll-v1.apk` in the project folder (versionCode 1, versionName "1.0").

### Put the APK on GitHub Releases

Firebase Hosting refuses `.apk` files, so the APK lives on GitHub. The repo already exists: https://github.com/kaflesaksham2-spec/lockitall. The website's download buttons already point to the release asset `LockItAll-v1.apk` on tag `v1.0` (set in `public/app.js`).

**The v1.0 release is published.** https://github.com/kaflesaksham2-spec/lockitall/releases/tag/v1.0 has the asset `LockItAll-v1.apk` (13,778,145 bytes). The site's download buttons point to it directly, and the check in `public/app.js` finds the release, so the buttons keep the direct link.

To ship a new build, either replace the asset on the `v1.0` release, or raise `tag` in `public/app.js` (and the `data-apk` links in `public/index.html`) to a new tag, build the APK, publish a release with that tag, and upload `LockItAll-v1.apk` to it. Then redeploy hosting with `firebase deploy --only hosting`.

There is also an older release tagged `v1` with a pre-account APK. It is not linked from the site. Delete it when you no longer need it: https://github.com/kaflesaksham2-spec/lockitall/releases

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
- Each user's minutes and block list are stored in Firestore at `users/{uid}` in the `(default)` database (`asia-south1`).
- `firestore.rules`: only the signed-in owner can read, create, update or delete their own record. Writes must hold only `minutes` (int, 0 to 100000), `blockedApps` (list of up to 300 strings) and `updatedAt` (must be the server time). Everything else is denied.
- On sign-in the app reads the user's record and applies it to the phone. After that, changes to minutes or the block list are written back.
- The sign-in screen maps Firebase error codes to plain messages. One email form handles sign-in and sign-up. "Forgot password?" sends a reset email.
- Sign out clears the minutes and block list from the phone and stops the shield. Delete account removes the synced record and the sign-in account.
- Phone OTP (SMS) is not used: since September 2024 Google requires a linked Cloud Billing account (Blaze, paid) for Firebase phone sign-in, and Spark cannot send SMS.

### Free Spark plan notes

- Hosting: 10 GB stored, about 360 MB a day of transfer. The page is light (about 60 KB plus fonts).
- Auth: free for Email/Password and Google sign-in.
- Firestore: free daily reads/writes/deletes are plenty for one small record per user. No Cloud Functions are needed.
- Ads: none at this time.
- APK files are not allowed on Firebase Hosting. That is why the download button points to GitHub Releases.

### Contact email

The Privacy Policy and Terms pages show `kaflesaksham2@gmail.com` for questions and deletion requests. Change it in `public\privacy.html` and `public\terms.html`, then deploy again.
