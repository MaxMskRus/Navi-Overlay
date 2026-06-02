package com.navioverlay.car.overlay;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.engine.TrackSnapshot;

final class TrackOverlayVisibilityDelegate {
    private TrackOverlayVisibilityDelegate() {}

    static void refresh(Context c) {
        if (TrackOverlayManager.overlayView == null && TrackOverlayManager.lineView == null) return;
        Context app = c.getApplicationContext();
        if (TrackOverlayManager.isReverseBlocked(app)) {
            TrackOverlayManager.hideForReverse(app);
            return;
        }
        boolean testMode = TrackOverlayManager.isTestModeActive();
        TrackOverlayManager.h.post(() -> TrackOverlayManager.showOrUpdateOnMain(app, TrackOverlayManager.lastTitle, TrackOverlayManager.lastArtist, TrackOverlayManager.lastAlbumArt, false, testMode ? TrackOverlayManager.TEST_DISPLAY_MS : -1, testMode));
    }

    static void noteTransientInterruption(Context raw, long quietMs) {
        Context app = raw.getApplicationContext();
        TrackOverlayManager.h.post(() -> {
            TrackOverlayManager.lastAppContext = app;
            Prefs prefs = new Prefs(app);
            boolean volumeOrRadarTransient = com.navioverlay.car.services.ForegroundState.isVolumeUiActive()
                    || com.navioverlay.car.services.ForegroundState.isRadarUiActive();
            if (!prefs.featureSoftRecoverySystemWindows() && prefs.conflictApps().isEmpty() && !volumeOrRadarTransient) return;
            long now = SystemClock.uptimeMillis();
            long delay = Math.max(1200L, quietMs);
            TrackOverlayManager.transientRecoveryNotBeforeAt = Math.max(TrackOverlayManager.transientRecoveryNotBeforeAt, now + delay);
            TrackOverlayManager.sessionRecoveryRestartRequested = TrackOverlayManager.shouldSessionBeVisibleAt(now) || TrackOverlayManager.isSessionCurrentlyPresented();
            if (!TrackOverlayManager.contentSoftHidden) transientHoldOnMain();
            TrackOverlayManager.cancelRecoveryCallbacks();
            TrackOverlayManager.h.postDelayed(TrackOverlayManager.recoveryTask, Math.max(300L, delay + 120L));
        });
    }

    static void requestRecoveryIfNeeded(Context raw, TrackSnapshot track) {
        if (track == null || !track.hasText()) return;
        Context app = raw.getApplicationContext();
        final String title = TrackOverlayManager.clean(track.title);
        final String artist = TrackOverlayManager.clean(track.artist);
        final Bitmap art = track.albumArt;
        TrackOverlayManager.h.post(() -> {
            Prefs prefs = new Prefs(app);
            if (!prefs.featureSoftRecoverySystemWindows() && prefs.conflictApps().isEmpty()) return;
            attemptRecoveryIfNeededOnMain(app, title, artist, art);
        });
    }

    static void hideByEngineOnMain() {
        if (TrackOverlayManager.isTestModeActive()) return;
        hideOnMain();
    }

    static void hideForReverseOnMain(Context c) {
        if (TrackOverlayManager.isTestModeActive()) return;
        if (shouldUseInvisibleReverseMode(c)) {
            invisibleReverseHoldOnMain();
            return;
        }
        hideOnMain();
    }

    static void hideNowRespectingTestModeOnMain() {
        if (TrackOverlayManager.isTestModeActive()) return;
        hardResetOverlay();
    }

    static void hideOnMain() {
        if (TrackOverlayManager.sessionRecoveryRestartRequested && TrackOverlayManager.transientRecoveryNotBeforeAt > SystemClock.uptimeMillis()) {
            return;
        }
        TrackOverlayManager.cancelHideCallbacks();
        TrackOverlayManager.cancelDimCallbacks();
        TrackOverlayManager.cancelEditCallbacks();
        TrackOverlayManager.cancelLongPressTask();
        hideContentOnMain();
    }

