package com.navioverlay.car.overlay;

import android.content.Context;
import android.graphics.Rect;
import android.os.Build;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.WindowMetrics;
import android.widget.LinearLayout;

import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Ui;
import com.navioverlay.car.engine.TrackSnapshot;
import com.navioverlay.car.services.ForegroundState;

final class TrackOverlayRuntimeHelper {
    private TrackOverlayRuntimeHelper() {}

    static boolean isTestModeActive() {
        return TrackOverlayManager.testModeUntilAt > SystemClock.uptimeMillis();
    }

    static boolean isTestModeActiveAt(long now) {
        return TrackOverlayManager.testModeUntilAt > now;
    }

    static boolean shouldSessionBeVisibleAt(long now) {
        if (isTestModeActiveAt(now)) return true;
        return TrackOverlayManager.pauseHideFrozen || TrackOverlayManager.sessionContinuous || TrackOverlayManager.sessionVisibleUntilAt > now;
    }

    static int remainingSessionMs(long now, Prefs prefs) {
        if (isTestModeActiveAt(now)) {
            return (int) Math.max(500L, TrackOverlayManager.testModeUntilAt - now);
        }
        if (TrackOverlayManager.pauseHideFrozen) return Math.max(1000, prefs.displayMs());
        if (TrackOverlayManager.sessionContinuous || prefs.displayWhilePlaying()) return -1;
        return (int) Math.max(0L, TrackOverlayManager.sessionVisibleUntilAt - now);
    }

    static boolean isPauseHoldModeActive(Prefs prefs) {
        if (prefs == null || prefs.displayWhilePlaying() || prefs.pauseBehavior() != Prefs.PAUSE_BEHAVIOR_KEEP) return false;
        TrackSnapshot track = TrackOverlayManager.lastTrackSnapshot;
        if (track == null || !track.hasText() || track.playing) return false;
        return TrackSnapshot.SOURCE_MEDIA_SESSION.equals(track.sourceType)
                || TrackSnapshot.SOURCE_NOTIFICATION.equals(track.sourceType)
                || TrackSnapshot.SOURCE_LAST_GOOD.equals(track.sourceType);
    }

    static boolean isHostActuallyVisible() {
        return TrackOverlayManager.overlayView != null
                && TrackOverlayManager.panelView != null
                && TrackOverlayManager.hostAttached
                && TrackOverlayManager.overlayView.isAttachedToWindow()
                && TrackOverlayManager.panelView.getVisibility() == LinearLayout.VISIBLE
                && !TrackOverlayManager.contentSoftHidden
                && TrackOverlayManager.panelView.getAlpha() > 0.05f
                && (TrackOverlayManager.lineView == null || TrackOverlayManager.lineView.getAlpha() > 0.05f || android.text.TextUtils.isEmpty(TrackOverlayManager.lineView.getText()));
    }

    static boolean isSessionCurrentlyPresented() {
        return TrackOverlayManager.overlayView != null
                && TrackOverlayManager.panelView != null
                && TrackOverlayManager.hostAttached
                && TrackOverlayManager.overlayView.isAttachedToWindow()
                && TrackOverlayManager.panelView.getVisibility() == LinearLayout.VISIBLE
                && !TrackOverlayManager.contentSoftHidden;
    }

    static void restoreVisibleContentState() {
        TrackOverlayManager.contentSoftHidden = false;
        if (TrackOverlayManager.panelView != null) {
            TrackOverlayManager.panelView.setVisibility(LinearLayout.VISIBLE);
            TrackOverlayManager.panelView.setAlpha(1f);
        }
        boolean keepVolumeDim = TrackOverlayManager.volumeDimUntilAt > SystemClock.uptimeMillis()
                || ForegroundState.isVolumeUiActive();
        boolean keepRadarDim = TrackOverlayManager.lastAppContext != null
                && new Prefs(TrackOverlayManager.lastAppContext).featureRadarDim()
                && ForegroundState.isRadarAppPackage(ForegroundState.get());
        TrackOverlayManager.applyContentDimAlpha((keepVolumeDim || keepRadarDim) ? 0.18f : 1f);
        YandexMusicReactionOverlayHelper.applyDimMirror(TrackOverlayManager.lastAppContext, (keepVolumeDim || keepRadarDim) ? 0.18f : 1f);
    }

