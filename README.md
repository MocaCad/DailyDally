# DailyDally

Syed's Duolingo-style path to Python, JavaScript, HTML and CSS: 65 lessons that unlock in order (Unit 1 follows [30 Days of Python](https://github.com/Asabeneh/30-Days-Of-Python)), a More Python page for days 16–30, a study-days pace setting, streaks and XP, a full lesson flow (learn, do, quick check, say it), an exam pause, home-screen widgets, a stylus journal with palm rejection, and an AI planner.

## Get the app
Open **Releases** (right side of this page), download the latest `DailyDally.apk`, and open it on your Android tablet. Allow "install unknown apps" once when asked.

Every push to `main` builds a new APK automatically (see `.github/workflows/build-apk.yml`).

## What's inside
- `www/`: the app itself (one HTML file, plus manifest, service worker and icons)
- `native/`: the Android home-screen widgets (large and small) and the bridge that feeds them
- `assets/icon.png`: the Pix app icon
- `capacitor.config.json`: wraps the web app as an Android app with Capacitor

## Updating
Every build is signed with the same key (`native/debug.keystore`) and gets a higher version number, so a new APK installs over the old one and keeps your progress. This is a personal app, so the key lives in the repo on purpose; only install DailyDally APKs from this repo's Releases.
