# LockItAll

Free Android screen-time blocker. Lock chosen apps behind a small arcade. Win or wager "minutes" to unlock them.

- App: **LockItAll** (`com.lockitall.app`), Kotlin, Material 3, dark "arcade cabinet" look (amber accent, Barlow Condensed headings, flat panels).
- Android 8.0+ (minSdk 26), targetSdk 36.
- No internet permission, no accounts, no analytics, no payments in the app. Data stays on the phone (DataStore).
- Website: https://lockitall.web.app (Firebase Hosting, Spark plan). The site has optional accounts and a feedback form (Firebase Auth + Firestore).
- GitHub: https://github.com/kaflesaksham2-spec/lockitall

## Folder map

| Path | What it is |
| --- | --- |
| `app/` | Android app source (Kotlin + Compose + shield overlay XML) |
| `public/` | Website files that Firebase Hosting uploads (`index.html`, `styles.css`, `app.js`, `account.js`, `firebase-config.js`, `fonts/`) |
| `firebase.json`, `.firebaserc` | Firebase config: Hosting, Firestore rules, Auth providers (project `lockitall`) |
| `firestore.rules`, `firestore.indexes.json` | Firestore security rules for the feedback collection |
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
2. **Setup screen**
   - Tap **Open Usage Access settings** -> tap **LockItAll** in the list -> turn on **Permit usage access** -> press Back. Step 1 now shows "Done".
   - Tap **Open Display settings** -> turn on **Allow display over other apps** for LockItAll -> press Back. Step 2 shows "Done".
   - (Optional) Tap **Allow notifications** -> **Allow**.
   - Tap **Continue to block list**.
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

**The v1.0 release is not published yet.** Until it is, the download buttons send visitors to the GitHub releases page with a note. To publish it:

1. Open https://github.com/kaflesaksham2-spec/lockitall/releases and click **Draft a new release**.
2. Click **Choose a tag**, type `v1.0`, click **Create new tag: v1.0 on publish**.
3. Release title: `LockItAll v1.0`.
4. Click **Attach binaries by dropping them here or selecting them** and pick `C:\Users\nepod\Desktop\PROJECTS\lockitall\LockItAll-v1.apk`.
5. Click **Publish release**.

After publishing, the download button on the site works as-is. Nothing else to change. No redeploy needed, but you can run `firebase deploy --only hosting` to refresh the GitHub status check.

---

## Milestone 3 - Website on Firebase Hosting

The site is in `public\`: `index.html`, `styles.css`, `app.js`, `account.js`, `firebase-config.js` and `fonts\` (Barlow Condensed, self-hosted, OFL license). No images, no frameworks, no build step.

The `firebase-config.js` values (API key, app ID) are public web app identifiers. They are safe to commit. Real protection comes from the Auth providers and the Firestore rules.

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

### Accounts and feedback (Firebase)

- Sign-in is for the website only. The app stays offline: no accounts inside the app, no internet permission.
- Providers: Email/Password and Google (enabled through `firebase.json` -> `"auth"`).
- Feedback notes go to the Firestore collection `feedback` (database in `asia-south1`).
- `firestore.rules`: a signed-in user can create a feedback note with the right fields and `createdAt` set to the server time; a user can read and delete only their own notes; everything else is denied.
- The site maps Firebase error codes to plain English messages. It also has "Forgot password" (sends a reset email).
- "Delete account" deletes the user's feedback notes first, then the sign-in account. The confirmation step is in the page.
- Authorized domains for sign-in: `lockitall.web.app`, `lockitall.firebaseapp.com`, `localhost`.

### Free Spark plan notes

- Hosting: 10 GB stored, about 360 MB a day of transfer. The page is light (about 60 KB plus fonts).
- Auth: free for Email/Password and Google sign-in.
- Firestore: free daily reads/writes/deletes are plenty for feedback. No Cloud Functions, so everything runs in the browser on the free plan.
- APK files are not allowed on Firebase Hosting. That is why the download button points to GitHub Releases.

### Feedback email

The page also has a `mailto:kaflesaksham2@gmail.com` link. Change it in `public\index.html` if you want a different address, then deploy again.
