package com.soundup.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Single source of truth shared by the activity and the foreground service.
 * The level is a percentage from 0 to 100 on the MaxBoost scale: 1% = 1 dB
 * (100 mB) requested from the LoudnessEnhancer, so 30% = +30 dB.
 */
public final class Prefs {

    public static final String FILE = "soundup_prefs";

    public static final String KEY_ONBOARDED = "onboarded";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_PERCENT = "level_percent";
    public static final String KEY_ASKED_NOTIF = "asked_notif";

    public static final int DEFAULT_PERCENT = 30;

    /** Quick presets shown in the app and in the notification. */
    public static final int[] PRESETS = {0, 15, 30, 50, 80, 100};

    private Prefs() {
    }

    public static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static boolean isOnboarded(Context context) {
        return prefs(context).getBoolean(KEY_ONBOARDED, false);
    }

    public static void setOnboarded(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ONBOARDED, value).apply();
    }

    public static boolean isEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ENABLED, value).apply();
    }

    public static int getPercent(Context context) {
        return clampPercent(prefs(context).getInt(KEY_PERCENT, DEFAULT_PERCENT));
    }

    public static void setPercent(Context context, int percent) {
        prefs(context).edit().putInt(KEY_PERCENT, clampPercent(percent)).apply();
    }

    public static boolean hasAskedNotifications(Context context) {
        return prefs(context).getBoolean(KEY_ASKED_NOTIF, false);
    }

    public static void setAskedNotifications(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ASKED_NOTIF, value).apply();
    }

    public static int clampPercent(int percent) {
        return Math.max(0, Math.min(100, percent));
    }

    public static int gainMb(int percent) {
        return clampPercent(percent) * 100;
    }

    public static String dbLabel(int percent) {
        int value = clampPercent(percent);
        return value == 0 ? "0 dB" : "+" + value + " dB";
    }
}
