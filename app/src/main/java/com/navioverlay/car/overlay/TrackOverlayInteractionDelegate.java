package com.navioverlay.car.overlay;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.SystemClock;
import android.view.Display;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Ui;
import com.navioverlay.car.services.ForegroundState;

final class TrackOverlayInteractionDelegate {
    private TrackOverlayInteractionDelegate() {}

    static boolean canUseAlbumArtActions(Context c) {
        if (c == null || TrackOverlayManager.albumArtView == null) return false;
        if (TrackOverlayManager.contentSoftHidden) return false;
        Prefs prefs = new Prefs(c.getApplicationContext());
        return prefs.featureAlbumArt()
                && !prefs.featureControls()
                && TrackOverlayManager.albumArtView.getVisibility() == ImageView.VISIBLE
                && TrackOverlayManager.lastTrackSnapshot != null
                && !TrackOverlayManager.clean(TrackOverlayManager.lastTrackSnapshot.sourcePackage).isEmpty();
    }

    static boolean handleAlbumArtTouch(Context c, MotionEvent event) {
        if (!canUseAlbumArtActions(c)) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                TrackOverlayManager.albumArtDownX = event.getRawX();
                TrackOverlayManager.albumArtDownY = event.getRawY();
                return true;
            case MotionEvent.ACTION_UP:
                float dx = event.getRawX() - TrackOverlayManager.albumArtDownX;
                float dy = event.getRawY() - TrackOverlayManager.albumArtDownY;
                if (Math.abs(dx) > TrackOverlayManager.TAP_SLOP_PX || Math.abs(dy) > TrackOverlayManager.TAP_SLOP_PX) {
                    TrackOverlayManager.cancelAlbumArtSingleTapCallback();
                    TrackOverlayManager.albumArtTapCount = 0;
                    return true;
                }
                long now = SystemClock.uptimeMillis();
                if (now - TrackOverlayManager.lastAlbumArtTapUpMs <= 320L) {
                    TrackOverlayManager.albumArtTapCount = Math.min(3, TrackOverlayManager.albumArtTapCount + 1);
                } else {
                    TrackOverlayManager.albumArtTapCount = 1;
                }
                TrackOverlayManager.lastAlbumArtTapUpMs = now;
                TrackOverlayManager.cancelAlbumArtSingleTapCallback();
                if (TrackOverlayManager.albumArtTapCount >= 3) {
                    Prefs prefs = new Prefs(c.getApplicationContext());
                    TrackOverlayManager.albumArtTapCount = 0;
                    TrackOverlayManager.lastAlbumArtTapUpMs = 0L;
                    if (prefs.displayWhilePlaying()) {
                        startAlbumArtTemporaryHide(c);
                    } else {
                        openCurrentPlayerAppOnMain(c);
                    }
                } else {
                    TrackOverlayManager.h.postDelayed(TrackOverlayManager.albumArtTapDecisionTask, 320L);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                TrackOverlayManager.cancelAlbumArtSingleTapCallback();
                TrackOverlayManager.albumArtTapCount = 0;
                return true;
            default:
                return false;
        }
    }

    static void performAlbumArtTapDecisionOnMain() {
        Context c = TrackOverlayManager.lastAppContext;
        if (c == null) return;
        int taps = TrackOverlayManager.albumArtTapCount;
        TrackOverlayManager.albumArtTapCount = 0;
        TrackOverlayManager.lastAlbumArtTapUpMs = 0L;
        if (taps >= 2) {
            openCurrentPlayerAppOnMain(c);
        } else if (taps == 1) {
            performAlbumArtSingleTapOnMain();
        }
    }

