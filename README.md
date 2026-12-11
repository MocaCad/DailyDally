# DailyDally 98

A Duolingo-style learning path in a Windows 98 skin: 75 short lessons for Python, JavaScript, HTML, CSS, Git and building with AI. It has a mic that turns your spoken explanation into text, even offline, Bro Code videos cued to the right chapter, a Jupyter-style Python notebook that runs in the app, quick quizzes that change every time, streaks and XP, an AI planner, a stylus journal, draggable windows, wallpapers and a dark mode.

**Use it in a browser (computers, tablets, phones):** https://mocacad.github.io/DailyDally/

**Android app:** [download the latest APK](https://github.com/MocaCad/DailyDally/releases/latest/download/DailyDally.apk), open it, and allow "install unknown apps" once.

The first time you open it, a short setup asks your name, study days and any exam break. Everything you do stays on your own device.

## Get the Android app
Open **Releases** (right side of this page), download the latest `DailyDally.apk`, and open it on your Android tablet. Allow "install unknown apps" once when asked.

Every push to `main` builds a new APK (`.github/workflows/build-apk.yml`) and republishes the website (`.github/workflows/pages.yml`).

## What's inside
- `www/`: the app itself (one HTML file, plus manifest, service worker and icons)
- `native/`: the Android home-screen widgets (large and small), the bridge that feeds them, and the build scripts that bundle Python and speech-to-text
- `www/stt/`: offline speech-to-text for the "Say it out loud" step. The build adds OpenAI's Whisper tiny.en model (MIT licence) running on [transformers.js](https://github.com/huggingface/transformers.js) (Apache 2.0) and ONNX Runtime (MIT), so the mic works on tablets without Google's speech service
- `assets/icon.png`: the Pix app icon
- `capacitor.config.json`: wraps the web app as an Android app with Capacitor

## Updating
Every build is signed with the same key (`native/debug.keystore`) and gets a higher version number, so a new APK installs over the old one and keeps your progress. This is a personal app, so the key lives in the repo on purpose; only install DailyDally APKs from this repo's Releases.