    static boolean shouldUseInvisibleReverseMode(Context c) {
        if (c == null) c = TrackOverlayManager.lastAppContext;
        if (c == null) return false;
        Prefs prefs = new Prefs(c);
        return prefs.reverseBehavior() == Prefs.REVERSE_BEHAVIOR_INVISIBLE_UNTIL_EXIT;
    }

    static void invisibleReverseHoldOnMain() {
        TrackOverlayManager.cancelHideCallbacks();
        TrackOverlayManager.cancelDimCallbacks();
        TrackOverlayManager.cancelEditCallbacks();
        TrackOverlayManager.cancelLongPressTask();
        TrackOverlayManager.resetFixedWindowEditState();
        TrackOverlayManager.resetTouchState();
        TrackOverlayManager.contentSoftHidden = true;
        TrackOverlayManager.sessionContinuous = false;
        TrackOverlayManager.pauseHideFrozen = false;
        TrackOverlayManager.sessionVisibleUntilAt = 0L;
        TrackOverlayManager.sessionRecoveryRestartRequested = false;
        TrackOverlayManager.transientRecoveryNotBeforeAt = 0L;
        if (TrackOverlayManager.panelView != null) {
            TrackOverlayManager.panelView.setVisibility(LinearLayout.VISIBLE);
            TrackOverlayManager.panelView.setAlpha(0f);
        }
        if (TrackOverlayManager.albumArtView != null) TrackOverlayManager.albumArtView.setAlpha(0f);
        if (TrackOverlayManager.lineView != null) TrackOverlayManager.lineView.setAlpha(0f);
        if (TrackOverlayManager.controlsRow != null) TrackOverlayManager.controlsRow.setAlpha(0f);
        if (TrackOverlayManager.seekContainer != null) TrackOverlayManager.seekContainer.setAlpha(0f);
        YandexMusicReactionOverlayHelper.applySoftHiddenState();
        setOverlayTouchThrough(true);
        setOverlayCollapsedFootprint(true);
    }

    static void transientHoldOnMain() {
        TrackOverlayManager.h.removeCallbacks(TrackOverlayManager.collapseHiddenHostTask);
        TrackOverlayManager.cancelLongPressTask();
        TrackOverlayManager.resetFixedWindowEditState();
        TrackOverlayManager.resetTouchState();
        TrackOverlayManager.contentSoftHidden = true;
        setOverlayCollapsedFootprint(false);
        if (TrackOverlayManager.panelView != null) {
            TrackOverlayManager.panelView.setVisibility(LinearLayout.VISIBLE);
            TrackOverlayManager.panelView.setAlpha(0f);
        }
        if (TrackOverlayManager.albumArtView != null && TrackOverlayManager.albumArtView.getVisibility() == ImageView.VISIBLE) {
            TrackOverlayManager.albumArtView.setAlpha(0f);
        }
        if (TrackOverlayManager.lineView != null) TrackOverlayManager.lineView.setAlpha(0f);
        if (TrackOverlayManager.controlsRow != null) TrackOverlayManager.controlsRow.setAlpha(0f);
        if (TrackOverlayManager.seekContainer != null) TrackOverlayManager.seekContainer.setAlpha(0f);
        YandexMusicReactionOverlayHelper.applySoftHiddenState();
        setOverlayTouchThrough(true);
    }

    static void hideTestOnMain() {
        TrackOverlayManager.testModeUntilAt = 0L;
        TrackOverlayManager.sessionRecoveryRestartRequested = false;
        TrackOverlayManager.transientRecoveryNotBeforeAt = 0L;
        hideOnMain();
    }

    static void removeOldViewSafely() {
        if (TrackOverlayManager.overlayView == null || TrackOverlayManager.wm == null) return;
        TrackOverlayManager.overlayView.setOnTouchListener(null);
        try {
            TrackOverlayManager.wm.removeViewImmediate(TrackOverlayManager.overlayView);
        } catch (Exception ignored) {
            try {
                TrackOverlayManager.wm.removeView(TrackOverlayManager.overlayView);
            } catch (Exception ignored2) {}
        }
        TrackOverlayManager.hostAttached = false;
    }

