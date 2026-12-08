package com.soundup.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * Ambient background: deep space gradient, two soft color glows and a very
 * subtle dot grid. Shaders are built once per size, no per-frame animation.
 */
public class BackdropView extends View {

    private final Paint basePaint = new Paint();
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint vignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int width;
    private int height;
    private float[] dots;

    private Shader cyanGlow;
    private Shader violetGlow;
    private Shader bottomGlow;
    private Shader vignette;

    public BackdropView(Context context) {
        this(context, null);
    }

    public BackdropView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
        float density = getResources().getDisplayMetrics().density;
        dotPaint.setColor(0x0EFFFFFF);
        dotPaint.setStrokeWidth(1.4f * density);
        dotPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        width = w;
        height = h;

        basePaint.setShader(new LinearGradient(
                0, 0, w, h,
                new int[]{0xFF080B14, 0xFF05060B, 0xFF030409},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));

        cyanGlow = new RadialGradient(
                w * 0.08f, h * 0.06f, w * 0.95f,
                new int[]{0x3335E7E3, 0x1435E7E3, 0x0035E7E3},
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP);

        violetGlow = new RadialGradient(
                w * 0.98f, h * 0.18f, w * 0.85f,
                new int[]{0x3A8B5CF6, 0x148B5CF6, 0x008B5CF6},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP);

        bottomGlow = new RadialGradient(
                w * 0.5f, h * 1.02f, w * 0.8f,
                new int[]{0x1A0EA5B7, 0x080EA5B7, 0x000EA5B7},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP);

        vignette = new LinearGradient(
                0, h * 0.55f, 0, h,
                0x00000000, 0xB3030409, Shader.TileMode.CLAMP);

        float density = getResources().getDisplayMetrics().density;
        float spacing = 28f * density;
        int cols = (int) Math.ceil(w / spacing) + 1;
        int rows = (int) Math.ceil(h / spacing) + 1;
        dots = new float[cols * rows * 2];
        int index = 0;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                dots[index++] = col * spacing + (row % 2) * spacing * 0.5f;
                dots[index++] = row * spacing;
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawPaint(basePaint);

        if (width == 0 || height == 0) {
            return;
        }

        glowPaint.setShader(cyanGlow);
        canvas.drawRect(0, 0, width, height * 0.72f, glowPaint);

        glowPaint.setShader(violetGlow);
        canvas.drawRect(0, 0, width, height * 0.7f, glowPaint);

        glowPaint.setShader(bottomGlow);
        canvas.drawRect(0, height * 0.55f, width, height, glowPaint);

        if (dots != null) {
            canvas.drawPoints(dots, dotPaint);
        }

        vignettePaint.setShader(vignette);
        canvas.drawRect(0, height * 0.55f, width, height, vignettePaint);
    }
}