    static void performAlbumArtSingleTapOnMain() {
        Context c = TrackOverlayManager.lastAppContext;
        if (c == null || !canUseAlbumArtActions(c)) return;
        TrackOverlayManager.sendMediaKey(c, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        TrackOverlayManager.h.postDelayed(() -> {
            Context ctx = TrackOverlayManager.lastAppContext;
            if (ctx != null) TrackOverlayManager.scheduleSeekProgressUpdates(ctx, true);
        }, 380L);
    }

    static void openCurrentPlayerAppOnMain(Context c) {
        if (c == null || TrackOverlayManager.lastTrackSnapshot == null) return;
        try {
            String pkg = TrackOverlayManager.clean(TrackOverlayManager.lastTrackSnapshot.sourcePackage);
            if (pkg.isEmpty()) return;
            Intent launch = c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch == null) return;
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(launch);
        } catch (Throwable ignored) {}
    }

    static void startAlbumArtTemporaryHide(Context c) {
        if (c == null) return;
        Prefs prefs = new Prefs(c.getApplicationContext());
        if (!prefs.displayWhilePlaying()) return;
        long now = SystemClock.uptimeMillis();
        TrackOverlayManager.albumArtTemporaryHideUntilAt = now + 15_000L;
        TrackOverlayManager.cancelHideCallbacks();
        TrackOverlayManager.cancelDimCallbacks();
        TrackOverlayManager.h.removeCallbacks(TrackOverlayManager.albumArtTemporaryHideLiftTask);
        TrackOverlayManager.transientHoldOnMain();
        TrackOverlayManager.setOverlayCollapsedFootprint(true);
        TrackOverlayManager.h.postDelayed(TrackOverlayManager.albumArtTemporaryHideLiftTask, 15_000L);
    }

    static void endAlbumArtTemporaryHideOnMain() {
        TrackOverlayManager.albumArtTemporaryHideUntilAt = 0L;
        TrackOverlayManager.h.removeCallbacks(TrackOverlayManager.albumArtTemporaryHideLiftTask);
        Context c = TrackOverlayManager.lastAppContext;
        if (c != null) {
            TrackOverlayManager.refresh(c);
        }
    }

    static void showEditMode(Context c) {
        if (TrackOverlayManager.fixedWindowEditMode) return;
        TrackOverlayManager.fixedWindowEditMode = true;
        try {
            if (TrackOverlayManager.panelView != null) {
                Prefs prefs = new Prefs(c);
                OverlayRenderHelper.applyPanelBackground(c, TrackOverlayManager.panelView, prefs.bgColor(), 2, 0xAAFFFFFF, Math.max(8, prefs.corner()), prefs.windowAlpha(), prefs.designPreset());
            }
        } catch (Exception ignored) {}
        TrackOverlayManager.refresh(c);
        keepEditModeAlive();
    }

    static float getHorizontalSpan(MotionEvent e) {
        if (e.getPointerCount() < 2) return 0f;
        float min = e.getX(0);
        float max = min;
        for (int i = 1; i < e.getPointerCount(); i++) {
            float x = e.getX(i);
            if (x < min) min = x;
            if (x > max) max = x;
        }
        return Math.abs(max - min);
    }

    static boolean beginPinchResize(Context c, MotionEvent e, Prefs prefs) {
        if (!prefs.featureFixedWindow() || TrackOverlayManager.overlayView == null || TrackOverlayManager.currentParams == null || e.getPointerCount() < 2) return false;
        cancelLongPressTask();
        showEditMode(c);
        TrackOverlayManager.resizingFixedWindow = true;
        TrackOverlayManager.dragging = false;
        TrackOverlayManager.dragArmed = false;
        TrackOverlayManager.pinchStartSpanX = Math.max(1f, getHorizontalSpan(e));
        int fallbackWidth = TrackOverlayManager.panelView != null && TrackOverlayManager.panelView.getWidth() > 0 ? TrackOverlayManager.panelView.getWidth() : TrackOverlayManager.currentParams.width;
        TrackOverlayManager.pinchStartWidth = prefs.fixedWindowWidth() > 0 ? prefs.fixedWindowWidth() : Math.max(Ui.dp(c, 150), fallbackWidth);
        try {
            TrackOverlayManager.panelView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        } catch (Throwable ignored) {}
        keepEditModeAlive();
        return true;
    }

