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
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;

import com.soundup.app.R;

/** Custom animated switch with a gradient track and a springy knob. */
public class GlowSwitch extends View {

    public interface OnCheckedChangeListener {
        void onCheckedChanged(boolean checked);
    }

    private static final int OFF_TRACK = 0xFF1B2233;
    private static final int OFF_BORDER = 0xFF2A344A;
    private static final int OFF_KNOB = 0xFF8A94A8;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final ArgbEvaluator evaluator = new ArgbEvaluator();
    private final int cyan;
    private final int violet;
    private final int white = 0xFFFFFFFF;

    private boolean checked;
    private float position;
    private boolean pressed;
    private ValueAnimator animator;
    private Shader gradient;
    private OnCheckedChangeListener listener;

    public GlowSwitch(Context context) {
        this(context, null);
    }

    public GlowSwitch(Context context, AttributeSet attrs) {
        super(context, attrs);
        cyan = context.getColor(R.color.cyan);
        violet = context.getColor(R.color.violet);
        setClickable(true);
        setFocusable(true);
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener listener) {
        this.listener = listener;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean checked, boolean animate) {
        if (this.checked == checked) {
            return;
        }
        this.checked = checked;
        float target = checked ? 1f : 0f;
        if (!animate) {
            position = target;
            invalidate();
            return;
        }
        if (animator != null) {
            animator.cancel();
        }
        ValueAnimator anim = ValueAnimator.ofFloat(position, target);
        anim.setDuration(checked ? 260 : 210);
        anim.setInterpolator(t -> t < 0.5
                ? 2f * t * t
                : 1f - (float) Math.pow(-2f * t + 2f, 2f) / 2f);
        anim.addUpdateListener(a -> {
            position = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
        animator = anim;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        gradient = new LinearGradient(0, 0, w, h, cyan, violet, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) {
            return;
        }
        float pad = dp(0.5f);
        rect.set(pad, pad, w - pad, h - pad);
        float radius = rect.height() / 2f;

        if (position > 0f) {
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(6));
            paint.setColor(0x2835E7E3);
            RectF glow = new RectF(rect);
            glow.inset(-dp(1.5f), -dp(1.5f));
            canvas.drawRoundRect(glow, radius + dp(1.5f), radius + dp(1.5f), paint);
        }

        // track
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(OFF_TRACK);
        canvas.drawRoundRect(rect, radius, radius, paint);

        if (position > 0f) {
            paint.setShader(gradient);
            paint.setAlpha(Math.round(255 * position));
            canvas.drawRoundRect(rect, radius, radius, paint);
            paint.setAlpha(255);
            paint.setShader(null);
        }

        // border
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setColor(blend(OFF_BORDER, 0x40FFFFFF, position));
        canvas.drawRoundRect(rect, radius, radius, paint);

        // knob
        float knobRadius = rect.height() / 2f - dp(4);
        float travel = rect.width() - rect.height() + 2f * dp(0);
        float cx = rect.left + rect.height() / 2f + travel * position;
        float cy = rect.centerY();

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x33000000);
        canvas.drawCircle(cx, cy + dp(1.2f), knobRadius + dp(1f), paint);
        paint.setColor(blend(OFF_KNOB, white, position));
        canvas.drawCircle(cx, cy, knobRadius, paint);

        if (position > 0.4f) {
            paint.setColor(0x3304121A);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            canvas.drawCircle(cx, cy, knobRadius - dp(1), paint);
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private int blend(int from, int to, float fraction) {
        return (int) evaluator.evaluate(fraction, from, to);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed = true;
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                pressed = event.getX() >= 0 && event.getX() <= getWidth()
                        && event.getY() >= 0 && event.getY() <= getHeight();
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                boolean inside = event.getX() >= 0 && event.getX() <= getWidth()
                        && event.getY() >= 0 && event.getY() <= getHeight();
                pressed = false;
                invalidate();
                if (inside) {
                    performClick();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressed = false;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        setChecked(!checked, true);
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (listener != null) {
            listener.onCheckedChanged(checked);
        }
        return true;
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return "android.widget.Switch";
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setCheckable(true);
        info.setChecked(checked);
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
