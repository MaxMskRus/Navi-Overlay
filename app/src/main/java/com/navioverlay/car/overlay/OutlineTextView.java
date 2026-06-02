package com.navioverlay.car.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.util.AttributeSet;
import android.widget.TextView;
import com.navioverlay.car.core.Ui;

final class OutlineTextView extends TextView {
    private boolean outlineEnabled = false;
    private int outlineColor = 0xFF000000;
    private float outlineWidthPx = 0f;
    private float shadowRadiusPx = 0f;
    private float shadowDxPx = 0f;
    private float shadowDyPx = 0f;
    private int shadowColor = 0;

    public OutlineTextView(Context context) {
        super(context);
    }

    public OutlineTextView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public OutlineTextView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    void setOutlineStyle(boolean enabled, int color, int widthDp) {
        boolean nextEnabled = enabled && widthDp > 0;
        int nextColor = color;
        float nextWidthPx = nextEnabled ? Ui.dp(getContext(), widthDp) : 0f;
        if (outlineEnabled == nextEnabled && outlineColor == nextColor && Math.abs(outlineWidthPx - nextWidthPx) < 0.01f) {
            return;
        }
        outlineEnabled = nextEnabled;
        outlineColor = nextColor;
        outlineWidthPx = nextWidthPx;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (outlineEnabled && outlineWidthPx > 0f) {
            drawOutline(canvas);
        }
        super.onDraw(canvas);
    }

    @Override
    public void setShadowLayer(float radius, float dx, float dy, int color) {
        shadowRadiusPx = radius;
        shadowDxPx = dx;
        shadowDyPx = dy;
        shadowColor = color;
        super.setShadowLayer(radius, dx, dy, color);
    }

    private void drawOutline(Canvas canvas) {
        Layout layout = getLayout();
        CharSequence text = getText();
        if (layout == null || text == null || text.length() == 0) return;

        Paint paint = getPaint();
        Paint.Style oldStyle = paint.getStyle();
        Paint.Join oldJoin = paint.getStrokeJoin();
        float oldWidth = paint.getStrokeWidth();
        int oldColor = paint.getColor();

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(outlineWidthPx);
        paint.setColor(outlineColor);
        paint.clearShadowLayer();

        String plain = text.toString();
        int save = canvas.save();
        canvas.translate(getTotalPaddingLeft() - getScrollX(), getExtendedPaddingTop());
        for (int i = 0; i < layout.getLineCount(); i++) {
            int start = layout.getLineStart(i);
            int end = layout.getLineVisibleEnd(i);
            if (start >= end) continue;
            float x = layout.getLineLeft(i);
            int baseline = layout.getLineBaseline(i);
            canvas.drawText(plain, start, end, x, baseline, paint);
        }
        canvas.restoreToCount(save);

        paint.setStyle(oldStyle);
        paint.setStrokeJoin(oldJoin);
        paint.setStrokeWidth(oldWidth);
        paint.setColor(oldColor);
        super.setShadowLayer(shadowRadiusPx, shadowDxPx, shadowDyPx, shadowColor);
    }
}
