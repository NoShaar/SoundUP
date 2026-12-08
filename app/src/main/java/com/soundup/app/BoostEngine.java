package com.soundup.app;

import android.content.Context;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.util.Log;

/**
 * Applies gain on top of the system output mix using Android's native
 * LoudnessEnhancer (audio session 0). A single LoudnessEnhancer is capped at
 * about 1920 mB (~19 dB), so the strongest levels additionally flatten a
 * global Equalizer to add broadband gain.
 *
 * This does not change the device volume: it adds gain to the signal that is
 * already playing. Some devices/vendors block global effects; in that case the
 * engine reports itself as unsupported instead of crashing, and keeps retrying.
 */
final class BoostEngine {

    private static final String TAG = "SoundUpBoost";
    private static final float[] EQ_FRACTION = {0f, 0f, 0f, 0.55f, 1f};

    static final int STATUS_OFF = 0;
    static final int STATUS_ACTIVE = 1;
    static final int STATUS_WAITING = 2;
    static final int STATUS_UNSUPPORTED = 3;

    private final Context context;

    private LoudnessEnhancer enhancer;
    private Equalizer equalizer;
    private boolean equalizerFailed;
    private boolean lastAttemptFailed;
    private int failures;
    private boolean enabled;
    private int level;
    private int appliedGainMb;

    BoostEngine(Context context) {
        this.context = context.getApplicationContext();
    }

    synchronized void apply(boolean on, int levelIndex) {
        level = Prefs.clampLevel(levelIndex);
        boolean requested = Prefs.usesEqualizer(level);
        enabled = on && Prefs.primaryGain(level) > 0;

        if (!enabled) {
            setEnhancerEnabled(false);
            setEqualizerEnabled(false);
            return;
        }

        ensureEnhancer();
        if (enhancer != null) {
            try {
                setGainSafely(Prefs.primaryGain(level));
                failures = 0;
                lastAttemptFailed = false;
            } catch (Throwable t) {
                Log.w(TAG, "LoudnessEnhancer failed", t);
                releaseEnhancer();
                failures++;
                lastAttemptFailed = failures >= 2;
            }
        } else {
            failures++;
            lastAttemptFailed = failures >= 2;
        }

        if (requested) {
            ensureEqualizer();
            if (equalizer != null) {
                try {
                    applyEqualizerGain(EQ_FRACTION[level]);
                    equalizer.setEnabled(true);
                } catch (Throwable t) {
                    Log.w(TAG, "Equalizer failed", t);
                    releaseEqualizer();
                }
            }
        } else {
            setEqualizerEnabled(false);
        }
    }

    /** Called periodically by the service to recover after audio route changes. */
    synchronized void refresh() {
        if (!enabled) {
            return;
        }
        ensureEnhancer();
        if (enhancer != null) {
            try {
                setGainSafely(Prefs.primaryGain(level));
                failures = 0;
                lastAttemptFailed = false;
            } catch (Throwable t) {
                releaseEnhancer();
            }
        }

        if (Prefs.usesEqualizer(level)) {
            ensureEqualizer();
            if (equalizer != null) {
                try {
                    applyEqualizerGain(EQ_FRACTION[level]);
                    if (!equalizer.getEnabled()) {
                        equalizer.setEnabled(true);
                    }
                } catch (Throwable t) {
                    releaseEqualizer();
                }
            }
        }
    }

    synchronized int status() {
        if (!enabled) {
            return STATUS_OFF;
        }
        if (enhancer == null) {
            return lastAttemptFailed ? STATUS_UNSUPPORTED : STATUS_WAITING;
        }
        try {
            return enhancer.hasControl() ? STATUS_ACTIVE : STATUS_WAITING;
        } catch (Throwable ignored) {
            return STATUS_WAITING;
        }
    }

    synchronized boolean isUnsupported() {
        return lastAttemptFailed && enhancer == null;
    }

    private void ensureEnhancer() {
        if (enhancer != null) {
            return;
        }
        try {
            enhancer = new LoudnessEnhancer(0);
        } catch (Throwable t) {
            Log.w(TAG, "Global LoudnessEnhancer not available", t);
            enhancer = null;
        }
    }

    /**
     * MaxBoost requests level * 100 mB. Some Android builds reject values above
     * the documented ~1920 mB ceiling, so retry with a safe value instead of
     * leaving the user without any boost.
     */
    private void setGainSafely(int gainMb) {
        try {
            enhancer.setTargetGain(gainMb);
            enhancer.setEnabled(true);
            logNativeGain(gainMb);
        } catch (Throwable firstFailure) {
            int safe = Math.min(gainMb, 1920);
            Log.w(TAG, "Gain " + gainMb + " mB rejected; retrying with " + safe + " mB");
            enhancer.setTargetGain(safe);
            enhancer.setEnabled(true);
            logNativeGain(safe);
        }
    }

    /** Diagnostic: reads the value the native effect actually holds. */
    private void logNativeGain(int requestedMb) {
        try {
            int nativeMb = (int) enhancer.getTargetGain();
            Log.i(TAG, "gain requested=" + requestedMb + " mB; native=" + nativeMb
                    + " mB (" + (nativeMb / 100f) + " dB)");
            appliedGainMb = nativeMb;
        } catch (Throwable t) {
            Log.i(TAG, "gain requested=" + requestedMb + " mB; native read unavailable: " + t);
        }
    }

    private void ensureEqualizer() {
        if (equalizer != null || equalizerFailed) {
            return;
        }
        try {
            equalizer = new Equalizer(0, 0);
        } catch (Throwable t) {
            Log.w(TAG, "Global Equalizer not available", t);
            equalizer = null;
            equalizerFailed = true;
        }
    }

    private void applyEqualizerGain(float fraction) {
        short[] range = equalizer.getBandLevelRange();
        short max = range[1];
        short levelMb = (short) Math.round(max * Math.max(0f, Math.min(1f, fraction)));
        short bands = equalizer.getNumberOfBands();
        for (short band = 0; band < bands; band++) {
            equalizer.setBandLevel(band, levelMb);
        }
    }

    private void setEnhancerEnabled(boolean on) {
        if (enhancer != null) {
            try {
                enhancer.setEnabled(on);
            } catch (Throwable ignored) {
            }
        }
    }

    private void setEqualizerEnabled(boolean on) {
        if (equalizer != null) {
            try {
                equalizer.setEnabled(on);
            } catch (Throwable ignored) {
            }
        }
    }

    private void releaseEnhancer() {
        if (enhancer == null) {
            return;
        }
        try {
            enhancer.setEnabled(false);
        } catch (Throwable ignored) {
        }
        try {
            enhancer.release();
        } catch (Throwable ignored) {
        }
        enhancer = null;
    }

    private void releaseEqualizer() {
        if (equalizer == null) {
            return;
        }
        try {
            equalizer.setEnabled(false);
        } catch (Throwable ignored) {
        }
        try {
            equalizer.release();
        } catch (Throwable ignored) {
        }
        equalizer = null;
    }

    synchronized void release() {
        releaseEnhancer();
        releaseEqualizer();
    }
}
