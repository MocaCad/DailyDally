package com.mocacad.dailydally;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.pm.ResolveInfo;
import android.speech.RecognitionService;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;
import androidx.core.content.FileProvider;
import androidx.core.view.WindowInsetsControllerCompat;
import android.view.Window;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** Links the web app with the widgets, the clipboard and Android's share menu. */
@CapacitorPlugin(name = "WidgetBridge", permissions = { @Permission(alias = "microphone", strings = { Manifest.permission.RECORD_AUDIO }) })
public class WidgetBridge extends Plugin {
    /** Set when the widget's play button opened the app; the web app reads it once. */
    static volatile boolean pendingStart = false;

    @PluginMethod
    public void update(PluginCall call) {
        String data = call.getString("data", "{}");
        Context ctx = getContext();
        ctx.getSharedPreferences(DDWidget.PREFS, Context.MODE_PRIVATE).edit().putString("data", data).apply();
        DDWidget.refreshAll(ctx);
        call.resolve();
    }

    @PluginMethod
    public void consumeStart(PluginCall call) {
        JSObject result = new JSObject();
        result.put("start", pendingStart);
        pendingStart = false;
        call.resolve(result);
    }

    /** Copies text to the clipboard (the browser clipboard API is blocked inside the app). */
    @PluginMethod
    public void copy(PluginCall call) {
        ClipboardManager cm = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) { call.reject("No clipboard"); return; }
        cm.setPrimaryClip(ClipData.newPlainText("DailyDally", call.getString("text", "")));
        call.resolve();
    }

    /** Opens the share menu with text, e.g. to send progress to the user's AI app. */
    @PluginMethod
    public void share(PluginCall call) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, call.getString("text", ""));
        Intent chooser = Intent.createChooser(send, call.getString("title", "Share"));
        getActivity().startActivity(chooser);
        call.resolve();
    }

    /* ---------- speech to text (uses the tablet's own speech service, if it has one) ---------- */
    private SpeechRecognizer recognizer;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    @PluginMethod
    public void speechAvailable(PluginCall call) {
        JSObject r = new JSObject();
        r.put("available", SpeechRecognizer.isRecognitionAvailable(getContext()));
        call.resolve(r);
    }

    /** Everything the mic check in Settings needs to explain what works on this tablet. */
    @PluginMethod
    public void micStatus(PluginCall call) {
        Context ctx = getContext();
        JSObject r = new JSObject();
        r.put("permission", String.valueOf(getPermissionState("microphone")).toLowerCase());
        r.put("speech", SpeechRecognizer.isRecognitionAvailable(ctx));
        StringBuilder names = new StringBuilder();
        try {
            List<ResolveInfo> found = ctx.getPackageManager().queryIntentServices(new Intent(RecognitionService.SERVICE_INTERFACE), 0);
            for (ResolveInfo ri : found) {
                if (names.length() > 0) names.append(", ");
                names.append(ri.serviceInfo.packageName);
            }
        } catch (Exception ignored) {}
        r.put("services", names.toString());
        boolean voiceApp = false;
        try {
            voiceApp = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(ctx.getPackageManager()) != null;
        } catch (Exception ignored) {}
        r.put("voiceApp", voiceApp);
        r.put("maker", Build.MANUFACTURER);
        r.put("model", Build.MODEL);
        r.put("android", Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")");
        call.resolve(r);
    }

    /** Listens for one stretch of speech and resolves with the words heard. */
    @PluginMethod
    public void listen(PluginCall call) {
        if (getPermissionState("microphone") != PermissionState.GRANTED) {
            requestPermissionForAlias("microphone", call, "micPermsCallback");
        } else {
            startListening(call);
        }
    }

    @PermissionCallback
    private void micPermsCallback(PluginCall call) {
        if (getPermissionState("microphone") == PermissionState.GRANTED) startListening(call);
        else call.reject("not_granted");
    }

    /* ---------- audio recorder (works without any speech service) ---------- */
    private MediaRecorder recorder;
    private File recordFile;

    @PluginMethod
    public void startRecording(PluginCall call) {
        if (getPermissionState("microphone") != PermissionState.GRANTED) {
            requestPermissionForAlias("microphone", call, "recPermsCallback");
        } else {
            beginRecording(call);
        }
    }

    @PermissionCallback
    private void recPermsCallback(PluginCall call) {
        if (getPermissionState("microphone") == PermissionState.GRANTED) beginRecording(call);
        else call.reject("not_granted");
    }

    private void beginRecording(PluginCall call) {
        try {
            prepareRecorder(16000, 32000);
            call.resolve();
        } catch (Exception first) {
            try {
                prepareRecorder(44100, 64000);
                call.resolve();
            } catch (Exception e) {
                releaseRecorder();
                call.reject("record_failed: " + e.getMessage());
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void prepareRecorder(int rate, int bits) throws Exception {
        releaseRecorder();
        recordFile = new File(getContext().getCacheDir(), "explain-" + System.currentTimeMillis() + ".m4a");
        recorder = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(getContext()) : new MediaRecorder();
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setAudioChannels(1);
        recorder.setAudioEncodingBitRate(bits);
        recorder.setAudioSamplingRate(rate);
        recorder.setOutputFile(recordFile.getAbsolutePath());
        recorder.prepare();
        recorder.start();
    }

    /** Stops recording and returns the audio as base64 so the page can play it back. */
    @PluginMethod
    public void stopRecording(PluginCall call) {
        try {
            if (recorder == null) { call.reject("not_recording"); return; }
            recorder.stop();
            releaseRecorder();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            try (FileInputStream in = new FileInputStream(recordFile)) {
                byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            }
            byte[] bytes = buf.toByteArray();
            JSObject r = new JSObject();
            r.put("data", Base64.encodeToString(bytes, Base64.NO_WRAP));
            r.put("mime", "audio/mp4");
            call.resolve(r);
        } catch (Exception e) {
            releaseRecorder();
            call.reject("stop_failed: " + e.getMessage());
        }
    }

    private void releaseRecorder() {
        if (recorder != null) {
            try { recorder.release(); } catch (Exception ignored) {}
            recorder = null;
        }
    }

    /* ---------- other apps on the tablet (e.g. Pydroid 3) ---------- */
    @PluginMethod
    public void appInstalled(PluginCall call) {
        String pkg = call.getString("pkg", "");
        JSObject r = new JSObject();
        r.put("installed", getContext().getPackageManager().getLaunchIntentForPackage(pkg) != null);
        call.resolve(r);
    }

    @PluginMethod
    public void openApp(PluginCall call) {
        Intent i = getContext().getPackageManager().getLaunchIntentForPackage(call.getString("pkg", ""));
        if (i == null) { call.reject("not_installed"); return; }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getContext().startActivity(i);
        call.resolve();
    }

    /* ---------- feel like an app ---------- */
    @PluginMethod
    @SuppressWarnings("deprecation")
    public void vibrate(PluginCall call) {
        try {
            Vibrator v = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
            long ms = call.getInt("ms", 12);
            if (v != null) {
                if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                else v.vibrate(ms);
            }
        } catch (Exception ignored) {}
        call.resolve();
    }

    /** Matches the phone's status and navigation bars to the light or dark Windows 98 skin. */
    @PluginMethod
    public void setBars(PluginCall call) {
        final boolean dark = Boolean.TRUE.equals(call.getBoolean("dark", false));
        getActivity().runOnUiThread(() -> {
            Window w = getActivity().getWindow();
            w.setStatusBarColor(dark ? 0xFF0D3535 : 0xFF008080);
            w.setNavigationBarColor(dark ? 0xFF3B3B40 : 0xFFC0C0C0);
            WindowInsetsControllerCompat bars = new WindowInsetsControllerCompat(w, w.getDecorView());
            bars.setAppearanceLightStatusBars(false);
            bars.setAppearanceLightNavigationBars(!dark);
        });
        call.resolve();
    }

    /** Back button on the home screen: go to the background, like other apps. */
    @PluginMethod
    public void exitApp(PluginCall call) {
        getActivity().runOnUiThread(() -> getActivity().moveTaskToBack(true));
        call.resolve();
    }

    private void startListening(final PluginCall call) {
        final String lang = call.getString("lang", "en-US");
        final AtomicBoolean done = new AtomicBoolean(false);
        final AtomicBoolean ready = new AtomicBoolean(false);
        getActivity().runOnUiThread(() -> {
            try {
                if (recognizer != null) {
                    try { recognizer.destroy(); } catch (Exception ignored) {}
                }
                final SpeechRecognizer me = SpeechRecognizer.createSpeechRecognizer(getContext());
                recognizer = me;
                me.setRecognitionListener(new RecognitionListener() {
                    @Override public void onReadyForSpeech(Bundle b) { ready.set(true); }
                    @Override public void onBeginningOfSpeech() { ready.set(true); }
                    @Override public void onRmsChanged(float v) {}
                    @Override public void onBufferReceived(byte[] b) {}
                    @Override public void onEndOfSpeech() {}
                    @Override public void onPartialResults(Bundle b) {}
                    @Override public void onEvent(int t, Bundle b) {}
                    @Override public void onError(int error) {
                        settle(call, done, "", error, errorName(error));
                    }
                    @Override public void onResults(Bundle results) {
                        ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                        settle(call, done, list != null && !list.isEmpty() ? list.get(0) : "", 0, null);
                    }
                });
                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
                intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getContext().getPackageName());
                intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L);
                me.startListening(intent);
                // Some tablets (often ones without Google services) accept the request and then never answer.
                uiHandler.postDelayed(() -> {
                    if (!ready.get() && !done.get()) {
                        try { me.cancel(); me.destroy(); } catch (Exception ignored) {}
                        if (recognizer == me) recognizer = null;
                        settle(call, done, "", -1, "no answer from the speech service");
                    }
                }, 7000);
                uiHandler.postDelayed(() -> {
                    if (!done.get()) {
                        try { me.cancel(); } catch (Exception ignored) {}
                        settle(call, done, "", -2, "the speech service stopped answering");
                    }
                }, 70000);
            } catch (Exception e) {
                if (done.compareAndSet(false, true)) call.reject("speech_failed: " + e.getMessage());
            }
        });
    }

    private static void settle(PluginCall call, AtomicBoolean done, String text, int error, String reason) {
        if (!done.compareAndSet(false, true)) return;
        JSObject r = new JSObject();
        r.put("text", text);
        if (error != 0) {
            r.put("error", error);
            r.put("reason", reason);
        }
        call.resolve(r);
    }

    private static String errorName(int e) {
        switch (e) {
            case 1: return "network timeout";
            case 2: return "network error";
            case 3: return "audio error";
            case 4: return "server error";
            case 5: return "client error";
            case 6: return "no speech";
            case 7: return "no match";
            case 8: return "speech service busy";
            case 9: return "speech service has no mic permission";
            case 10: return "too many requests";
            case 11: return "server disconnected";
            case 12: return "language not supported";
            case 13: return "language unavailable";
            default: return "code " + e;
        }
    }

    @PluginMethod
    public void stopListening(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            if (recognizer != null) recognizer.stopListening();
            call.resolve();
        });
    }

    /** Saves text to a file and opens the share menu with it (used for backups). */
    @PluginMethod
    public void shareFile(PluginCall call) {
        try {
            String name = call.getString("name", "dailydally-backup.json").replaceAll("[^A-Za-z0-9._-]", "_");
            File file = new File(getContext().getCacheDir(), name);
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(call.getString("text", "").getBytes(StandardCharsets.UTF_8));
            }
            Uri uri = FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", file);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/json");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            getActivity().startActivity(Intent.createChooser(send, "Save your DailyDally backup"));
            call.resolve();
        } catch (Exception e) {
            call.reject("Could not share the backup: " + e.getMessage());
        }
    }
}