    static void hideContentOnMain() {
        TrackOverlayManager.cancelMarquee();
        TrackOverlayManager.resetFixedWindowEditState();
        TrackOverlayManager.resetTouchState();
        TrackOverlayManager.resetAlbumArtRetryState();
        if (TrackOverlayManager.albumArtView != null) {
            TrackOverlayManager.albumArtView.setImageDrawable(null);
            TrackOverlayManager.albumArtView.setAlpha(0f);
            TrackOverlayManager.albumArtView.setVisibility(ImageView.GONE);
        }
        if (TrackOverlayManager.seekContainer != null) TrackOverlayManager.seekContainer.setVisibility(LinearLayout.GONE);
        TrackOverlayManager.resetSeekState();
        if (TrackOverlayManager.lineView != null) {
            TrackOverlayManager.lineView.setText("");
            TrackOverlayManager.lineView.setScrollX(0);
        }
        if (TrackOverlayManager.contentRow != null) {
            TrackOverlayManager.contentRow.setMinimumHeight(0);
            TrackOverlayManager.contentRow.setPadding(0, 0, 0, 0);
        }
        if (TrackOverlayManager.controlsRow != null) {
            TrackOverlayManager.controlsRow.setVisibility(LinearLayout.GONE);
        }
        YandexMusicReactionOverlayHelper.applySoftHiddenState();
        if (TrackOverlayManager.panelView != null) {
            TrackOverlayManager.contentSoftHidden = true;
            TrackOverlayManager.panelView.setVisibility(LinearLayout.VISIBLE);
            TrackOverlayManager.panelView.setAlpha(0f);
        }
        TrackOverlayManager.sessionContinuous = false;
        TrackOverlayManager.pauseHideFrozen = false;
        TrackOverlayManager.sessionVisibleUntilAt = 0L;
        TrackOverlayManager.sessionRecoveryRestartRequested = false;
        TrackOverlayManager.transientRecoveryNotBeforeAt = 0L;
        setOverlayTouchThrough(true);
        TrackOverlayManager.cancelEditCallbacks();
        TrackOverlayManager.h.postDelayed(TrackOverlayManager.collapseHiddenHostTask, TrackOverlayManager.HIDDEN_HOST_COLLAPSE_DELAY_MS);
        TrackOverlayManager.lastRenderedText = "";
        TrackOverlayManager.lastAlbumArt = null;
    }

    static void collapseHiddenHostOnMain() {
        if (!TrackOverlayManager.contentSoftHidden) return;
        setOverlayCollapsedFootprint(true);
    }

    static void setOverlayTouchThrough(boolean enabled) {
        if (TrackOverlayManager.currentParams == null) return;
        int oldFlags = TrackOverlayManager.currentParams.flags;
        if (enabled) {
            TrackOverlayManager.currentParams.flags = TrackOverlayManager.currentParams.flags | android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        } else {
            TrackOverlayManager.currentParams.flags = TrackOverlayManager.currentParams.flags & ~android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }
        if (oldFlags != TrackOverlayManager.currentParams.flags && TrackOverlayManager.hostAttached && TrackOverlayManager.overlayView != null && TrackOverlayManager.wm != null) {
            try {
                TrackOverlayManager.wm.updateViewLayout(TrackOverlayManager.overlayView, TrackOverlayManager.currentParams);
            } catch (Exception ignored) {}
        }
    }

