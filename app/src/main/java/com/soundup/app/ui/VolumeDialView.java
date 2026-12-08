package com.soundup.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.animation.ValueAnimator;

import com.soundup.app.Prefs;
import com.soundup.app.R;

/**
 * The big circular boost gauge. Shows the selected level, the gain in dB and
 * animates smoothly whenever the value changes.
 */
public class VolumeDialView extends View {

    private static final float START_ANGLE = 132f;
    private static final float SWEEP = 276f;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private int level = Prefs.DEFAULT_LEVEL;
    private boolean boostEnabled;
    private float progress;
    private float shownPercent;
    private float textPercent;
    private ValueAnimator animator;
    private float density;

    private final int cyan;
    private final int violet;
    private final int muted;
    private final int textColor;
    private final int success;

    public VolumeDialView(Context context) {
        this(context, null);
    }

    public VolumeDialView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        cyan = context.getColor(R.color.cyan);
        violet = context.getColor(R.color.violet);
        muted = context.getColor(R.color.text_dim);
        textColor = context.getColor(R.color.text);
        success = context.getColor(R.color.success);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(dp(12));
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setColor(0x14FFFFFF);

        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(dp(12));
        arcPaint.setStrokeCap(Paint.Cap.ROUND);

        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);

        tickPaint.setStrokeCap(Paint.Cap.ROUND);
        tickPaint.setStrokeWidth(dp(1.5f));

        knobPaint.setStyle(Paint.Style.FILL);

        textPaint.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setLetterSpacing(-0.03f);

        labelPaint.setTextSize(dp(8.5f));
        labelPaint.setColor(muted);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        dbPaint.setTextSize(dp(12.5f));
        dbPaint.setTextAlign(Paint.Align.CENTER);
        dbPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        progress = 0f;
        textPercent = 0f;
    }

    private float dp(float value) {
        return value * density;
    }

    public void setLevel(int level, boolean animate) {
        this.level = Prefs.clampLevel(level);
        updateDescription();
        float target = levelFraction(this.level);
        if (!animate) {
            progress = target;
            textPercent = Prefs.percent(this.level);
            invalidate();
            return;
        }
        animateTo(target, Prefs.percent(this.level));
    }

    public void setBoostEnabled(boolean enabled, boolean animate) {
        if (boostEnabled == enabled) {
            updateDescription();
            return;
        }
        boostEnabled = enabled;
        updateDescription();
        if (animate) {
            arcPaint.setAlpha(0);
            invalidate();
            postDelayed(() -> {
                arcPaint.setAlpha(255);
                invalidate();
            }, 40);
        } else {
            invalidate();
        }
    }

    public void setState(int level, boolean enabled) {
        this.level = Prefs.clampLevel(level);
        this.boostEnabled = enabled;
        animateTo(levelFraction(this.level), Prefs.percent(this.level));
        updateDescription();
    }

    private float levelFraction(int levelIndex) {
        return Prefs.percent(levelIndex) / 100f;
    }

    private void animateTo(float target, int targetPercent) {
        if (animator != null) {
            animator.cancel();
        }
        final float from = progress;
        final float percentFrom = textPercent;
        final float percentTo = targetPercent;
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(720);
        anim.setInterpolator(new DecelerateInterpolator(1.7f));
        anim.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            progress = from + (target - from) * f;
            textPercent = percentFrom + (percentTo - percentFrom) * f;
            invalidate();
        });
        anim.start();
        animator = anim;
    }

    private void updateDescription() {
        String text = getContext().getString(R.string.cd_level, Prefs.percent(level))
                + ", " + getContext().getString(boostEnabled
                ? R.string.cd_toggle_state_on : R.string.cd_toggle_state_off);
        setContentDescription(text);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float radius = Math.min(w, h) / 2f - dp(28);
        arcBounds.set(w / 2f - radius, h / 2f - radius, w / 2f + radius, h / 2f + radius);
        textPaint.setTextSize(Math.min(h * 0.19f, radius * 0.62f));
        arcPaint.setShader(new LinearGradient(
                arcBounds.left, arcBounds.bottom, arcBounds.right, arcBounds.top,
                cyan, violet, Shader.TileMode.CLAMP));
        glowPaint.setShader(new LinearGradient(
                arcBounds.left, arcBounds.bottom, arcBounds.right, arcBounds.top,
                cyan, violet, Shader.TileMode.CLAMP));
    }

    private String dialLabel() {
        String label = getContext().getString(R.string.dial_label);
        StringBuilder spaced = new StringBuilder(label.length() * 2);
        for (int i = 0; i < label.length(); i++) {
            if (i > 0) {
                spaced.append(' ');
            }
            spaced.append(label.charAt(i));
        }
        return spaced.toString();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || arcBounds.isEmpty()) {
            return;
        }

        float cx = w / 2f;
        float cy = h / 2f;
        float sweep = SWEEP * clamp(progress);

        // background ring
        canvas.drawArc(arcBounds, START_ANGLE, SWEEP, false, trackPaint);

        // ticks
        int ticks = 33;
        float tickRadius = Math.min(w, h) / 2f - dp(21);
        for (int i = 0; i < ticks; i++) {
            float fraction = i / (float) (ticks - 1);
            float angle = START_ANGLE + SWEEP * fraction;
            double rad = Math.toRadians(angle);
            boolean active = fraction <= progress + 0.0001f;
            tickPaint.setColor(active ? (boostEnabled ? 0xAA35E7E3 : 0x558D97AE) : 0x18FFFFFF);
            float inner = tickRadius - dp(4.2f);
            canvas.drawLine(
                    (float) (cx + inner * Math.cos(rad)),
                    (float) (cy + inner * Math.sin(rad)),
                    (float) (cx + tickRadius * Math.cos(rad)),
                    (float) (cy + tickRadius * Math.sin(rad)),
                    tickPaint);
        }

        if (sweep > 0.4f) {
            int alpha = boostEnabled ? 255 : 70;
            if (boostEnabled) {
                glowPaint.setStrokeWidth(dp(26));
                glowPaint.setAlpha(24);
                canvas.drawArc(arcBounds, START_ANGLE, sweep, false, glowPaint);
                glowPaint.setStrokeWidth(dp(19));
                glowPaint.setAlpha(48);
                canvas.drawArc(arcBounds, START_ANGLE, sweep, false, glowPaint);
            }
            arcPaint.setAlpha(alpha);
            canvas.drawArc(arcBounds, START_ANGLE, sweep, false, arcPaint);
        }

        // knob at the tip of the arc
        if (progress > 0.004f) {
            double rad = Math.toRadians(START_ANGLE + sweep);
            float radius = arcBounds.width() / 2f;
            float x = (float) (cx + radius * Math.cos(rad));
            float y = (float) (cy + radius * Math.sin(rad));

            knobPaint.setColor(boostEnabled ? 0x402BE6A0 : 0x228D97AE);
            canvas.drawCircle(x, y, dp(11), knobPaint);
            knobPaint.setColor(boostEnabled ? 0xFFFFFFFF : 0xFF8D97AE);
            canvas.drawCircle(x, y, dp(4.6f), knobPaint);
        }

        // center text
        int percent = Math.round(textPercent);
        String percentText = percent + "%";
        textPaint.setColor(boostEnabled ? textColor : 0xFFB7C0D2);
        float percentY = cy + textPaint.getTextSize() * 0.33f;
        canvas.drawText(percentText, cx, percentY, textPaint);

        labelPaint.setColor(boostEnabled ? muted : 0xFF5C6579);
        canvas.drawText(dialLabel(), cx, cy - Math.min(w, h) * 0.155f, labelPaint);

        String db = boostEnabled
                ? getContext().getString(R.string.dial_gain_above, Prefs.dbLabel(level))
                : getContext().getString(R.string.dial_off);
        dbPaint.setColor(boostEnabled ? (level == 0 ? muted : success) : 0xFF5C6579);
        canvas.drawText(db, cx, cy + Math.min(w, h) * 0.215f, dbPaint);
    }

    private float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }
}
