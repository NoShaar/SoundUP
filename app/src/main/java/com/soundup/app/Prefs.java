package com.soundup.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Single source of truth shared by the activity and the foreground service.
 * Everything is local: no network, no analytics, no cloud sync.
 */
public final class Prefs {

    public static final String FILE = "soundup_prefs";

    public static final String KEY_ONBOARDED = "onboarded";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_LEVEL = "level";
    public static final String KEY_ASKED_NOTIF = "asked_notif";

    /** 100% = 2x the original amplitude (+6.02 dB). */
    public static final int DEFAULT_LEVEL = 4;

    public static final int[] LEVEL_PERCENT = {0, 30, 50, 80, 100};

    /**
     * Percent is the amplitude increase over the original signal:
     * 30% = 1.30x (+2.28 dB), 100% = 2.00x (+6.02 dB).
     * 100 mB = 1 dB.
     */
    public static final int[] LEVEL_PRIMARY_MB = {0, 228, 352, 511, 602};
    public static final boolean[] LEVEL_EQ = {false, false, false, false, false};

    public static final String[] LEVEL_DB = {"0 dB", "+2.3 dB", "+3.5 dB", "+5.1 dB", "+6.0 dB"};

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

    public static int getLevel(Context context) {
        return clampLevel(prefs(context).getInt(KEY_LEVEL, DEFAULT_LEVEL));
    }

    public static void setLevel(Context context, int level) {
        prefs(context).edit().putInt(KEY_LEVEL, clampLevel(level)).apply();
    }

    public static boolean hasAskedNotifications(Context context) {
        return prefs(context).getBoolean(KEY_ASKED_NOTIF, false);
    }

    public static void setAskedNotifications(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ASKED_NOTIF, value).apply();
    }

    public static int clampLevel(int level) {
        return Math.max(0, Math.min(LEVEL_PERCENT.length - 1, level));
    }

    public static int percent(int level) {
        return LEVEL_PERCENT[clampLevel(level)];
    }

    public static int primaryGain(int level) {
        return LEVEL_PRIMARY_MB[clampLevel(level)];
    }

    public static boolean usesEqualizer(int level) {
        return LEVEL_EQ[clampLevel(level)];
    }

    public static String dbLabel(int level) {
        return LEVEL_DB[clampLevel(level)];
    }
}