    static boolean updatePinchResize(Context c, MotionEvent e) {
        if (!TrackOverlayManager.resizingFixedWindow || TrackOverlayManager.currentParams == null || TrackOverlayManager.wm == null) return false;
        Prefs prefs = new Prefs(c);
        android.util.DisplayMetrics dm = TrackOverlayManager.getRealDisplayMetrics(c);
        int screenWidth = Math.max(dm.widthPixels, Ui.dp(c, 320));
        int safe = Ui.dp(c, 8);
        int minWidth = Ui.dp(c, 150);
        int maxWidth = Math.max(minWidth, screenWidth - safe * 2);
        float span = Math.max(1f, getHorizontalSpan(e));
        int newWidth = Math.round(TrackOverlayManager.pinchStartWidth * (span / Math.max(1f, TrackOverlayManager.pinchStartSpanX)));
        newWidth = Math.max(minWidth, Math.min(maxWidth, newWidth));
        if (newWidth == prefs.fixedWindowWidth() || newWidth == TrackOverlayManager.currentParams.width) {
            keepEditModeAlive();
            return true;
        }
        int currentWidth = TrackOverlayManager.currentParams.width > 0 ? TrackOverlayManager.currentParams.width : TrackOverlayManager.pinchStartWidth;
        int anchorCenter = TrackOverlayManager.currentParams.x + currentWidth / 2;
        TrackOverlayManager.currentParams.gravity = Gravity.TOP | Gravity.START;
        TrackOverlayManager.currentParams.width = newWidth;
        TrackOverlayManager.currentParams.x = anchorCenter - newWidth / 2;
        TrackOverlayManager.currentParams.x = Math.max(safe, Math.min(TrackOverlayManager.currentParams.x, screenWidth - newWidth - safe));
        prefs.setFixedWindowWidth(newWidth);
        prefs.setOverlayPosition(TrackOverlayManager.currentParams.x, TrackOverlayManager.currentParams.y);
        TrackOverlayManager.lastAppliedCustomPosition = true;
        TrackOverlayManager.applySmartTextLayout(c, prefs, TrackOverlayManager.lastRenderedText);
        try {
            TrackOverlayManager.wm.updateViewLayout(TrackOverlayManager.overlayView, TrackOverlayManager.currentParams);
        } catch (Exception ignored) {}
        keepEditModeAlive();
        return true;
    }

    static void finishPinchResize(Context c) {
        if (!TrackOverlayManager.resizingFixedWindow) return;
        TrackOverlayManager.resizingFixedWindow = false;
        TrackOverlayManager.pinchStartSpanX = 0f;
        TrackOverlayManager.pinchStartWidth = 0;
        keepEditModeAlive();
        TrackOverlayManager.restartHideTimer(new Prefs(c));
    }

    static void keepEditModeAlive() {
        TrackOverlayManager.h.removeCallbacks(TrackOverlayManager.hideEditModeTask);
        TrackOverlayManager.h.postDelayed(TrackOverlayManager.hideEditModeTask, TrackOverlayManager.EDIT_MODE_TIMEOUT_MS);
    }

    static void hideEditModeOnMain() {
        if (!TrackOverlayManager.fixedWindowEditMode) return;
        TrackOverlayManager.fixedWindowEditMode = false;
        if (TrackOverlayManager.panelView != null) {
            try {
                Context c = TrackOverlayManager.panelView.getContext().getApplicationContext();
                Prefs p = new Prefs(c);
                TrackOverlayManager.applyStyle(p);
                TrackOverlayManager.applySmartTextLayout(c, p, TrackOverlayManager.lastRenderedText);
                if (TrackOverlayManager.wm != null && TrackOverlayManager.currentParams != null) {
                    TrackOverlayManager.wm.updateViewLayout(TrackOverlayManager.overlayView, TrackOverlayManager.currentParams);
                }
            } catch (Exception ignored) {}
        }
    }

