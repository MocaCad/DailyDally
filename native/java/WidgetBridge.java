package com.mocacad.dailydally;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** Links the web app with the widgets, the clipboard and Android's share menu. */
@CapacitorPlugin(name = "WidgetBridge")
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

    /** Opens the share menu with text, e.g. to send progress to the Claude app. */
    @PluginMethod
    public void share(PluginCall call) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, call.getString("text", ""));
        Intent chooser = Intent.createChooser(send, call.getString("title", "Share"));
        getActivity().startActivity(chooser);
        call.resolve();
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