    static void resetFixedWindowEditState() {
        TrackOverlayManager.fixedWindowEditMode = false;
        TrackOverlayManager.resizingFixedWindow = false;
        TrackOverlayManager.pinchStartSpanX = 0f;
        TrackOverlayManager.pinchStartWidth = 0;
    }

    static void resetTouchState() {
        TrackOverlayManager.dragging = false;
        TrackOverlayManager.dragArmed = false;
        TrackOverlayManager.longPressTriggered = false;
        TrackOverlayManager.pendingLongPressTask = null;
        TrackOverlayManager.downX = 0;
        TrackOverlayManager.downY = 0;
        TrackOverlayManager.downGravity = 0;
        TrackOverlayManager.touchX = 0f;
        TrackOverlayManager.touchY = 0f;
        TrackOverlayManager.cancelAlbumArtSingleTapCallback();
        TrackOverlayManager.lastTapUpMs = 0L;
        TrackOverlayManager.lastAlbumArtTapUpMs = 0L;
        TrackOverlayManager.albumArtTapCount = 0;
    }

    static void resetSeekState() {
        TrackOverlayManager.seekTrackingActive = false;
        TrackOverlayManager.seekTouchActive = false;
        TrackOverlayManager.lastSeekProgressRefreshAt = 0L;
        TrackOverlayManager.cancelSeekCallbacks();
        if (TrackOverlayManager.seekBarView != null) TrackOverlayManager.seekBarView.setProgress(0);
        TrackOverlayManager.lastSeekDebugReason = "reset";
    }

    static void resetRenderedContentState() {
        TrackOverlayManager.lastRenderedText = "";
        TrackOverlayManager.lastTitle = "";
        TrackOverlayManager.lastArtist = "";
        TrackOverlayManager.lastAlbumArt = null;
        TrackOverlayManager.controlsVisible = false;
        TrackOverlayManager.lastDesign = -1;
    }

    static void resetSessionTimingState() {
        TrackOverlayManager.testModeUntilAt = 0L;
        TrackOverlayManager.volumeDimUntilAt = 0L;
        TrackOverlayManager.albumArtTemporaryHideUntilAt = 0L;
        TrackOverlayManager.sessionVisibleUntilAt = 0L;
        TrackOverlayManager.sessionContinuous = false;
        TrackOverlayManager.pauseHideFrozen = false;
        TrackOverlayManager.sessionRecoveryRestartRequested = false;
        TrackOverlayManager.transientRecoveryNotBeforeAt = 0L;
        TrackOverlayManager.lastControlledRecoveryAt = 0L;
    }

    static String safeKey(TrackSnapshot track) {
        if (track == null) return "";
        return TrackOverlayManager.clean(track.sourcePackage) + "|" + TrackOverlayManager.clean(track.artist) + "|" + TrackOverlayManager.clean(track.title);
    }

    static void syncSeekSessionState(TrackSnapshot snapshot) {
        if (snapshot == null || !snapshot.hasText()) return;
        if (TrackOverlayManager.seekSession.matches(snapshot)) {
            if (snapshot.hasSeekRange()) {
                TrackOverlayManager.seekSession.updateFromSnapshot(snapshot);
            } else {
                TrackOverlayManager.seekSession.markPlaying(snapshot.playing);
            }
            return;
        }
        if (snapshot.hasSeekRange()) {
            TrackOverlayManager.seekSession.updateFromSnapshot(snapshot);
        } else {
            TrackOverlayManager.seekSession.reset();
        }
    }

    static boolean hasEffectiveSeekRange() {
        return TrackOverlayManager.lastTrackSnapshot != null
                && TrackOverlayManager.lastTrackSnapshot.hasText()
                && (TrackOverlayManager.lastTrackSnapshot.hasSeekRange() || (TrackOverlayManager.seekSession.matches(TrackOverlayManager.lastTrackSnapshot) && TrackOverlayManager.seekSession.hasRange()));
    }

