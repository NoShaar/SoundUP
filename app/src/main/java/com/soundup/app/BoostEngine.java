package com.soundup.app;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.audiofx.DynamicsProcessing;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.os.Build;
import android.util.Log;

/**
 * MaxBoost-compatible effect chain:
 *  - LoudnessEnhancer on global session 0, gain = percent * 100 mB (1% = 1 dB)
 *  - flat Equalizer on session 0
 *  - default DynamicsProcessing on API 28..33 (skipped on 34+, like MaxBoost)
 *  - a short silent tone to wake the output path when no music is playing
 */
final class BoostEngine {

    private static final String TAG = "SoundUpBoost";

    static final int STATUS_OFF = 0;
    static final int STATUS_ACTIVE = 1;
    static final int STATUS_WAITING = 2;
    static final int STATUS_UNSUPPORTED = 3;

    private final Context context;

    private LoudnessEnhancer enhancer;
    private Equalizer equalizer;
    private DynamicsProcessing dynamics;
    private boolean equalizerFailed;
    private boolean dynamicsFailed;
    private boolean lastAttemptFailed;
    private int failures;
    private boolean enabled;
    private int percent;
    private int appliedGainMb;
    private boolean wokeAudio;

    BoostEngine(Context context) {
        this.context = context.getApplicationContext();
    }

    synchronized void apply(boolean on, int percentValue) {
        percent = Prefs.clampPercent(percentValue);
        enabled = on && percent > 0;

        if (!enabled) {
            setEnhancerEnabled(false);
            setEqualizerEnabled(false);
            setDynamicsEnabled(false);
            wokeAudio = false;
            return;
        }

        ensureEnhancer();
        if (enhancer != null) {
            try {
                setGainSafely(Prefs.gainMb(percent));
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

        ensureEqualizer();
        if (equalizer != null) {
            try {
                equalizer.setEnabled(true);
            } catch (Throwable t) {
                Log.w(TAG, "Equalizer enable failed", t);
                releaseEqualizer();
            }
        }

        if (Build.VERSION.SDK_INT >= 28 && Build.VERSION.SDK_INT < 34) {
            ensureDynamics();
            if (dynamics != null) {
                try {
                    dynamics.setEnabled(true);
                } catch (Throwable t) {
                    Log.w(TAG, "DynamicsProcessing enable failed", t);
                    releaseDynamics();
                }
            }
        }

        if (!wokeAudio) {
            wokeAudio = true;
            wakeAudioPath();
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
                setGainSafely(Prefs.gainMb(percent));
                failures = 0;
                lastAttemptFailed = false;
            } catch (Throwable t) {
                releaseEnhancer();
            }
        }
        ensureEqualizer();
        if (equalizer != null) {
            try {
                equalizer.setEnabled(true);
            } catch (Throwable ignored) {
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

    synchronized int getAppliedGainMb() {
        return appliedGainMb;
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

    private void ensureEqualizer() {
        if (equalizer != null || equalizerFailed) {
            return;
        }
        try {
            equalizer = new Equalizer(Integer.MAX_VALUE, 0);
        } catch (Throwable t) {
            Log.w(TAG, "Global Equalizer not available", t);
            equalizer = null;
            equalizerFailed = true;
        }
    }

    private void ensureDynamics() {
        if (dynamics != null || dynamicsFailed) {
            return;
        }
        try {
            dynamics = new DynamicsProcessing(Integer.MAX_VALUE, 0, null);
        } catch (Throwable t) {
            Log.w(TAG, "Global DynamicsProcessing not available", t);
            dynamics = null;
            dynamicsFailed = true;
        }
    }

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

    private void logNativeGain(int requestedMb) {
        try {
            int nativeMb = (int) enhancer.getTargetGain();
            appliedGainMb = nativeMb;
            Log.i(TAG, "gain requested=" + requestedMb + " mB; native=" + nativeMb
                    + " mB (" + (nativeMb / 100f) + " dB)");
        } catch (Throwable t) {
            Log.i(TAG, "gain requested=" + requestedMb + " mB; native read unavailable: " + t);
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

    private void setDynamicsEnabled(boolean on) {
        if (dynamics != null) {
            try {
                dynamics.setEnabled(on);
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

    private void releaseDynamics() {
        if (dynamics == null) {
            return;
        }
        try {
            dynamics.setEnabled(false);
        } catch (Throwable ignored) {
        }
        try {
            dynamics.release();
        } catch (Throwable ignored) {
        }
        dynamics = null;
    }

    private void wakeAudioPath() {
        new Thread(() -> {
            MediaPlayer player = null;
            try {
                AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
                if (audioManager != null && audioManager.isMusicActive()) {
                    return;
                }
                player = MediaPlayer.create(context, R.raw.tone);
                if (player == null) {
                    return;
                }
                player.setVolume(0f, 0f);
                player.start();
                Thread.sleep(200L);
            } catch (Throwable t) {
                Log.w(TAG, "Wake tone failed", t);
            } finally {
                if (player != null) {
                    try {
                        player.release();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }, "soundup-wake").start();
    }

    synchronized void release() {
        releaseEnhancer();
        releaseEqualizer();
        releaseDynamics();
    }
}