    static void setOverlayCollapsedFootprint(boolean collapsed) {
        if (TrackOverlayManager.currentParams == null) return;
        int targetWidth = collapsed ? 1 : android.view.WindowManager.LayoutParams.WRAP_CONTENT;
        int targetHeight = collapsed ? 1 : android.view.WindowManager.LayoutParams.WRAP_CONTENT;
        boolean changed = TrackOverlayManager.currentParams.width != targetWidth || TrackOverlayManager.currentParams.height != targetHeight;
        TrackOverlayManager.currentParams.width = targetWidth;
        TrackOverlayManager.currentParams.height = targetHeight;
        if (collapsed) {
            try {
                if (TrackOverlayManager.overlayView != null) TrackOverlayManager.overlayView.setMinimumWidth(0);
                if (TrackOverlayManager.panelView != null) {
                    TrackOverlayManager.panelView.setMinimumWidth(0);
                    TrackOverlayManager.panelView.setMinimumHeight(0);
                }
            } catch (Exception ignored) {}
        }
        if (changed && TrackOverlayManager.hostAttached && TrackOverlayManager.overlayView != null && TrackOverlayManager.wm != null) {
            try {
                TrackOverlayManager.wm.updateViewLayout(TrackOverlayManager.overlayView, TrackOverlayManager.currentParams);
            } catch (Exception ignored) {}
        }
    }

    static void clearOverlayState() {
        TrackOverlayManager.cancelAllScheduledCallbacks();
        TrackOverlayManager.cancelMarquee();
        TrackOverlayManager.resetAlbumArtRetryState();
        TrackOverlayManager.resetFixedWindowEditState();
        if (TrackOverlayManager.controlsRow != null) {
            TrackOverlayManager.controlsRow.removeAllViews();
        }
        if (TrackOverlayManager.albumArtView != null) {
            TrackOverlayManager.albumArtView.setImageDrawable(null);
        }
        if (TrackOverlayManager.lineView != null) {
            TrackOverlayManager.lineView.setText("");
        }
        if (TrackOverlayManager.panelView != null) {
            TrackOverlayManager.panelView.setOnTouchListener(null);
        }
        if (TrackOverlayManager.overlayView != null) {
            TrackOverlayManager.overlayView.removeAllViews();
        }
        TrackOverlayManager.overlayView = null;
        TrackOverlayManager.panelView = null;
        TrackOverlayManager.reactionTopRow = null;
        TrackOverlayManager.reactionMiddleRow = null;
        TrackOverlayManager.reactionBottomRow = null;
        TrackOverlayManager.reactionLeftSlot = null;
        TrackOverlayManager.reactionRightSlot = null;
        TrackOverlayManager.contentRow = null;
        TrackOverlayManager.specialFixedRow = null;
        TrackOverlayManager.specialRightColumn = null;
        TrackOverlayManager.albumArtView = null;
        TrackOverlayManager.yandexLikeView = null;
        TrackOverlayManager.yandexDislikeView = null;
        TrackOverlayManager.lineView = null;
        TrackOverlayManager.controlsRow = null;
        TrackOverlayManager.seekContainer = null;
        TrackOverlayManager.seekBarView = null;
        TrackOverlayManager.wm = null;
        TrackOverlayManager.currentParams = null;
        TrackOverlayManager.hostAttached = false;
        TrackOverlayManager.contentSoftHidden = false;
        TrackOverlayManager.albumArtWaitingForReal = false;
        TrackOverlayManager.albumArtRetryCount = 0;
        TrackOverlayManager.resetRenderedContentState();
        TrackOverlayManager.lastAppliedPosition = -1;
        TrackOverlayManager.lastAppliedCustomPosition = false;
        TrackOverlayManager.lastAppliedOffsetX = -1;
        TrackOverlayManager.lastAppliedOffsetY = -1;
        TrackOverlayManager.resetSessionTimingState();
        TrackOverlayManager.lastAppContext = null;
        TrackOverlayManager.resetSeekState();
        TrackOverlayManager.seekSession.reset();
        TrackOverlayManager.resetTouchState();
    }

    static void hardResetOverlay() {
        removeOldViewSafely();
        clearOverlayState();
    }

