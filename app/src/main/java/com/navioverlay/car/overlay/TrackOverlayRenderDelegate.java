package com.navioverlay.car.overlay;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.navioverlay.car.core.OverlayFonts;
import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Ui;

final class TrackOverlayRenderDelegate {
    private TrackOverlayRenderDelegate() {}

    static void showOrUpdateOnMain(Context c, String title, String artist, Bitmap albumArt, boolean forceRestartTimer, int overrideHideMs, boolean testMode) {
        if (TrackOverlayManager.isTestModeActive() && !testMode) return;
        if (!testMode && TrackOverlayManager.albumArtTemporaryHideUntilAt > SystemClock.uptimeMillis()) return;
        if (!testMode && TrackOverlayManager.isReverseBlocked(c)) {
            TrackOverlayManager.hideForReverseOnMain(c);
            return;
        }
        TrackOverlayManager.lastAppContext = c.getApplicationContext();
        Prefs p = new Prefs(c);
        if (TrackOverlayManager.wm == null) {
            TrackOverlayManager.wm = (android.view.WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        }
        if (TrackOverlayManager.wm == null) return;
        boolean wasVisible = TrackOverlayManager.panelView != null && TrackOverlayManager.panelView.getVisibility() == LinearLayout.VISIBLE;
        String nextText = TrackOverlayManager.format(title, artist, p);
        boolean sameTextAsRendered = nextText.equals(TrackOverlayManager.lastRenderedText);
        boolean sameAlbumArt = OverlayRenderHelper.sameBitmap(TrackOverlayManager.lastAlbumArt, albumArt);

        boolean newlyCreated = false;
        if (TrackOverlayManager.overlayView == null
                || TrackOverlayManager.panelView == null
                || TrackOverlayManager.lineView == null
                || TrackOverlayManager.contentRow == null) {
            createOverlayViews(c);
            newlyCreated = true;
        }

        boolean controlsNeedUpdate = TrackOverlayManager.controlsVisible != p.featureControls();
        boolean designChanged = TrackOverlayManager.lastDesign != p.designPreset();
        boolean positionSettingsChanged = TrackOverlayManager.currentParams == null
                || p.customPosition() != TrackOverlayManager.lastAppliedCustomPosition
                || p.position() != TrackOverlayManager.lastAppliedPosition
                || p.paddingX() != TrackOverlayManager.lastAppliedOffsetX
                || p.paddingY() != TrackOverlayManager.lastAppliedOffsetY;

        if (newlyCreated || TrackOverlayManager.currentParams == null || positionSettingsChanged) {
            TrackOverlayManager.currentParams = TrackOverlayManager.params(c, p);
            TrackOverlayManager.lastAppliedCustomPosition = p.customPosition();
            TrackOverlayManager.lastAppliedPosition = p.position();
            TrackOverlayManager.lastAppliedOffsetX = p.paddingX();
            TrackOverlayManager.lastAppliedOffsetY = p.paddingY();
        }

        String text = nextText;
        if (testMode) {
            TrackOverlayManager.testModeUntilAt = SystemClock.uptimeMillis() + Math.max(500, overrideHideMs);
        } else if (!TrackOverlayManager.isTestModeActive()) {
            TrackOverlayManager.testModeUntilAt = 0L;
        }
        boolean keepVolumeDim = p.featureVolumeDim()
                && (TrackOverlayManager.volumeDimUntilAt > SystemClock.uptimeMillis()
                || com.navioverlay.car.services.ForegroundState.isVolumeUiActive());
        boolean keepRadarDim = p.featureRadarDim()
                && com.navioverlay.car.services.ForegroundState.isRadarAppPackage(
                com.navioverlay.car.services.ForegroundState.get());
        TrackOverlayManager.contentSoftHidden = false;
        TrackOverlayManager.h.removeCallbacks(TrackOverlayManager.collapseHiddenHostTask);
        TrackOverlayManager.panelView.setVisibility(LinearLayout.VISIBLE);
        TrackOverlayManager.panelView.setAlpha(1f);
        TrackOverlayManager.applyContentDimAlpha((keepVolumeDim || keepRadarDim) ? 0.18f : 1f);
        TrackOverlayManager.setOverlayTouchThrough(false);
        TrackOverlayManager.setOverlayCollapsedFootprint(false);
        applyAlbumArt(c, p, albumArt);
        applyStyle(p);
        if (controlsNeedUpdate || designChanged) updateControlsVisibility(c, p);
        else if (p.featureControls()) {
            TrackOverlayManager.controlsRow.setVisibility(LinearLayout.VISIBLE);
            TrackOverlayManager.applyControlsLayout(c, p);
        } else if (TrackOverlayManager.controlsRow != null) {
            TrackOverlayManager.controlsRow.setVisibility(LinearLayout.GONE);
        }
        TrackOverlayManager.applyTrackText(p, title, artist);
        TrackOverlayManager.lastRenderedText = text;
        updateSeekBarVisibility(c, p);
        int panelWidth = applySmartTextLayout(c, p, text);
        YandexMusicReactionOverlayHelper.update(c, p, panelWidth, TrackOverlayManager.currentParams == null ? panelWidth : TrackOverlayManager.currentParams.width);
        YandexMusicReactionOverlayHelper.applyDimMirror(c, (keepVolumeDim || keepRadarDim) ? 0.18f : 1f);
        if (p.featureSeekBar() && (p.displayWhilePlaying() || testMode)) {
            scheduleSeekProgressUpdates(c, true);
        }
        scheduleAlbumArtRefreshIfNeeded(c, p, albumArt);

        try {
            if (newlyCreated || !TrackOverlayManager.hostAttached) {
                TrackOverlayManager.wm.addView(TrackOverlayManager.overlayView, TrackOverlayManager.currentParams);
                TrackOverlayManager.hostAttached = true;
            } else {
                TrackOverlayManager.wm.updateViewLayout(TrackOverlayManager.overlayView, TrackOverlayManager.currentParams);
            }
        } catch (Exception e) {
            TrackOverlayManager.hardResetOverlay();
            return;
        }

        TrackOverlayManager.lastTitle = title;
        TrackOverlayManager.lastArtist = artist;
        TrackOverlayManager.lastAlbumArt = albumArt;
        if (p.featureSoftRecoverySystemWindows()) {
            long now = SystemClock.uptimeMillis();
            if (testMode) {
                TrackOverlayManager.sessionContinuous = false;
                TrackOverlayManager.sessionVisibleUntilAt = now + Math.max(500, overrideHideMs);
            } else if (p.displayWhilePlaying()) {
                TrackOverlayManager.sessionContinuous = true;
                TrackOverlayManager.sessionVisibleUntilAt = Long.MAX_VALUE;
            } else if (forceRestartTimer) {
                TrackOverlayManager.sessionContinuous = false;
                TrackOverlayManager.sessionVisibleUntilAt = now + Math.max(0, overrideHideMs);
            } else if (!wasVisible || !sameTextAsRendered || !sameAlbumArt) {
                TrackOverlayManager.sessionContinuous = false;
                TrackOverlayManager.sessionVisibleUntilAt = now + Math.max(0, p.displayMs());
            }
        }
        boolean pauseHoldModeActive = TrackOverlayManager.isPauseHoldModeActive(p);
        if (pauseHoldModeActive) {
            TrackOverlayManager.pauseAutoHideForPauseOnMain();
        } else if (forceRestartTimer) {
            TrackOverlayManager.restartHideTimerForMs(Math.max(0, overrideHideMs));
        } else if (!wasVisible || !sameTextAsRendered || !sameAlbumArt) {
            TrackOverlayManager.restartHideTimer(p);
        }
    }

    static void createOverlayViews(Context c) {
        TrackOverlayViewFactory.createOverlayViews(c);
    }

    static void ensureNormalLayout() {
        TrackOverlayViewFactory.ensureNormalLayout();
    }

    static void ensureSpecialFixedLayout() {
        TrackOverlayViewFactory.ensureSpecialFixedLayout();
    }

    static void applyAlbumArt(Context c, Prefs p, Bitmap albumArt) {
        TrackOverlayViewFactory.applyAlbumArt(c, p, albumArt);
    }

    static int estimateExpandedFixedAlbumArtPx(Context c, Prefs p, int textSize, int fallbackPx) {
        int widthPx = p.fixedWindowWidth();
        if (widthPx <= 0) {
            DisplayMetrics dm = TrackOverlayManager.getRealDisplayMetrics(c);
            int screenWidth = Math.max(dm.widthPixels, Ui.dp(c, 320));
            int screenHeight = Math.max(dm.heightPixels, Ui.dp(c, 320));
            boolean landscape = screenWidth > screenHeight;
            int edgeMargin = Ui.dp(c, landscape ? 12 : 16);
            int maxWindowWidth = Math.max(Ui.dp(c, 220), screenWidth - edgeMargin * 2);
            float widthFactor = landscape ? 0.74f : 0.86f;
            widthPx = Math.max(Ui.dp(c, 150), Math.min(maxWindowWidth, Math.round(maxWindowWidth * widthFactor)));
        }
        float sizeScale = p.controlsSize() == Prefs.CONTROLS_SIZE_SMALL ? 0.88f : (p.controlsSize() == Prefs.CONTROLS_SIZE_LARGE ? 1.16f : 1f);
        int buttonBaseDp = Math.max(34, Math.min(76, Math.round(textSize * 1.66f * sizeScale)));
        int buttonHeightPx = Ui.dp(c, buttonBaseDp);
        int controlsVerticalGapPx = Ui.dp(c, Math.max(8, Math.min(18, Math.round(textSize * 0.45f))));
        int controlsBlockPx = buttonHeightPx + controlsVerticalGapPx * 2;
        int contentBlockPx = Ui.dp(c, Math.max(34, Math.min(108, Math.round(textSize * 2.35f))));
        int widthDrivenPx = Math.round(widthPx * 0.18f);
        int targetPx = Math.max(fallbackPx, Math.max(widthDrivenPx, contentBlockPx + controlsBlockPx - Ui.dp(c, 18)));
        int maxPx = Math.min(Ui.dp(c, 170), Math.round(widthPx * 0.24f));
        return Math.max(fallbackPx, Math.min(maxPx, targetPx));
    }

    static void scheduleAlbumArtRefreshIfNeeded(Context c, Prefs p, Bitmap rawAlbumArt) {
        TrackOverlayViewFactory.scheduleAlbumArtRefreshIfNeeded(c, p, rawAlbumArt);
    }

    static void refreshAlbumArtOnMain() {
        TrackOverlayViewFactory.refreshAlbumArtOnMain();
    }

    static void applyStyle(Prefs p) {
        if (TrackOverlayManager.panelView == null || TrackOverlayManager.lineView == null || TrackOverlayManager.contentRow == null) return;
        int design = p.designPreset();
        int bg = p.bgColor();
        int stroke = p.borderColor();
        int strokeWidth = Math.max(0, p.borderWidth());
        int corner = p.corner();
        int px = 20;
        int py = 14;
        int textSize = p.textSize();
        boolean seekVisible = p.featureSeekBar() && p.displayWhilePlaying();
        float letterSpacing = 0f;
        int effectiveStroke = stroke;
        int effectiveStrokeWidth = strokeWidth;
        if (design == 1) {
            bg = 0xE6070A10;
            effectiveStroke = withAlpha(stroke, 0x66);
            effectiveStrokeWidth = Math.max(0, strokeWidth - 1);
            corner = Math.max(8, corner / 2);
            px = Math.max(10, px - 7);
            py = Math.max(6, py - 6);
            letterSpacing = 0.02f;
        } else if (design == 2) {
            bg = 0xE4182435;
            effectiveStroke = withAlpha(stroke, 0xAA);
            effectiveStrokeWidth = Math.max(1, strokeWidth);
            corner = Math.max(14, corner);
            letterSpacing = 0.012f;
        } else if (design == 3) {
            bg = 0xF0060C14;
            effectiveStroke = stroke;
            effectiveStrokeWidth = Math.max(2, strokeWidth + 2);
            corner = Math.max(14, corner);
            px = Math.max(26, px + 6);
            py = Math.max(14, py);
            letterSpacing = 0.03f;
        } else if (design == 4) {
            bg = 0xF0243146;
            effectiveStroke = withAlpha(stroke, 0xAA);
            effectiveStrokeWidth = Math.max(1, strokeWidth + 1);
            corner = Math.max(26, corner + 8);
            px = Math.max(24, px + 8);
            py = Math.max(16, py + 3);
        } else if (design == 5) {
            bg = 0xFA020304;
            effectiveStroke = stroke;
            effectiveStrokeWidth = Math.max(3, strokeWidth + 2);
            corner = Math.max(10, corner - 3);
            px = Math.max(18, px);
            py = Math.max(12, py - 1);
            letterSpacing = 0.01f;
        } else if (design == 6) {
            bg = 0xF0131B2C;
            effectiveStroke = stroke;
            effectiveStrokeWidth = Math.max(2, strokeWidth + 1);
            corner = Math.max(38, corner + 18);
            px = Math.max(30, px + 14);
            py = Math.max(11, py - 3);
            letterSpacing = 0.02f;
        } else if (design == 7) {
            bg = 0xF0181A20;
            effectiveStroke = stroke;
            effectiveStrokeWidth = Math.max(2, strokeWidth + 1);
            corner = Math.max(18, corner + 2);
            px = Math.max(28, px + 10);
            py = Math.max(18, py + 4);
            letterSpacing = 0.025f;
        } else if (design == 9) {
            bg = 0xEE111A2B;
            effectiveStroke = stroke;
            effectiveStrokeWidth = Math.max(2, strokeWidth + 1);
            corner = Math.max(40, corner + 22);
            px = Math.max(34, px + 18);
            py = Math.max(26, py + 12);
            letterSpacing = 0.03f;
        }
        int topPad = py;
        int bottomPad = py;
        if (seekVisible) {
            topPad = Math.max(10, py - 2);
            bottomPad = Math.max(8, py - 4);
        }
        Ui.pad(TrackOverlayManager.panelView, px, topPad, px, bottomPad);
        TrackOverlayManager.applyPanelBackground(TrackOverlayManager.panelView.getContext(), bg, effectiveStrokeWidth, effectiveStroke, corner, TrackOverlayManager.effectiveWindowAlphaPercent(p), design);
        TrackOverlayManager.panelView.setAlpha(1f);
        TrackOverlayManager.lineView.setTextSize(textSize);
        TrackOverlayManager.lineView.setTypeface(OverlayFonts.resolve(TrackOverlayManager.panelView.getContext(), p.textFont(), p.textBold()));
        TrackOverlayManager.lineView.getPaint().setFakeBoldText(p.textBold());
        TrackOverlayManager.lineView.setLetterSpacing(letterSpacing);
        TrackOverlayManager.lineView.setOutlineStyle(p.textOutlineEnabled(), p.textOutlineColor(), p.textOutlineWidth());
        applyPresetTextEffects(p, design, p.titleColor());
        TrackOverlayManager.applyTrackText(p, TrackOverlayManager.lastTitle, TrackOverlayManager.lastArtist);
        updateSeekBarVisibility(TrackOverlayManager.panelView.getContext().getApplicationContext(), p);
        boolean coverVisible = TrackOverlayManager.albumArtView != null && TrackOverlayManager.albumArtView.getVisibility() == ImageView.VISIBLE;
        boolean specialLayout = coverVisible && TrackOverlayManager.shouldUseExpandedFixedAlbumArt(p);
        TrackOverlayManager.lineView.setGravity(coverVisible ? (specialLayout ? (Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL) : (Gravity.START | Gravity.CENTER_VERTICAL)) : TrackOverlayManager.resolveTextGravity(p, false, false));
        TrackOverlayManager.lineView.setIncludeFontPadding(true);
        applyAlbumArtFrameStyle(TrackOverlayManager.panelView.getContext(), design, textSize, effectiveStroke);
        if (coverVisible) {
            TrackOverlayManager.lineView.setLineSpacing(Ui.dp(TrackOverlayManager.panelView.getContext(), Math.max(1, Math.min(8, Math.round(textSize * 0.14f)))), 1.0f);
            int contentMinHeight = Ui.dp(TrackOverlayManager.panelView.getContext(), Math.max(34, Math.min(108, Math.round(textSize * (seekVisible ? 2.15f : 2.6f)))));
            TrackOverlayManager.contentRow.setMinimumHeight(contentMinHeight);
            int verticalInset = Ui.dp(TrackOverlayManager.panelView.getContext(), Math.max(0, Math.min(6, Math.round(textSize * (seekVisible ? 0.06f : 0.12f)))));
            TrackOverlayManager.contentRow.setPadding(0, verticalInset, 0, verticalInset);
        } else {
            TrackOverlayManager.lineView.setLineSpacing(0f, 1.0f);
            TrackOverlayManager.contentRow.setMinimumHeight(0);
            TrackOverlayManager.contentRow.setPadding(0, 0, 0, 0);
        }
        TrackOverlayManager.lastDesign = design;
    }

    static void applyPresetTextEffects(Prefs p, int design, int textColor) {
        if (TrackOverlayManager.lineView == null) return;
        TrackOverlayManager.lineView.setShadowLayer(0f, 0f, 0f, 0);
        if (!p.textShadow()) return;
        if (design == 2) TrackOverlayManager.lineView.setShadowLayer(10f, 0f, 1.5f, 0x663E5878);
        else if (design == 3) TrackOverlayManager.lineView.setShadowLayer(10f, 0f, 1.5f, 0x9900D5FF);
        else if (design == 4) TrackOverlayManager.lineView.setShadowLayer(8f, 0f, 2f, 0x66263245);
        else if (design == 5) TrackOverlayManager.lineView.setShadowLayer(12f, 0f, 2.5f, 0xDD000000);
        else if (design == 6) TrackOverlayManager.lineView.setShadowLayer(10f, 0f, 1.5f, 0x8895B8FF);
        else if (design == 7) TrackOverlayManager.lineView.setShadowLayer(11f, 0f, 1.5f, 0x99D9C27A);
        else if (design == 9) TrackOverlayManager.lineView.setShadowLayer(12f, 0f, 1.5f, 0x888BE9FD);
        else if (design == 1) TrackOverlayManager.lineView.setShadowLayer(6f, 0f, 1.5f, 0x66000000);
        else TrackOverlayManager.lineView.setShadowLayer(8f, 0f, 2f, 0xAA000000);
    }

    static void applyAlbumArtFrameStyle(Context c, int design, int textSize, int strokeColor) {
        if (TrackOverlayManager.albumArtView == null || TrackOverlayManager.albumArtView.getVisibility() != ImageView.VISIBLE) return;
        int radius = Math.max(12, Math.min(24, Math.round(textSize * 0.55f)));
        int bg = 0x22141B2A;
        int stroke = 0x44FFFFFF;
        int width = 1;
        if (design == 1) {
            bg = 0x14000000;
            stroke = withAlpha(strokeColor, 0x55);
            width = 0;
        } else if (design == 2) {
            bg = 0x22344C66;
            stroke = withAlpha(strokeColor, 0xBB);
            width = 1;
        } else if (design == 3) {
            bg = 0x2200D5FF;
            stroke = strokeColor;
            width = 2;
        } else if (design == 4) {
            bg = 0x33EAF2FF;
            stroke = withAlpha(strokeColor, 0xAA);
            width = 1;
            radius += 3;
        } else if (design == 5) {
            bg = 0x22000000;
            stroke = strokeColor;
            width = 2;
        } else if (design == 6) {
            bg = 0x225E7EC0;
            stroke = strokeColor;
            width = 2;
            radius += 8;
        } else if (design == 7) {
            bg = 0x22D9C27A;
            stroke = strokeColor;
            width = 2;
            radius += 2;
        } else if (design == 9) {
            bg = 0x228BE9FD;
            stroke = strokeColor;
            width = 2;
            radius += 8;
        } else {
            stroke = (strokeColor & 0x00FFFFFF) | 0x66FFFFFF;
        }
        TrackOverlayManager.albumArtView.setBackground(Ui.stroke(bg, width, stroke, radius, c));
    }

    static void updateControlsVisibility(Context c, Prefs p) {
        if (TrackOverlayManager.controlsRow == null) return;
        TrackOverlayManager.controlsVisible = p.featureControls();
        TrackOverlayManager.controlsRow.setVisibility(TrackOverlayManager.controlsVisible ? LinearLayout.VISIBLE : LinearLayout.GONE);
        if (TrackOverlayManager.controlsVisible) MediaControlsLayoutHelper.applyControlsLayout(c, p, TrackOverlayManager.controlsRow);
    }

    static void updateSeekBarVisibility(Context c, Prefs p) {
        TrackOverlaySeekDelegate.updateSeekBarVisibility(c, p);
    }

    static void applySeekBarColors(Prefs p) {
        TrackOverlaySeekDelegate.applySeekBarColors(p);
    }

    static void scheduleSeekProgressUpdates(Context c, boolean immediate) {
        TrackOverlaySeekDelegate.scheduleSeekProgressUpdates(c, immediate);
    }

    static void updateSeekProgressOnMain() {
        TrackOverlaySeekDelegate.updateSeekProgressOnMain();
    }

    static void trySeekCurrentPosition(int progress) {
        TrackOverlaySeekDelegate.trySeekCurrentPosition(progress);
    }

    static int applySmartTextLayout(Context c, Prefs p, String text) {
        if (TrackOverlayManager.lineView == null || TrackOverlayManager.currentParams == null) return 0;
        DisplayMetrics dm = TrackOverlayManager.getRealDisplayMetrics(c);
        int screenWidth = Math.max(dm.widthPixels, Ui.dp(c, 320));
        int screenHeight = Math.max(dm.heightPixels, Ui.dp(c, 320));
        boolean landscape = screenWidth > screenHeight;
        int edgeMargin = Ui.dp(c, landscape ? 12 : 16);
        int maxWindowWidth = Math.max(Ui.dp(c, 220), screenWidth - edgeMargin * 2);
        int minWindowWidth = Ui.dp(c, 150);
        int sideReserve = YandexMusicReactionOverlayHelper.sideReserveWidthPx(c, p);
        int maxPanelWidth = Math.max(minWindowWidth, maxWindowWidth - sideReserve);
        int horizontalPadding = Math.max(0, p.paddingX() * 2);
        int measureSafety = Ui.dp(c, 18);
        boolean coverVisible = TrackOverlayManager.albumArtView != null && TrackOverlayManager.albumArtView.getVisibility() == ImageView.VISIBLE;
        boolean fixedWindow = p.featureFixedWindow();
        boolean specialLayout = coverVisible && TrackOverlayManager.shouldUseExpandedFixedAlbumArt(p);
        int artWidth = coverVisible && TrackOverlayManager.albumArtView.getLayoutParams() != null ? TrackOverlayManager.albumArtView.getLayoutParams().width : 0;
        int artGap = coverVisible ? Ui.dp(c, Math.max(10, Math.min(18, Math.round(Math.max(1, p.textSize()) * 0.42f)))) : 0;
        int fixedTextRightInset = fixedWindow ? Ui.dp(c, coverVisible ? 10 : 12) : 0;
        int maxTextWidth = Math.max(Ui.dp(c, 80), maxPanelWidth - horizontalPadding - measureSafety - artWidth - artGap);

        String safeText = text == null ? "" : text.trim();
        float measuredTextWidth = TrackOverlayManager.lineView.getPaint().measureText(safeText);
        boolean fitsOneLine = measuredTextWidth <= maxTextWidth;
        int targetWidth;
        int maxLines = landscape ? 2 : 3;

        TrackOverlayManager.lineView.setMinWidth(0);
        cancelMarquee();
        TrackOverlayManager.lineView.setScrollX(0);
        TrackOverlayManager.lineView.setHorizontallyScrolling(fixedWindow);
        TrackOverlayManager.lineView.setGravity(coverVisible ? (specialLayout ? (Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL) : (Gravity.START | Gravity.CENTER_VERTICAL)) : TrackOverlayManager.resolveTextGravity(p, false, fixedWindow));
        TrackOverlayManager.lineView.setIncludeFontPadding(true);
        TrackOverlayManager.lineView.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY);
        TrackOverlayManager.lineView.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);

