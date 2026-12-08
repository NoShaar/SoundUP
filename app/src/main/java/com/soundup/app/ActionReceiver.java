package com.soundup.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * Handles taps coming from the notification RemoteViews. All state lives in
 * SharedPreferences, so the activity and the notification stay in sync.
 */
public class ActionReceiver extends BroadcastReceiver {

    public static final String ACTION_TOGGLE = "com.soundup.app.action.TOGGLE";
    public static final String ACTION_SET_LEVEL = "com.soundup.app.action.SET_LEVEL";
    public static final String EXTRA_LEVEL = "level";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        Context app = context.getApplicationContext();
        switch (intent.getAction()) {
            case ACTION_TOGGLE: {
                boolean enable = !Prefs.isEnabled(app);
                if (enable && Prefs.getLevel(app) == 0) {
                    Prefs.setLevel(app, Prefs.DEFAULT_LEVEL);
                }
                Prefs.setEnabled(app, enable);
                break;
            }
            case ACTION_SET_LEVEL: {
                int level = Prefs.clampLevel(intent.getIntExtra(EXTRA_LEVEL, Prefs.DEFAULT_LEVEL));
                Prefs.setLevel(app, level);
                if (level == 0) {
                    Prefs.setEnabled(app, false);
                } else {
                    Prefs.setEnabled(app, true);
                }
                break;
            }
            default:
                return;
        }

        if (!SoundUpService.isRunning()) {
            // Notification actions are an allowed foreground-service start case.
            try {
                Intent service = new Intent(app, SoundUpService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    app.startForegroundService(service);
                } else {
                    app.startService(service);
                }
            } catch (Throwable ignored) {
                // If the system blocks it, the notification will be rebuilt next
                // time the app is opened.
            }
        }
    }
}