    static void keepWindowInsideScreen(Context c, int screenWidth, int screenHeight, int targetWidth) {
        if (TrackOverlayManager.currentParams == null) return;
        int safe = Ui.dp(c, 8);
        int targetHeight = (TrackOverlayManager.overlayView != null && TrackOverlayManager.overlayView.getHeight() > 0) ? TrackOverlayManager.overlayView.getHeight() : Ui.dp(c, 96);
        if ((TrackOverlayManager.currentParams.gravity & Gravity.START) == Gravity.START) {
            int maxX = Math.max(safe, screenWidth - targetWidth - safe);
            TrackOverlayManager.currentParams.x = Math.max(safe, Math.min(TrackOverlayManager.currentParams.x, maxX));
        }
        if ((TrackOverlayManager.currentParams.gravity & Gravity.TOP) == Gravity.TOP) {
            int maxY = Math.max(safe, screenHeight - targetHeight - safe);
            int minTopY = 0;
            TrackOverlayManager.currentParams.y = Math.max(minTopY, Math.min(TrackOverlayManager.currentParams.y, maxY));
        }
    }

    static boolean handleTouch(Context c, MotionEvent e) {
        if (TrackOverlayManager.seekTouchActive) return false;
        if (TrackOverlayManager.panelView == null || TrackOverlayManager.currentParams == null || TrackOverlayManager.wm == null || TrackOverlayManager.contentSoftHidden) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                TrackOverlayManager.cancelHideCallbacks();
                if (TrackOverlayManager.fixedWindowEditMode) keepEditModeAlive();
                cancelLongPressTask();
                int[] location = new int[2];
                try {
                    TrackOverlayManager.panelView.getLocationOnScreen(location);
                } catch (Throwable ignored) {
                    location[0] = TrackOverlayManager.currentParams.x;
                    location[1] = TrackOverlayManager.currentParams.y;
                }
                TrackOverlayManager.downX = location[0];
                TrackOverlayManager.downY = location[1];
                TrackOverlayManager.downGravity = TrackOverlayManager.currentParams.gravity;
                TrackOverlayManager.touchX = e.getRawX();
                TrackOverlayManager.touchY = e.getRawY();
                TrackOverlayManager.dragging = false;
                TrackOverlayManager.dragArmed = false;
                TrackOverlayManager.longPressTriggered = false;
                TrackOverlayManager.pendingLongPressTask = () -> {
                    Prefs lpPrefs = new Prefs(c);
                    if (lpPrefs.featureFixedWindow()) showEditMode(c);
                    TrackOverlayManager.dragArmed = true;
                    TrackOverlayManager.longPressTriggered = true;
                    try {
                        TrackOverlayManager.panelView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    } catch (Throwable ignored) {}
                };
                TrackOverlayManager.h.postDelayed(TrackOverlayManager.pendingLongPressTask, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                return beginPinchResize(c, e, new Prefs(c)) || true;
            case MotionEvent.ACTION_MOVE:
                if (TrackOverlayManager.resizingFixedWindow && e.getPointerCount() >= 2) {
                    return updatePinchResize(c, e);
                }
                float moveDx = e.getRawX() - TrackOverlayManager.touchX;
                float moveDy = e.getRawY() - TrackOverlayManager.touchY;
                boolean movedEnough = Math.abs(moveDx) > TrackOverlayManager.TAP_SLOP_PX || Math.abs(moveDy) > TrackOverlayManager.TAP_SLOP_PX;
                if (!TrackOverlayManager.dragArmed) {
                    if (movedEnough) cancelLongPressTask();
                    return true;
                }
                int nx = TrackOverlayManager.downX + (int) moveDx;
                int ny = TrackOverlayManager.downY + (int) moveDy;
                TrackOverlayManager.dragging = true;
                if (TrackOverlayManager.fixedWindowEditMode) keepEditModeAlive();
                TrackOverlayManager.currentParams.gravity = Gravity.TOP | Gravity.START;
                TrackOverlayManager.currentParams.x = Math.max(0, nx);
                TrackOverlayManager.currentParams.y = Math.max(0, ny);
                try {
                    TrackOverlayManager.wm.updateViewLayout(TrackOverlayManager.overlayView, TrackOverlayManager.currentParams);
                } catch (Exception ignored) {}
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (TrackOverlayManager.resizingFixedWindow) {
                    finishPinchResize(c);
                    return true;
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (TrackOverlayManager.resizingFixedWindow) finishPinchResize(c);
                cancelLongPressTask();
                long now = SystemClock.uptimeMillis();
                float dx = e.getRawX() - TrackOverlayManager.touchX;
                float dy = e.getRawY() - TrackOverlayManager.touchY;
                boolean smallMove = Math.abs(dx) <= TrackOverlayManager.TAP_SLOP_PX && Math.abs(dy) <= TrackOverlayManager.TAP_SLOP_PX;
                Prefs touchPrefs = new Prefs(c);
                boolean horizontalSwipe = Math.abs(dx) >= Ui.dp(c, 70) && Math.abs(dx) > Math.abs(dy) * 1.55f;
                if (touchPrefs.featureSwipeTracks() && horizontalSwipe && !TrackOverlayManager.longPressTriggered) {
                    TrackOverlayManager.sendMediaKey(c, dx > 0 ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PREVIOUS);
                    TrackOverlayManager.lastTapUpMs = 0L;
                } else if (!TrackOverlayManager.dragging && smallMove && now - TrackOverlayManager.lastTapUpMs <= TrackOverlayManager.DOUBLE_TAP_MS) {
                    resetToSelectedPreset(c);
                    TrackOverlayManager.lastTapUpMs = 0L;
                } else {
                    if (!TrackOverlayManager.dragging && smallMove) TrackOverlayManager.lastTapUpMs = now;
                    if (TrackOverlayManager.dragging) {
                        if (touchPrefs.featureSnap()) snapToNearestZone(c);
                        else {
                            touchPrefs.setOverlayPosition(TrackOverlayManager.currentParams.x, TrackOverlayManager.currentParams.y);
                            TrackOverlayManager.lastAppliedCustomPosition = true;
                        }
                        if (TrackOverlayManager.fixedWindowEditMode) keepEditModeAlive();
                    }
                }
                TrackOverlayManager.restartHideTimer(touchPrefs);
                TrackOverlayManager.dragging = false;
                TrackOverlayManager.dragArmed = false;
                TrackOverlayManager.longPressTriggered = false;
                return true;
            default:
                return false;
        }
    }

    static void cancelLongPressTask() {
        if (TrackOverlayManager.pendingLongPressTask != null) {
            TrackOverlayManager.h.removeCallbacks(TrackOverlayManager.pendingLongPressTask);
            TrackOverlayManager.pendingLongPressTask = null;
        }
    }

    static void snapToNearestZone(Context c) {
        if (TrackOverlayManager.currentParams == null) return;
        Prefs prefs = new Prefs(c);
        android.util.DisplayMetrics dm = TrackOverlayManager.getRealDisplayMetrics(c);
        int screenW = Math.max(dm.widthPixels, Ui.dp(c, 320));
        int screenH = Math.max(dm.heightPixels, Ui.dp(c, 320));
        int safe = Ui.dp(c, 12);
        int width = TrackOverlayManager.currentParams.width > 0 ? TrackOverlayManager.currentParams.width : Math.max(Ui.dp(c, 220), TrackOverlayManager.overlayView != null ? TrackOverlayManager.overlayView.getWidth() : Ui.dp(c, 260));
        int height = (TrackOverlayManager.overlayView != null && TrackOverlayManager.overlayView.getHeight() > 0) ? TrackOverlayManager.overlayView.getHeight() : Ui.dp(c, 96);
        width = Math.min(width, Math.max(Ui.dp(c, 160), screenW - safe * 2));
        height = Math.min(height, Math.max(Ui.dp(c, 64), screenH - safe * 2));
        int left = safe;
        int centerX = Math.max(safe, (screenW - width) / 2);
        int right = Math.max(safe, screenW - width - safe);
        int top = safe + Ui.dp(c, 8);
        int centerY = Math.max(safe, (screenH - height) / 2);
        int bottom = Math.max(safe, screenH - height - safe - Ui.dp(c, 8));
        int upperMidY = top + Math.max(0, (centerY - top) / 2);
        int lowerMidY = centerY + Math.max(0, (bottom - centerY) / 2);
        int[][] presets = new int[][]{
                {0, left, top}, {1, centerX, top}, {2, right, top},
                {7, left, upperMidY}, {8, centerX, upperMidY}, {9, right, upperMidY},
                {10, left, centerY}, {3, centerX, centerY}, {11, right, centerY},
                {12, left, lowerMidY}, {13, centerX, lowerMidY}, {14, right, lowerMidY},
                {4, left, bottom}, {5, centerX, bottom}, {6, right, bottom}
        };
        int currentCenterX = TrackOverlayManager.currentParams.x + width / 2;
        int currentCenterY = TrackOverlayManager.currentParams.y + height / 2;
        int bestPreset = 1;
        long best = Long.MAX_VALUE;
        for (int[] preset : presets) {
            int cx = preset[1] + width / 2;
            int cy = preset[2] + height / 2;
            long ddx = cx - currentCenterX;
            long ddy = cy - currentCenterY;
            long dist = ddx * ddx + ddy * ddy;
            if (dist < best) {
                best = dist;
                bestPreset = preset[0];
            }
        }
        prefs.setSnapPosition(bestPreset);
        TrackOverlayManager.currentParams = params(c, prefs);
        TrackOverlayManager.lastAppliedCustomPosition = false;
        TrackOverlayManager.lastAppliedPosition = prefs.position();
        try {
            TrackOverlayManager.wm.updateViewLayout(TrackOverlayManager.overlayView, TrackOverlayManager.currentParams);
        } catch (Exception ignored) {}
    }

    static void resetToSelectedPreset(Context c) {
        Prefs p = new Prefs(c);
        p.resetOverlayPositionToPreset();
        TrackOverlayManager.currentParams = params(c, p);
        TrackOverlayManager.lastAppliedCustomPosition = p.customPosition();
        TrackOverlayManager.lastAppliedPosition = p.position();
        if (TrackOverlayManager.overlayView != null && TrackOverlayManager.wm != null) {
            try {
                TrackOverlayManager.wm.updateViewLayout(TrackOverlayManager.overlayView, TrackOverlayManager.currentParams);
            } catch (Exception ignored) {}
        }
    }

    static WindowManager.LayoutParams params(Context c, Prefs p) {
        int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        int edgeX = Ui.dp(c, Math.max(0, p.paddingX()));
        int edgeY = Ui.dp(c, Math.max(0, p.paddingY()));
        int centerShiftX = Ui.dp(c, p.paddingX() - 20);
        int centerShiftY = Ui.dp(c, p.paddingY() - 14);
        android.util.DisplayMetrics dm = TrackOverlayManager.getRealDisplayMetrics(c);
        int upperMidY = Math.max(edgeY, Math.max(0, dm.heightPixels / 4) + centerShiftY / 2);
        int lowerMidY = Math.max(edgeY, Math.max(0, dm.heightPixels / 4) - centerShiftY / 2);
        if (p.customPosition()) {
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = Math.max(0, p.overlayX());
            lp.y = Math.max(0, p.overlayY());
            return lp;
        }
        int pos = p.snapPosition() >= 0 ? p.snapPosition() : p.position();
        if (pos == 0) { lp.gravity = Gravity.TOP | Gravity.START; lp.x = edgeX; lp.y = edgeY; }
        else if (pos == 1) { lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL; lp.x = centerShiftX; lp.y = edgeY; }
        else if (pos == 2) { lp.gravity = Gravity.TOP | Gravity.END; lp.x = edgeX; lp.y = edgeY; }
        else if (pos == 3) { lp.gravity = Gravity.CENTER; lp.x = centerShiftX; lp.y = centerShiftY; }
        else if (pos == 4) { lp.gravity = Gravity.BOTTOM | Gravity.START; lp.x = edgeX; lp.y = edgeY; }
        else if (pos == 5) { lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; lp.x = centerShiftX; lp.y = edgeY; }
        else if (pos == 6) { lp.gravity = Gravity.BOTTOM | Gravity.END; lp.x = edgeX; lp.y = edgeY; }
        else if (pos == 7) { lp.gravity = Gravity.TOP | Gravity.START; lp.x = edgeX; lp.y = upperMidY; }
        else if (pos == 8) { lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL; lp.x = centerShiftX; lp.y = upperMidY; }
        else if (pos == 9) { lp.gravity = Gravity.TOP | Gravity.END; lp.x = edgeX; lp.y = upperMidY; }
        else if (pos == 10) { lp.gravity = Gravity.CENTER_VERTICAL | Gravity.START; lp.x = edgeX; lp.y = centerShiftY; }
        else if (pos == 11) { lp.gravity = Gravity.CENTER_VERTICAL | Gravity.END; lp.x = edgeX; lp.y = centerShiftY; }
        else if (pos == 12) { lp.gravity = Gravity.BOTTOM | Gravity.START; lp.x = edgeX; lp.y = lowerMidY; }
        else if (pos == 13) { lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; lp.x = centerShiftX; lp.y = lowerMidY; }
        else if (pos == 14) { lp.gravity = Gravity.BOTTOM | Gravity.END; lp.x = edgeX; lp.y = lowerMidY; }
        else { lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL; lp.x = centerShiftX; lp.y = edgeY; }
        return lp;
    }

    static void dimTemporarily(Context raw) {
        Context c = raw.getApplicationContext();
        Prefs prefs = new Prefs(c);
        if (!prefs.featureVolumeDim() && !prefs.featureRadarDim()) return;
        TrackOverlayManager.h.post(() -> {
            if (TrackOverlayManager.panelView == null) return;
            try {
                Prefs livePrefs = new Prefs(c);
                int basePercent = Math.max(15, Math.min(100, livePrefs.windowAlpha()));
                int dimPercent = Math.max(8, Math.round(basePercent * 0.18f));
                final float dimContentAlpha = 0.18f;
                boolean alreadyDimmed = TrackOverlayManager.volumeDimUntilAt > SystemClock.uptimeMillis();
                TrackOverlayManager.volumeDimUntilAt = SystemClock.uptimeMillis() + 1200L;
                YandexMusicReactionOverlayHelper.applyDimMirror(c, dimContentAlpha);
                if (!alreadyDimmed) {
                    OverlayRenderHelper.applyPanelBackgroundAlpha(TrackOverlayManager.panelView, dimPercent);
                    OverlayRenderHelper.applyContentDimAlpha(TrackOverlayManager.lineView, TrackOverlayManager.albumArtView, TrackOverlayManager.controlsRow, TrackOverlayManager.seekContainer, dimContentAlpha);
                }
            } catch (Exception ignored) {}
            TrackOverlayManager.cancelDimCallbacks();
            TrackOverlayManager.h.postDelayed(TrackOverlayManager.undimTask, 350);
        });
    }

    static void restoreAlphaOnMain() {
        if (TrackOverlayManager.panelView == null) return;
        if (ForegroundState.isVolumeUiActive() || ForegroundState.isRadarUiActive()) {
            TrackOverlayManager.volumeDimUntilAt = SystemClock.uptimeMillis() + 450L;
            YandexMusicReactionOverlayHelper.applyDimMirror(TrackOverlayManager.panelView.getContext(), 0.18f);
            TrackOverlayManager.cancelDimCallbacks();
            TrackOverlayManager.h.postDelayed(TrackOverlayManager.undimTask, 350L);
            return;
        }
        TrackOverlayManager.volumeDimUntilAt = 0L;
        try {
            OverlayRenderHelper.applyPanelBackgroundAlpha(TrackOverlayManager.panelView, Math.max(15, Math.min(100, new Prefs(TrackOverlayManager.panelView.getContext()).windowAlpha())));
            OverlayRenderHelper.applyContentDimAlpha(TrackOverlayManager.lineView, TrackOverlayManager.albumArtView, TrackOverlayManager.controlsRow, TrackOverlayManager.seekContainer, 1f);
            YandexMusicReactionOverlayHelper.applyDimMirror(TrackOverlayManager.panelView.getContext(), 1f);
        } catch (Exception ignored) {}
    }
}