        if (fixedWindow) {
            float widthFactor = landscape ? (coverVisible ? 0.74f : 0.68f) : (coverVisible ? 0.86f : 0.78f);
            int defaultWidth = Math.max(minWindowWidth, Math.min(maxPanelWidth, Math.round(maxPanelWidth * widthFactor)));
            int savedWidth = p.fixedWindowWidth();
            targetWidth = Math.max(minWindowWidth, Math.min(maxPanelWidth, savedWidth > 0 ? savedWidth : defaultWidth));
            TrackOverlayManager.lineView.setSingleLine(true);
            TrackOverlayManager.lineView.setMaxLines(1);
            TrackOverlayManager.lineView.setEllipsize(null);
            TrackOverlayManager.lineView.setMarqueeRepeatLimit(0);
        } else if (fitsOneLine) {
            TrackOverlayManager.lineView.setHorizontallyScrolling(false);
            TrackOverlayManager.lineView.setSingleLine(true);
            TrackOverlayManager.lineView.setMaxLines(1);
            TrackOverlayManager.lineView.setEllipsize(null);
            TrackOverlayManager.lineView.setMarqueeRepeatLimit(0);
            targetWidth = (int) Math.ceil(measuredTextWidth) + horizontalPadding + measureSafety + artWidth + artGap;
            targetWidth = Math.max(minWindowWidth, Math.min(maxPanelWidth, targetWidth));
        } else {
            TrackOverlayManager.lineView.setHorizontallyScrolling(false);
            TrackOverlayManager.lineView.setSingleLine(false);
            TrackOverlayManager.lineView.setMaxLines(maxLines);
            TrackOverlayManager.lineView.setEllipsize(TextUtils.TruncateAt.END);
            TrackOverlayManager.lineView.setMarqueeRepeatLimit(0);
            targetWidth = maxPanelWidth;
        }

