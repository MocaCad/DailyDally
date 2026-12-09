package com.mocacad.dailydally;

import android.content.Intent;
import android.os.Bundle;
import android.view.Window;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.activity.OnBackPressedCallback;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        // Lets the web app talk to the widgets, mic, share menu and other apps.
        registerPlugin(WidgetBridge.class);
        super.onCreate(savedInstanceState);
        Window w = getWindow();
        // Windows 98 look: teal desktop above, grey taskbar below.
        w.setStatusBarColor(0xFF008080);
        w.setNavigationBarColor(0xFFC0C0C0);
        WindowInsetsControllerCompat bars = new WindowInsetsControllerCompat(w, w.getDecorView());
        bars.setAppearanceLightStatusBars(false);
        bars.setAppearanceLightNavigationBars(true);
        // The back button closes lessons and dialogs first, like a normal app.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (getBridge() != null) getBridge().triggerWindowJSEvent("ddBack");
                else moveTaskToBack(true);
            }
        });
        checkStart(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        checkStart(intent);
    }

    @Override
    public void onStop() {
        super.onStop();
        DDWidget.refreshAll(this);
    }

    private void checkStart(Intent intent) {
        if (intent != null && intent.getBooleanExtra("dd_start", false)) {
            WidgetBridge.pendingStart = true;
            intent.removeExtra("dd_start");
        }
    }
}