    static void attemptDeferredRecoveryOnMain() {
        long now = SystemClock.uptimeMillis();
        if (TrackOverlayManager.transientRecoveryNotBeforeAt > now) {
            TrackOverlayManager.cancelRecoveryCallbacks();
            TrackOverlayManager.h.postDelayed(TrackOverlayManager.recoveryTask, Math.max(20L, TrackOverlayManager.transientRecoveryNotBeforeAt - now));
            return;
        }
        attemptRecoveryIfNeededOnMain(TrackOverlayManager.lastAppContext, TrackOverlayManager.lastTitle, TrackOverlayManager.lastArtist, TrackOverlayManager.lastAlbumArt);
    }

    static void attemptRecoveryIfNeededOnMain(Context c, String title, String artist, Bitmap albumArt) {
        long now = SystemClock.uptimeMillis();
        if (c == null) c = TrackOverlayManager.lastAppContext;
        if (c == null) return;
        Prefs prefs = new Prefs(c);
        if (!prefs.featureSoftRecoverySystemWindows() && prefs.conflictApps().isEmpty()) return;
        if (TrackOverlayManager.isReverseBlocked(c)) return;
        if (!TrackOverlayManager.shouldSessionBeVisibleAt(now)) {
            TrackOverlayManager.sessionRecoveryRestartRequested = false;
            return;
        }
        if (TrackOverlayManager.transientRecoveryNotBeforeAt > now) return;
        String effectiveTitle = TrackOverlayManager.clean(title).isEmpty() ? TrackOverlayManager.lastTitle : title;
        String effectiveArtist = TrackOverlayManager.clean(artist).isEmpty() ? TrackOverlayManager.lastArtist : artist;
        Bitmap effectiveAlbumArt = albumArt != null ? albumArt : TrackOverlayManager.lastAlbumArt;
        if (TrackOverlayManager.isHostActuallyVisible()) {
            if (TrackOverlayManager.seekContainer != null && TrackOverlayManager.seekContainer.getVisibility() == LinearLayout.VISIBLE) {
                TrackOverlayManager.scheduleSeekProgressUpdates(c, true);
            }
            if (TrackOverlayManager.sessionRecoveryRestartRequested) {
                TrackOverlayManager.restoreVisibleContentState();
                TrackOverlayManager.applyTrackText(prefs, effectiveTitle, effectiveArtist);
                TrackOverlayManager.applyAlbumArt(c, prefs, effectiveAlbumArt);
                TrackOverlayManager.sessionRecoveryRestartRequested = false;
                TrackOverlayManager.transientRecoveryNotBeforeAt = 0L;
                if (TrackOverlayManager.isTestModeActiveAt(now)) {
                    TrackOverlayManager.testModeUntilAt = now + TrackOverlayManager.TEST_DISPLAY_MS;
                    TrackOverlayManager.sessionContinuous = false;
                    TrackOverlayManager.sessionVisibleUntilAt = TrackOverlayManager.testModeUntilAt;
                    TrackOverlayManager.restartTestHideTimerForMs(TrackOverlayManager.TEST_DISPLAY_MS);
                } else if (prefs.displayWhilePlaying()) {
                    TrackOverlayManager.sessionContinuous = true;
                    TrackOverlayManager.sessionVisibleUntilAt = Long.MAX_VALUE;
                    TrackOverlayManager.cancelHideCallbacks();
                } else if (TrackOverlayManager.pauseHideFrozen) {
                    TrackOverlayManager.cancelHideCallbacks();
                } else {
                    int ms = Math.max(1000, prefs.displayMs());
                    TrackOverlayManager.sessionContinuous = false;
                    TrackOverlayManager.sessionVisibleUntilAt = now + ms;
                    TrackOverlayManager.restartHideTimerForMs(ms);
                }
                TrackOverlayManager.scheduleSeekProgressUpdates(c, true);
            }
            return;
        }
        if (now - TrackOverlayManager.lastControlledRecoveryAt < TrackOverlayManager.CONTROLLED_RECOVERY_BACKOFF_MS) return;
        boolean restartFullTimer = TrackOverlayManager.sessionRecoveryRestartRequested;
        int hideMs = restartFullTimer ? (prefs.displayWhilePlaying() ? -1 : Math.max(1000, prefs.displayMs())) : TrackOverlayManager.remainingSessionMs(now, prefs);
        boolean testMode = TrackOverlayManager.isTestModeActiveAt(now);
        if (!prefs.displayWhilePlaying() && !testMode && hideMs <= 0) {
            TrackOverlayManager.sessionRecoveryRestartRequested = false;
            return;
        }
        TrackOverlayManager.lastControlledRecoveryAt = now;
        boolean softRestoreWorked = false;
        if (TrackOverlayManager.hostAttached && TrackOverlayManager.overlayView != null && TrackOverlayManager.panelView != null && TrackOverlayManager.currentParams != null && TrackOverlayManager.wm != null) {
            try {
                setOverlayCollapsedFootprint(false);
                TrackOverlayManager.restoreVisibleContentState();
                TrackOverlayManager.applyTrackText(prefs, effectiveTitle, effectiveArtist);
                TrackOverlayManager.applyAlbumArt(c, prefs, effectiveAlbumArt);
                setOverlayTouchThrough(false);
                TrackOverlayManager.wm.updateViewLayout(TrackOverlayManager.overlayView, TrackOverlayManager.currentParams);
                TrackOverlayManager.showOrUpdateOnMain(c, effectiveTitle, effectiveArtist, effectiveAlbumArt, true, testMode ? Math.max(500, hideMs) : hideMs, testMode);
                softRestoreWorked = true;
            } catch (Throwable ignored) {}
        }
        TrackOverlayManager.sessionRecoveryRestartRequested = false;
        TrackOverlayManager.transientRecoveryNotBeforeAt = 0L;
        if (softRestoreWorked) return;
        detachHostKeepSessionState();
        TrackOverlayManager.showOrUpdateOnMain(c, effectiveTitle, effectiveArtist, effectiveAlbumArt, true, testMode ? Math.max(500, hideMs) : hideMs, testMode);
    }