        if (p.featureControls()) {
            float sizeScale = p.controlsSize() == Prefs.CONTROLS_SIZE_SMALL ? 0.88f : (p.controlsSize() == Prefs.CONTROLS_SIZE_LARGE ? 1.16f : 1f);
            float spacingScale = p.controlsSpacing() == Prefs.CONTROLS_SPACING_COMPACT ? 0.78f : (p.controlsSpacing() == Prefs.CONTROLS_SPACING_WIDE ? 1.38f : 1f);
            int buttonBaseDp = Math.max(34, Math.min(76, Math.round(Math.max(1, p.textSize()) * 1.66f * sizeScale)));
            int buttonWidthDp = p.controlsShape() == Prefs.CONTROLS_SHAPE_RECT ? Math.round(buttonBaseDp * 1.38f) : buttonBaseDp;
            int controlSideMargin = Math.max(4, Math.min(18, Math.round(Math.max(1, p.textSize()) * 0.34f * spacingScale)));
            targetWidth = Math.max(targetWidth, Ui.dp(c, buttonWidthDp * 3 + controlSideMargin * 6 + 24));
        }
        int totalWidth = Math.max(targetWidth, Math.min(maxWindowWidth, targetWidth + sideReserve));
        TrackOverlayManager.currentParams.width = totalWidth;
        TrackOverlayManager.currentParams.height = android.view.WindowManager.LayoutParams.WRAP_CONTENT;

