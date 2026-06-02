package com.navioverlay.car.ui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.widget.ScrollView;
import android.widget.TextView;

import com.navioverlay.car.core.Ui;

final class UiStyleHelper {
    private UiStyleHelper() {}

    static LayerDrawable appBackground(Activity activity) {
        GradientDrawable base = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF020612, 0xFF08111F, 0xFF0B1A27}
        );
        base.setCornerRadius(0f);

        GradientDrawable northernGlow = new GradientDrawable();
        northernGlow.setShape(GradientDrawable.RECTANGLE);
        northernGlow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        northernGlow.setGradientRadius(Ui.dp(activity, 420));
        northernGlow.setColors(new int[]{0x553BA7B8, 0x1A2B5D86, 0x002B5D86});
        northernGlow.setGradientCenter(0.18f, 0.08f);

        GradientDrawable southernGlow = new GradientDrawable();
        southernGlow.setShape(GradientDrawable.RECTANGLE);
        southernGlow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        southernGlow.setGradientRadius(Ui.dp(activity, 460));
        southernGlow.setColors(new int[]{0x4446C1A7, 0x18377AA0, 0x00377AA0});
        southernGlow.setGradientCenter(0.88f, 0.92f);

        GradientDrawable diagonalMist = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x102AE6FF, 0x0002E6FF, 0x1200FFC6}
        );
        diagonalMist.setCornerRadius(0f);

        return new LayerDrawable(new android.graphics.drawable.Drawable[]{
                base,
                northernGlow,
                southernGlow,
                diagonalMist
        });
    }

    static LayerDrawable glassPanelBg(Activity activity, int radius, int topColor, int bottomColor, int strokeColor, int innerGlowColor) {
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{topColor, bottomColor});
        base.setCornerRadius(Ui.dp(activity, radius));

        GradientDrawable gloss = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x22FFFFFF, 0x0DFFFFFF, 0x00FFFFFF});
        gloss.setCornerRadius(Ui.dp(activity, radius));

        GradientDrawable innerGlow = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{innerGlowColor, 0x00000000});
        innerGlow.setCornerRadius(Ui.dp(activity, radius));

        GradientDrawable stroke = new GradientDrawable();
        stroke.setColor(Color.TRANSPARENT);
        stroke.setCornerRadius(Ui.dp(activity, radius));
        stroke.setStroke(Ui.dp(activity, 1), strokeColor);

        return new LayerDrawable(new android.graphics.drawable.Drawable[]{base, innerGlow, gloss, stroke});
    }

    static LayerDrawable cardBg(Activity activity, int radius) {
        return glassPanelBg(activity, radius, 0xD3182435, 0xC9101827, 0x508FB6D9, 0x22223A57);
    }

    static LayerDrawable rowBg(Activity activity, int radius) {
        return glassPanelBg(activity, radius, 0xCC172231, 0xC3121A28, 0x3DA8C7E6, 0x14283A55);
    }

    static LayerDrawable menuBg(Activity activity, int radius) {
        return glassPanelBg(activity, radius, 0xCC1A2738, 0xC4121C2B, 0x42A7C9E8, 0x16324860);
    }

    static LayerDrawable buttonBg(Activity activity, int radius) {
        return glassPanelBg(activity, radius, 0xC61A2536, 0xBA131C2A, 0x46AACBEA, 0x182C425C);
    }

    static LayerDrawable insetStatusBg(Activity activity, int radius) {
        return glassPanelBg(activity, radius, 0xF00A1020, 0xE5080D18, 0x2D86B3D7, 0x12172B40);
    }

    static LayerDrawable inputBg(Activity activity, int radius) {
        return glassPanelBg(activity, radius, 0xB30D1524, 0xAB0A101B, 0x367D9BBB, 0x0E233B57);
    }

    static LayerDrawable choiceBg(Activity activity, int radius, boolean selected, int accentColor) {
        return glassPanelBg(
                activity,
                radius,
                selected ? 0xD3203047 : 0xC6192434,
                selected ? 0xCB151F2D : 0xBD121B29,
                selected ? withAlpha(accentColor, 0xE6) : 0x2E8AA7C5,
                selected ? withAlpha(accentColor, 0x22) : 0x14283A55
        );
    }

    static LayerDrawable accentButtonBg(Activity activity, int left, int right, int radius) {
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{left, right});
        base.setCornerRadius(Ui.dp(activity, radius));

        GradientDrawable gloss = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x40FFFFFF, 0x10FFFFFF, 0x00FFFFFF});
        gloss.setCornerRadius(Ui.dp(activity, radius));

        GradientDrawable stroke = new GradientDrawable();
        stroke.setColor(Color.TRANSPARENT);
        stroke.setCornerRadius(Ui.dp(activity, radius));
        stroke.setStroke(Ui.dp(activity, 1), 0x55F5FBFF);

        return new LayerDrawable(new android.graphics.drawable.Drawable[]{base, gloss, stroke});
    }

    static int lighten(int color, int amount) {
        int a = Color.alpha(color);
        int r = Math.min(255, Color.red(color) + amount);
        int g = Math.min(255, Color.green(color) + amount);
        int b = Math.min(255, Color.blue(color) + amount);
        return Color.argb(a, r, g, b);
    }

    static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }

    static void styleScrollView(ScrollView scrollView) {
        if (scrollView == null) return;
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setHorizontalScrollBarEnabled(false);
        scrollView.setScrollbarFadingEnabled(true);
        scrollView.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
    }

    static void styleScrollableText(TextView textView) {
        if (textView == null) return;
        textView.setVerticalScrollBarEnabled(false);
        textView.setHorizontalScrollBarEnabled(false);
        textView.setScrollbarFadingEnabled(true);
        textView.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
    }
}
