package com.soundup.app;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.os.Bundle;

/**
 * Invisible activity used by the "X" in the notification. It stops the
 * foreground service, removes the notification and removes the task from
 * recents so the app is not left running.
 */
public class QuitActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Prefs.setEnabled(this, false);

        stopService(new Intent(this, SoundUpService.class));

        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.cancel(SoundUpService.NOTIFICATION_ID);
            nm.cancelAll();
        }

        finishAndRemoveTask();
        overridePendingTransition(0, 0);
    }
}
