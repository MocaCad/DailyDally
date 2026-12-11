"""Copies the widget code into the generated Android project and registers the widgets.
Run by the GitHub Actions build after `npx cap add android`."""
import pathlib, shutil, re

root = pathlib.Path(__file__).resolve().parent
app = root.parent / "android" / "app" / "src" / "main"
java = app / "java" / "com" / "mocacad" / "dailydally"

for f in (root / "java").glob("*.java"):
    shutil.copy(f, java / f.name)
for f in (root / "res").rglob("*.xml"):
    dest = app / "res" / f.relative_to(root / "res")
    dest.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy(f, dest)

manifest = app / "AndroidManifest.xml"
text = manifest.read_text()
receivers = ""
for name, label, res in [("DDWidgetLarge", "DailyDally upcoming", "dd_widget_large"),
                         ("DDWidgetWeek", "DailyDally week", "dd_widget_week"),
                         ("DDWidgetSmall", "DailyDally streak", "dd_widget_small")]:
    receivers += f'''
        <receiver android:name=".{name}" android:exported="false" android:label="{label}">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE" /></intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/{res}" />
        </receiver>'''
# Microphone for the say-it step, and permission to find the tablet's speech-to-text service.
extra = """
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />
    <uses-permission android:name="android.permission.VIBRATE" />
    <queries>
        <intent><action android:name="android.speech.RecognitionService" /></intent>
        <intent><action android:name="android.speech.action.RECOGNIZE_SPEECH" /></intent>
        <package android:name="ru.iiec.pydroid3" />
    </queries>
"""
if "RECORD_AUDIO" not in text:
    text = re.sub(r"(\s*)</manifest>", extra + r"\1</manifest>", text, count=1)
if "DDWidgetLarge" not in text:
    text = re.sub(r"(\s*)</application>", receivers + r"\1</application>", text, count=1)
manifest.write_text(text)
# Every build gets a higher version number, so a new APK installs over the old one.
import os
run = int(os.environ.get("GITHUB_RUN_NUMBER", "1"))
gradle = root.parent / "android" / "app" / "build.gradle"
g = gradle.read_text()
g = re.sub(r"versionCode \d+", f"versionCode {run}", g)
g = re.sub(r'versionName "[^"]*"', f'versionName "1.{run}"', g)
# Sign with the repo's fixed key, wherever Gradle would otherwise look for one.
if "dailydally-signing" not in g:
    g += """
// dailydally-signing: same key for every build so updates install over the old app
android {
    signingConfigs {
        debug {
            storeFile file("${rootDir}/../native/debug.keystore")
            storePassword "android"
            keyAlias "androiddebugkey"
            keyPassword "android"
        }
    }
}
"""
gradle.write_text(g)
print("Widgets installed, version", run)
