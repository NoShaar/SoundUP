package com.soundup.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.widget.RemoteViews;

/**
 * Keeps the boost alive while the app is in the background and owns the
 * expandable notification controls. Started only from the app UI.
 */
public class SoundUpService extends Service {

    public static final String CHANNEL_ID = "soundup_controls";
    public static final String ACTION_REFRESH = "com.soundup.app.action.REFRESH";
    public static final int NOTIFICATION_ID = 4127;

    private static final long WATCHDOG_MS = 20_000L;

    private static volatile boolean running;
    private static volatile int engineStatus = BoostEngine.STATUS_OFF;

    private BoostEngine engine;
    private SharedPreferences prefs;
    private SharedPreferences.OnSharedPreferenceChangeListener prefListener;
    private Handler handler;
    private boolean foregroundStarted;

    private final Runnable watchdog = new Runnable() {
        @Override
        public void run() {
            if (!running) {
                return;
            }
            if (Prefs.isEnabled(SoundUpService.this)) {
                engine.refresh();
                int next = engine.status();
                if (next != engineStatus) {
                    engineStatus = next;
                    pushNotification();
                }
                handler.postDelayed(this, WATCHDOG_MS);
            }
        }
    };

    public static boolean isRunning() {
        return running;
    }

    public static int getEngineStatus() {
        return engineStatus;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        engine = new BoostEngine(this);
        prefs = Prefs.prefs(this);
        handler = new Handler(Looper.getMainLooper());

        createChannel();

        prefListener = (sharedPreferences, key) -> {
            if (key == null) {
                return;
            }
            if (Prefs.KEY_ENABLED.equals(key) || Prefs.KEY_PERCENT.equals(key)) {
                applyState();
                pushNotification();
            }
        };
        prefs.registerOnSharedPreferenceChangeListener(prefListener);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        foregroundStarted = true;
        applyState();
        pushNotification();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (prefListener != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(prefListener);
            prefListener = null;
        }
        if (engine != null) {
            engine.release();
        }
        if (foregroundStarted) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.cancel(NOTIFICATION_ID);
        }
        engineStatus = BoostEngine.STATUS_OFF;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void applyState() {
        boolean enabled = Prefs.isEnabled(this);
        int percent = Prefs.getPercent(this);
        engine.apply(enabled, percent);
        engineStatus = enabled && percent > 0 ? engine.status() : BoostEngine.STATUS_OFF;
        handler.removeCallbacks(watchdog);
        if (enabled && percent > 0) {
            handler.postDelayed(watchdog, WATCHDOG_MS);
        }
    }

    private void pushNotification() {
        if (!foregroundStarted) {
            return;
        }
        try {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.notify(NOTIFICATION_ID, buildNotification());
            }
        } catch (Throwable ignored) {
            // Notification permission may have been revoked while running.
        }
    }

    private void createChannel() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(getString(R.string.notif_channel_desc));
        channel.setShowBadge(false);
        channel.setSound(null, null);
        channel.enableVibration(false);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        boolean enabled = Prefs.isEnabled(this);
        int percent = Prefs.getPercent(this);
        boolean boosting = enabled && percent > 0;
        int accent = getColor(R.color.cyan);

        RemoteViews content = new RemoteViews(getPackageName(),
                R.layout.notification_soundup);

        content.setImageViewResource(R.id.notif_toggle,
                enabled ? R.drawable.notif_toggle_on : R.drawable.notif_toggle_off);
        content.setContentDescription(R.id.notif_toggle, getString(R.string.notif_toggle));

        content.setOnClickPendingIntent(R.id.notif_toggle, broadcast(
                100, ActionReceiver.ACTION_TOGGLE, null, 0));
        content.setOnClickPendingIntent(R.id.notif_close, closeIntent());

        int[] ids = {R.id.notif_level_0, R.id.notif_level_1, R.id.notif_level_2,
                R.id.notif_level_3, R.id.notif_level_4, R.id.notif_level_5};
        for (int i = 0; i < ids.length; i++) {
            int preset = Prefs.PRESETS[i];
            boolean selected = preset == percent;
            content.setInt(ids[i], "setBackgroundResource",
                    selected ? R.drawable.bg_notif_chip_selected : R.drawable.bg_notif_chip);
            content.setTextColor(ids[i],
                    selected ? getColor(R.color.on_accent) : getColor(R.color.notif_text));
            content.setTextViewText(ids[i], preset + "%");
            content.setOnClickPendingIntent(ids[i], broadcast(
                    200 + i, ActionReceiver.ACTION_SET_LEVEL,
                    Uri.parse("soundup://percent/" + preset), preset));
        }

        PendingIntent open = PendingIntent.getActivity(
                this, 300, new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                                | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_soundup)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.notif_gain_above, Prefs.dbLabel(percent)))
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setLocalOnly(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(accent)
                .setPriority(Notification.PRIORITY_LOW)
                .setCustomContentView(content)
                .setCustomBigContentView(content);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
            builder.setLargeIcon(Icon.createWithResource(this, R.mipmap.ic_launcher));
        }

        return builder.build();
    }

    private PendingIntent broadcast(int requestCode, String action, Uri data, int level) {
        Intent intent = new Intent(this, ActionReceiver.class)
                .setAction(action)
                .putExtra(ActionReceiver.EXTRA_LEVEL, level);
        if (data != null) {
            intent.setData(data);
        }
        return PendingIntent.getBroadcast(this, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private PendingIntent closeIntent() {
        Intent intent = new Intent(this, QuitActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return PendingIntent.getActivity(this, 400, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