        try {
            TrackOverlayManager.overlayView.setMinimumWidth(0);
            TrackOverlayManager.panelView.setMinimumWidth(0);
            TrackOverlayManager.panelView.setMinimumWidth(targetWidth);
            LinearLayout.LayoutParams panelLp = (LinearLayout.LayoutParams) TrackOverlayManager.panelView.getLayoutParams();
            if (panelLp == null) panelLp = new LinearLayout.LayoutParams(targetWidth, -2);
            panelLp.width = targetWidth;
            panelLp.height = -2;
            TrackOverlayManager.panelView.setLayoutParams(panelLp);
            int textWidth = Math.max(Ui.dp(c, 80), targetWidth - horizontalPadding - artWidth - artGap - fixedTextRightInset);
            LinearLayout.LayoutParams textLp = (LinearLayout.LayoutParams) TrackOverlayManager.lineView.getLayoutParams();
            if (textLp == null) {
                textLp = new LinearLayout.LayoutParams(textWidth, -2);
            } else {
                textLp.width = textWidth;
                textLp.height = -2;
                textLp.weight = 0f;
            }
            TrackOverlayManager.lineView.setLayoutParams(textLp);
            TrackOverlayManager.lineView.setMaxWidth(textWidth);
            TrackOverlayManager.lineView.setMinWidth(0);
            TrackOverlayManager.lineView.setMinimumWidth(0);
            TrackOverlayManager.lineView.setPadding(0, 0, fixedTextRightInset, 0);
            if (TrackOverlayManager.seekContainer != null) {
                LinearLayout.LayoutParams seekLp = (LinearLayout.LayoutParams) TrackOverlayManager.seekContainer.getLayoutParams();
                if (seekLp == null) seekLp = new LinearLayout.LayoutParams(-1, -2);
                seekLp.width = -1;
                TrackOverlayManager.seekContainer.setLayoutParams(seekLp);
                TrackOverlayManager.seekContainer.setPadding(0, TrackOverlayManager.seekContainer.getPaddingTop(), 0, TrackOverlayManager.seekContainer.getPaddingBottom());
            }
            TrackOverlayManager.panelView.requestLayout();
            TrackOverlayManager.overlayView.requestLayout();
            if (fixedWindow) {
                applyFixedWindowTextBehavior(textWidth, measuredTextWidth);
            } else {
                TrackOverlayManager.lineView.setGravity(coverVisible ? (specialLayout ? (Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL) : (Gravity.START | Gravity.CENTER_VERTICAL)) : TrackOverlayManager.resolveTextGravity(p, false, false));
            }
        } catch (Exception ignored) {}
        TrackOverlayManager.keepWindowInsideScreen(c, screenWidth, screenHeight, totalWidth);
        return targetWidth;
    }

    static void applyFixedWindowTextBehavior(int textWidth, float measuredTextWidth) {
        if (TrackOverlayManager.lineView == null) return;
        int visibleWidth = Math.max(1, textWidth - TrackOverlayManager.lineView.getPaddingLeft() - TrackOverlayManager.lineView.getPaddingRight());
        int overflow = Math.max(0, (int) Math.ceil(measuredTextWidth - visibleWidth));
        if (overflow <= 0) {
            TrackOverlayManager.lineView.setGravity(Gravity.CENTER);
            TrackOverlayManager.lineView.setScrollX(0);
            return;
        }
        TrackOverlayManager.lineView.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        TrackOverlayManager.lineView.setScrollX(0);
        TrackOverlayManager.lineView.post(() -> startMarquee(overflow));
    }

    static void startMarquee(int overflow) {
        if (TrackOverlayManager.lineView == null || overflow <= 0) return;
        cancelMarquee();
        Prefs prefs = TrackOverlayManager.lastAppContext == null ? null : new Prefs(TrackOverlayManager.lastAppContext);
        long startDelay = prefs != null && prefs.marqueeStartDelayEnabled() ? prefs.marqueeStartDelayMs() : 700L;
        long speedFactorMs = 22L;
        if (prefs != null) {
            if (prefs.marqueeSpeed() == Prefs.MARQUEE_SPEED_SLOW) speedFactorMs = 30L;
            else if (prefs.marqueeSpeed() == Prefs.MARQUEE_SPEED_FAST) speedFactorMs = 16L;
            else if (prefs.marqueeSpeed() == Prefs.MARQUEE_SPEED_VERY_FAST) speedFactorMs = 12L;
        }
        TrackOverlayManager.marqueeAnimator = ObjectAnimator.ofInt(TrackOverlayManager.lineView, "scrollX", 0, overflow);
        TrackOverlayManager.marqueeAnimator.setDuration(Math.max(2400L, overflow * speedFactorMs));
        TrackOverlayManager.marqueeAnimator.setStartDelay(startDelay);
        TrackOverlayManager.marqueeAnimator.setRepeatCount(ObjectAnimator.INFINITE);
        TrackOverlayManager.marqueeAnimator.setRepeatMode(ObjectAnimator.REVERSE);
        TrackOverlayManager.marqueeAnimator.setInterpolator(new LinearInterpolator());
        TrackOverlayManager.marqueeAnimator.start();
    }

    private static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }

    static void cancelMarquee() {
        if (TrackOverlayManager.marqueeAnimator != null) {
            TrackOverlayManager.marqueeAnimator.cancel();
            TrackOverlayManager.marqueeAnimator = null;
        }
    }
}
