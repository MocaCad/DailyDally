# DailyDally 98

A Duolingo-style learning path in a Windows 98 skin: 75 short lessons for Python, JavaScript, HTML, CSS, Git and building with AI. It has a Jupyter-style Python notebook that runs inside the app, a mic that turns your spoken explanation into text (even offline), Bro Code videos cued to the right chapter, quizzes that change every time, streaks and XP, an AI planner that works with any AI, draggable windows, wallpapers and a dark mode.

Free, no ads, no account. Your progress stays on your own device.

### [Download for Android (APK, about 60 MB)](https://github.com/MocaCad/DailyDally/releases/latest/download/DailyDally.apk)
### [Open in your browser](https://mocacad.github.io/DailyDally/) (iPhone, iPad, computers, any phone)

Made by Syed Ibraheem, with AI as a pair programmer.

---

## How to install

| Your device | Best way | Works offline |
|---|---|---|
| Android phone or tablet | The app (APK) | Yes, everything including Python and the mic |
| iPhone or iPad | The website, added to your home screen | Yes, after the first visit |
| Computer (Windows, Mac, Chromebook, Linux) | The website, installed from Chrome or Edge | Yes, after the first visit |

### Android phone or tablet

You need Android 6.0 or newer.

1. On your phone or tablet, tap **[Download for Android](https://github.com/MocaCad/DailyDally/releases/latest/download/DailyDally.apk)**. The file is called `DailyDally.apk`.
2. When it finishes, tap the download notification, or open your **Files** app, then **Downloads**, then `DailyDally.apk`.
3. If Android says your browser or Files app can't install apps, tap **Settings**, switch on **Allow from this source**, then press back.
4. Tap **Install**. If Play Protect says the developer is unknown, tap **More details**, then **Install anyway**. DailyDally isn't on the Play Store, so Android hasn't seen it before.
5. Open DailyDally. A short setup asks your name, your study days and any exam break.

**Huawei and Honor (HarmonyOS 2 to 4):** if the install is blocked with a message about apps checked by AppGallery, go to **Settings**, then **System & updates**, then **Pure Mode**, and turn off **Enhanced Protection**. Open the APK again. You can turn Enhanced Protection back on after installing. On HarmonyOS 5 (NEXT), Android apps don't install, so use the website instead.

### iPhone or iPad

1. Open **[mocacad.github.io/DailyDally](https://mocacad.github.io/DailyDally/)** in **Safari**.
2. Tap the **Share** button, then **Add to Home Screen**, then **Add**.
3. Open DailyDally from your home screen. It runs full screen like an app.

### Computer

1. Open **[mocacad.github.io/DailyDally](https://mocacad.github.io/DailyDally/)** in **Chrome** or **Edge**.
2. Click the install icon at the right end of the address bar (or the browser menu, then **Install DailyDally**).
3. It opens in its own window and gets a desktop shortcut.

## Updating

**Android:** download the APK again from the same link and install it over the top. Your progress and projects stay. Every build is signed with the same key, so updates always install over the old app.

**Website:** it updates by itself the next time you open it.

Back up now and then: **Start**, then **Control Panel**, then **Backup**, then **Export progress**. The backup holds your progress and all your projects, and **Import backup** brings them back on any device.

## Permissions and privacy

- **Microphone:** asked the first time you use the "Say it out loud" step. If your device or browser has its own speech service (such as Google's), DailyDally uses that first, and that service may process your voice online. Otherwise DailyDally's built-in speech-to-text runs entirely on your device.
- **No account, no ads, no tracking.** Progress is saved on the device you use.
- **GitHub saving** is optional. Your access token stays on your device and is never put in backups.
- **AI planner:** nothing is sent anywhere until you tap **Send to AI app** or **Copy** and choose which AI to paste it into.

## If something goes wrong

| Problem | Fix |
|---|---|
| "App not installed" | Make sure the download finished, then open it again. If an old copy is already installed and still won't update, export a backup first, uninstall the old copy, install the new one and import the backup. |
| "There was a problem parsing the package" | The download was cut off, or Android is older than 6.0. Download it again. |
| Install button greyed out or nothing happens | Close any screen-dimming or floating-bubble apps, then try again. |
| The mic doesn't type your words | **Control Panel**, then **Microphone**, then **Run mic check**. If it still fails, tap **Copy report** and send it to me. |
| A lesson or Python cell won't load on the website | The first visit needs internet to load Python. After that it works offline. |

Only download DailyDally from this repository's **[Releases](https://github.com/MocaCad/DailyDally/releases)** page or the links above. The APK is built automatically by GitHub Actions from the code you can see here.

---

## For developers

Every push to `main` builds a new APK (`.github/workflows/build-apk.yml`) and republishes the website (`.github/workflows/pages.yml`). Before the APK is built, the workflow checks that the bundled speech-to-text model turns a real recording into the right words, in Node and in Chromium.

- `www/`: the app itself (one HTML file, plus manifest, service worker and icons)
- `native/`: the Android home-screen widgets, the bridge between the app and Android, and the build scripts that bundle Python and speech-to-text
- `www/stt/`: offline speech-to-text for the "Say it out loud" step. The build adds OpenAI's Whisper tiny.en model (MIT licence) running on [transformers.js](https://github.com/huggingface/transformers.js) (Apache 2.0) and ONNX Runtime (MIT)
- `assets/icon.png`: the app icon
- `capacitor.config.json`: wraps the web app as an Android app with Capacitor

The signing key (`native/debug.keystore`) lives in the repo on purpose, so every build installs over the last one. That also means anyone could sign an APK with it, which is why you should only install DailyDally from this repository's Releases.
