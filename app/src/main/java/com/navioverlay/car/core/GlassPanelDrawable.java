package com.navioverlay.car.core;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

public final class GlassPanelDrawable extends Drawable {
    private final float radiusPx;
    private final float strokePx;
    private final int strokeColor;
    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int overallAlpha = 255;

    public GlassPanelDrawable(float radiusPx, float strokePx, int strokeColor) {
        this.radiusPx = Math.max(0f, radiusPx);
        this.strokePx = Math.max(0f, strokePx);
        this.strokeColor = strokeColor;
        basePaint.setStyle(Paint.Style.FILL);
        glowPaint.setStyle(Paint.Style.FILL);
        glossPaint.setStyle(Paint.Style.FILL);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(this.strokePx);
        strokePaint.setColor(strokeColor);
        updateAlpha();
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect bounds) {
        super.onBoundsChange(bounds);
        updateShaders();
    }

    @Override
    public void draw(Canvas canvas) {
        rect.set(getBounds());
        float inset = strokePx > 0f ? strokePx * 0.5f : 0f;
        rect.inset(inset, inset);
        if (rect.width() <= 0f || rect.height() <= 0f) return;

        canvas.drawRoundRect(rect, radiusPx, radiusPx, basePaint);
        canvas.drawRoundRect(rect, radiusPx, radiusPx, glowPaint);
        canvas.drawRoundRect(rect, radiusPx, radiusPx, glossPaint);
        if (strokePx > 0f) {
            canvas.drawRoundRect(rect, radiusPx, radiusPx, strokePaint);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        overallAlpha = Math.max(0, Math.min(255, alpha));
        updateAlpha();
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        basePaint.setColorFilter(colorFilter);
        glowPaint.setColorFilter(colorFilter);
        glossPaint.setColorFilter(colorFilter);
        strokePaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    private void updateShaders() {
        if (getBounds().isEmpty()) return;
        float left = getBounds().left;
        float top = getBounds().top;
        float right = getBounds().right;
        float bottom = getBounds().bottom;
        float width = Math.max(1f, right - left);
        float height = Math.max(1f, bottom - top);

        basePaint.setShader(new LinearGradient(
                left, top, left, bottom,
                new int[]{Color.argb(232, 24, 36, 53), Color.argb(210, 14, 24, 38)},
                null,
                Shader.TileMode.CLAMP
        ));

        glowPaint.setShader(new RadialGradient(
                left + width * 0.18f,
                top + height * 0.12f,
                Math.max(width, height) * 0.9f,
                new int[]{0x223A5878, 0x00000000},
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP
        ));

        glossPaint.setShader(new LinearGradient(
                left, top, left, top + height * 0.72f,
                new int[]{0x30FFFFFF, 0x10FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.42f, 1f},
                Shader.TileMode.CLAMP
        ));

        updateAlpha();
    }

    private void updateAlpha() {
        basePaint.setAlpha(scaleAlpha(232));
        glowPaint.setAlpha(scaleAlpha(58));
        glossPaint.setAlpha(scaleAlpha(48));
        strokePaint.setAlpha(scaleAlpha(Color.alpha(strokeColor)));
    }

    private int scaleAlpha(int sourceAlpha) {
        return Math.round(sourceAlpha * (overallAlpha / 255f));
    }
}