    static void detachHostKeepSessionState() {
        TrackOverlayManager.h.removeCallbacks(TrackOverlayManager.collapseHiddenHostTask);
        TrackOverlayManager.cancelLongPressTask();
        TrackOverlayManager.resetAlbumArtRetryState();
        removeOldViewSafely();
        TrackOverlayManager.cancelMarquee();
        TrackOverlayManager.overlayView = null;
        TrackOverlayManager.panelView = null;
        TrackOverlayManager.reactionTopRow = null;
        TrackOverlayManager.reactionMiddleRow = null;
        TrackOverlayManager.reactionBottomRow = null;
        TrackOverlayManager.reactionLeftSlot = null;
        TrackOverlayManager.reactionRightSlot = null;
        TrackOverlayManager.contentRow = null;
        TrackOverlayManager.specialFixedRow = null;
        TrackOverlayManager.specialRightColumn = null;
        TrackOverlayManager.albumArtView = null;
        TrackOverlayManager.yandexLikeView = null;
        TrackOverlayManager.yandexDislikeView = null;
        TrackOverlayManager.lineView = null;
        TrackOverlayManager.controlsRow = null;
        TrackOverlayManager.seekContainer = null;
        TrackOverlayManager.seekBarView = null;
        TrackOverlayManager.wm = null;
        TrackOverlayManager.currentParams = null;
        TrackOverlayManager.hostAttached = false;
        TrackOverlayManager.contentSoftHidden = false;
        TrackOverlayManager.controlsVisible = false;
        TrackOverlayManager.lastDesign = -1;
        TrackOverlayManager.lastRenderedText = "";
        TrackOverlayManager.lastTrackSnapshot = TrackSnapshot.empty();
        TrackOverlayManager.resetSeekState();
        TrackOverlayManager.resetTouchState();
        TrackOverlayManager.resetFixedWindowEditState();
    }
}