    static long effectiveSeekDurationMs() {
        if (TrackOverlayManager.lastTrackSnapshot != null && TrackOverlayManager.lastTrackSnapshot.durationMs > 1000L) return TrackOverlayManager.lastTrackSnapshot.durationMs;
        return TrackOverlayManager.seekSession.hasRange() ? TrackOverlayManager.seekSession.durationMs() : -1L;
    }

    static long effectiveSeekPositionMs() {
        if (TrackOverlayManager.lastTrackSnapshot != null && TrackOverlayManager.lastTrackSnapshot.hasSeekRange()) {
            return Math.max(0L, TrackOverlayManager.lastTrackSnapshot.positionMs);
        }
        if (TrackOverlayManager.lastTrackSnapshot != null && TrackOverlayManager.seekSession.matches(TrackOverlayManager.lastTrackSnapshot) && TrackOverlayManager.seekSession.hasRange()) {
            return TrackOverlayManager.seekSession.estimatePositionNow();
        }
        return -1L;
    }

    static DisplayMetrics getRealDisplayMetrics(Context c) {
        DisplayMetrics out = new DisplayMetrics();
        DisplayMetrics res = c.getResources().getDisplayMetrics();
        out.density = res.density;
        out.scaledDensity = res.scaledDensity;
        int rw = res.widthPixels;
        int rh = res.heightPixels;
        try {
            if (TrackOverlayManager.wm != null && Build.VERSION.SDK_INT >= 30) {
                WindowMetrics metrics = TrackOverlayManager.wm.getCurrentWindowMetrics();
                Rect b = metrics.getBounds();
                if (b.width() > 0 && b.height() > 0) {
                    rw = b.width();
                    rh = b.height();
                }
            }
        } catch (Exception ignored) {}
        try {
            if (TrackOverlayManager.wm != null && (rw <= 0 || rh <= 0)) {
                Display d = TrackOverlayManager.wm.getDefaultDisplay();
                if (d != null) {
                    android.graphics.Point size = new android.graphics.Point();
                    d.getRealSize(size);
                    if (size.x > 0 && size.y > 0) {
                        rw = size.x;
                        rh = size.y;
                    }
                }
            }
        } catch (Exception ignored) {}
        try {
            int orientation = c.getResources().getConfiguration().orientation;
            if (orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT && rw > rh) {
                int tmp = rw;
                rw = rh;
                rh = tmp;
            } else if (orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE && rh > rw) {
                int tmp = rw;
                rw = rh;
                rh = tmp;
            }
        } catch (Exception ignored) {}
        out.widthPixels = Math.max(rw, Ui.dp(c, 320));
        out.heightPixels = Math.max(rh, Ui.dp(c, 320));
        return out;
    }

    static boolean isReverseBlocked(Context c) {
        if (c == null) c = TrackOverlayManager.lastAppContext;
        if (c == null) return false;
        Prefs prefs = new Prefs(c);
        if (prefs.reverseBehavior() == Prefs.REVERSE_BEHAVIOR_DEFAULT) {
            return ForegroundState.isReverseCameraActive() || prefs.reverseActivePersisted();
        }
        return ForegroundState.hasRecentReverseCameraSignal();
    }

    static void applyTrackText(Prefs p, String title, String artist) {
        if (TrackOverlayManager.lineView == null) return;
        TrackOverlayManager.DisplayTextSpec spec = TrackOverlayManager.buildDisplayTextSpec(title, artist, p);
        if (!spec.hasArtistSpan()) {
            TrackOverlayManager.lineView.setTextColor(spec.hasTitleSpan() ? p.titleColor() : p.artistColor());
            TrackOverlayManager.lineView.setText(spec.plainText);
            return;
        }
        SpannableStringBuilder sb = new SpannableStringBuilder();
        sb.append(spec.plainText);
        sb.setSpan(new ForegroundColorSpan(p.artistColor()), spec.artistStart, spec.artistEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (spec.hasTitleSpan()) {
            sb.setSpan(new ForegroundColorSpan(p.titleColor()), spec.titleStart, spec.titleEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        TrackOverlayManager.lineView.setText(sb);
    }
}
