package com.soundup.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.soundup.app.Prefs;
import com.soundup.app.R;

/**
 * Quick presets for the continuous boost slider. The pill is painted on the
 * canvas; a value that is not exactly one of the presets simply has no pill.
 */
public class LevelSelectorView extends FrameLayout {

    public interface OnLevelSelectedListener {
        void onLevelSelected(int percent);
    }

    private final TextView[] labels = new TextView[Prefs.PRESETS.length];
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pillRect = new RectF();
    private final int gap;
    private final float corner;

    private int selectedPercent = Prefs.DEFAULT_PERCENT;
    private int selectedIndex = -1;
    private float cellWidth;
    private float pillX;
    private boolean pillVisible;
    private Shader pillGradient;
    private ValueAnimator mover;
    private OnLevelSelectedListener listener;

    public LevelSelectorView(Context context) {
        this(context, null);
    }

    public LevelSelectorView(Context context, AttributeSet attrs) {
        super(context, attrs);
        gap = Math.round(3 * getResources().getDisplayMetrics().density);
        corner = 15 * getResources().getDisplayMetrics().density;
        setBackgroundResource(R.drawable.bg_selector);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT));

        Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        Typeface bold = Typeface.create("sans-serif-medium", Typeface.BOLD);
        for (int i = 0; i < labels.length; i++) {
            final int percent = Prefs.PRESETS[i];
            TextView label = new TextView(context);
            label.setText(percent + "%");
            label.setTextSize(11.5f);
            label.setGravity(Gravity.CENTER);
            label.setTypeface(medium);
            label.setTextColor(getContext().getColor(R.color.text_muted));
            label.setClickable(true);
            label.setFocusable(true);
            label.setContentDescription(getContext().getString(
                    R.string.cd_level, percent));
            label.setOnClickListener(v -> select(percent, true));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            row.addView(label, lp);
            labels[i] = label;
        }
        setPercent(selectedPercent, false);
    }

    public void setOnLevelSelectedListener(OnLevelSelectedListener listener) {
        this.listener = listener;
    }

    public int getPercent() {
        return selectedPercent;
    }

    public void setPercent(int percent, boolean animate) {
        selectedPercent = Prefs.clampPercent(percent);
        selectedIndex = indexOf(selectedPercent);
        for (int i = 0; i < labels.length; i++) {
            boolean isSelected = i == selectedIndex;
            labels[i].setSelected(isSelected);
            labels[i].setTypeface(Typeface.create("sans-serif-medium",
                    isSelected ? Typeface.BOLD : Typeface.NORMAL));
            labels[i].setTextColor(getContext().getColor(
                    isSelected ? R.color.on_accent : R.color.text_muted));
        }
        pillVisible = selectedIndex >= 0;
        if (pillVisible) {
            moveTo(selectedIndex, animate && getWidth() > 0);
        } else {
            invalidate();
        }
    }

    private int indexOf(int percent) {
        for (int i = 0; i < Prefs.PRESETS.length; i++) {
            if (Prefs.PRESETS[i] == percent) {
                return i;
            }
        }
        return -1;
    }

    private void select(int percent, boolean fromUser) {
        if (percent == selectedPercent) {
            return;
        }
        setPercent(percent, true);
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (fromUser && listener != null) {
            listener.onLevelSelected(percent);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cellWidth = w / (float) labels.length;
        if (selectedIndex >= 0) {
            pillX = selectedIndex * cellWidth;
        }
        pillGradient = new LinearGradient(0, 0, w, 0,
                new int[]{getContext().getColor(R.color.cyan), 0xFF66CFF0,
                        getContext().getColor(R.color.violet)},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
        invalidate();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (pillVisible && cellWidth > 0) {
            float left = pillX + gap;
            pillRect.set(left, gap, left + cellWidth - gap * 2f, getHeight() - gap);
            pillPaint.setShader(pillGradient);
            canvas.drawRoundRect(pillRect, corner, corner, pillPaint);
        }
        super.dispatchDraw(canvas);
    }

    private void moveTo(int index, boolean animate) {
        if (cellWidth <= 0) {
            pillX = index * cellWidth;
            return;
        }
        float from = pillX;
        float target = index * cellWidth;
        if (!animate || Math.abs(target - from) < 0.5f) {
            pillX = target;
            invalidate();
            return;
        }
        if (mover != null) {
            mover.cancel();
        }
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(320);
        anim.setInterpolator(t -> 1f - (float) Math.pow(1f - t, 3f));
        anim.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            pillX = from + (target - from) * f;
            invalidate();
        });
        anim.start();
        mover = anim;
    }

    @Override
    protected void onDetachedFromWindow() {
        if (mover != null) {
            mover.cancel();
            mover = null;
        }
        super.onDetachedFromWindow();
    }
}
