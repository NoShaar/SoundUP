package com.soundup.app.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/** Keeps the content readable on tablets and landscape phones. */
public class MaxWidthLinearLayout extends LinearLayout {

    private final int maxWidthPx;

    public MaxWidthLinearLayout(Context context) {
        this(context, null);
    }

    public MaxWidthLinearLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        maxWidthPx = Math.round(560f * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (width > maxWidthPx) {
            widthMeasureSpec = MeasureSpec.makeMeasureSpec(maxWidthPx, MeasureSpec.EXACTLY);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }
}
