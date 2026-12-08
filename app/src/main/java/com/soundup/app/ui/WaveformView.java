package com.soundup.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import com.soundup.app.R;

/**
 * Decorative live waveform. Animates at ~20 fps only while it is visible and
 * the boost is on, otherwise it idles as a dim static line.
 */
public class WaveformView extends View {

    private static final int BARS = 30;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bar = new RectF();
    private final float[] seeds = new float[BARS];

    private boolean active;
    private Shader gradient;

    public WaveformView(Context context) {
        this(context, null);
    }

    public WaveformView(Context context, AttributeSet attrs) {
        super(context, attrs);
        for (int i = 0; i < BARS; i++) {
            seeds[i] = (float) (0.55 + 0.45 * Math.abs(Math.sin(i * 1.71 + 0.4)));
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setActive(boolean active) {
        if (this.active == active) {
            return;
        }
        this.active = active;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        gradient = new LinearGradient(0, 0, w, 0,
                getContext().getColor(R.color.cyan),
                getContext().getColor(R.color.violet),
                Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        float gap = 3f * density;
        float barWidth = (w - gap * (BARS - 1)) / BARS;
        float centerY = h / 2f;
        long now = SystemClock.uptimeMillis();

        paint.setShader(active ? gradient : null);
        for (int i = 0; i < BARS; i++) {
            float amplitude;
            if (active) {
                double t = now / 420.0;
                double wave = Math.sin(t + i * 0.55) * Math.cos(t * 0.63 + i * 0.21);
                amplitude = (0.16f + 0.84f * (float) Math.abs(wave)) * seeds[i];
                amplitude = Math.max(0.10f, amplitude);
            } else {
                amplitude = 0.10f + 0.05f * seeds[i];
            }
            float height = Math.max(3f * density, amplitude * h * 0.9f);
            float left = i * (barWidth + gap);
            bar.set(left, centerY - height / 2f, left + barWidth, centerY + height / 2f);
            if (active) {
                paint.setColor(0xFFFFFFFF);
                paint.setAlpha(190);
            } else {
                paint.setShader(null);
                paint.setColor(0xFF5C6579);
                paint.setAlpha(70);
            }
            float radius = Math.min(barWidth / 2f, 3f * density);
            canvas.drawRoundRect(bar, radius, radius, paint);
        }
        if (active) {
            paint.setAlpha(255);
        }
        if (active && isShown()) {
            postInvalidateDelayed(50);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (active) {
            invalidate();
        }
    }
}
