package com.navioverlay.car.overlay;

import android.content.Context;
import android.content.res.ColorStateList;

import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Ui;
import com.navioverlay.car.engine.MusicStateDetector;
import com.navioverlay.car.engine.TrackSnapshot;

final class TrackOverlaySeekDelegate {
    private TrackOverlaySeekDelegate() {}

    static void updateSeekBarVisibility(Context c, Prefs p) {
        if (TrackOverlayManager.seekContainer == null || TrackOverlayManager.seekBarView == null) return;
        boolean previewMode = TrackOverlayManager.isTestModeActive();
        boolean featureEnabled = p.featureSeekBar() && (p.displayWhilePlaying() || previewMode);
        boolean showSeek = featureEnabled && TrackOverlayManager.hasEffectiveSeekRange();
        if (!showSeek) {
            TrackOverlayManager.lastSeekDebugReason = !featureEnabled ? "feature_disabled" : "no_range";
            TrackOverlayManager.seekContainer.setVisibility(android.widget.LinearLayout.GONE);
            TrackOverlayManager.seekBarView.setProgress(0);
            if (featureEnabled && TrackOverlayManager.lastTrackSnapshot != null && TrackOverlayManager.lastTrackSnapshot.hasText()) {
                TrackOverlayManager.lastSeekDebugReason = "waiting_range";
                scheduleSeekProgressUpdates(c, false);
            } else {
                TrackOverlayManager.lastSeekDebugReason = !featureEnabled ? "feature_disabled" : "no_track";
                TrackOverlayManager.cancelSeekCallbacks();
            }
            return;
        }
        TrackOverlayManager.lastSeekDebugReason = "visible";
        TrackOverlayManager.seekContainer.setVisibility(android.widget.LinearLayout.VISIBLE);
        int top = Ui.dp(c, 5);
        int bottom = Ui.dp(c, p.featureControls() ? 3 : 6);
        TrackOverlayManager.seekContainer.setPadding(0, top, 0, bottom);
        applySeekBarColors(p);
        if (!TrackOverlayManager.seekTrackingActive) {
            long duration = Math.max(1L, TrackOverlayManager.effectiveSeekDurationMs());
            long position = Math.max(0L, TrackOverlayManager.effectiveSeekPositionMs());
            int progress = Math.max(0, Math.min(1000, Math.round((position / (float) duration) * 1000f)));
            TrackOverlayManager.seekBarView.setProgress(progress);
        }
        scheduleSeekProgressUpdates(c, false);
    }

    static void applySeekBarColors(Prefs p) {
        if (TrackOverlayManager.seekBarView == null || p == null) return;
        ColorStateList progress = ColorStateList.valueOf(p.seekBarColor());
        ColorStateList thumb = ColorStateList.valueOf(p.seekThumbColor());
        TrackOverlayManager.seekBarView.setProgressTintList(progress);
        TrackOverlayManager.seekBarView.setSecondaryProgressTintList(progress);
        TrackOverlayManager.seekBarView.setProgressBackgroundTintList(ColorStateList.valueOf((p.seekBarColor() & 0x00FFFFFF) | 0x44000000));
        TrackOverlayManager.seekBarView.setThumbTintList(thumb);
    }

    static void scheduleSeekProgressUpdates(Context c, boolean immediate) {
        if (c != null) TrackOverlayManager.lastAppContext = c.getApplicationContext();
        TrackOverlayManager.cancelSeekCallbacks();
        if (TrackOverlayManager.seekBarView == null || TrackOverlayManager.seekContainer == null) return;
        if (TrackOverlayManager.seekTrackingActive) {
            TrackOverlayManager.lastSeekDebugReason = "user_drag";
            return;
        }
        if (TrackOverlayManager.seekTouchActive) {
            TrackOverlayManager.lastSeekDebugReason = "touch_active";
            return;
        }
        if (TrackOverlayManager.contentSoftHidden) {
            TrackOverlayManager.lastSeekDebugReason = "content_hidden";
            return;
        }
        if (!TrackOverlayManager.hostAttached) {
            TrackOverlayManager.lastSeekDebugReason = "host_detached";
            return;
        }
        TrackOverlayManager.lastSeekDebugReason = immediate ? "polling_now" : "polling_wait";
        TrackOverlayManager.h.postDelayed(TrackOverlayManager.seekProgressTask, immediate ? 0L : 850L);
    }

    static void updateSeekProgressOnMain() {
        Context c = TrackOverlayManager.lastAppContext;
        if (c == null || TrackOverlayManager.seekBarView == null || TrackOverlayManager.seekContainer == null) return;
        if (TrackOverlayManager.seekTrackingActive) {
            TrackOverlayManager.lastSeekDebugReason = "user_drag";
            return;
        }
        if (TrackOverlayManager.seekTouchActive) {
            TrackOverlayManager.lastSeekDebugReason = "touch_active";
            return;
        }
        if (TrackOverlayManager.contentSoftHidden) {
            TrackOverlayManager.lastSeekDebugReason = "content_hidden";
            return;
        }
        if (!TrackOverlayManager.hostAttached) {
            TrackOverlayManager.lastSeekDebugReason = "host_detached";
            return;
        }
        Prefs prefs = new Prefs(c);
        if (!prefs.featureSeekBar() || (!prefs.displayWhilePlaying() && !TrackOverlayManager.isTestModeActive())) {
            TrackOverlayManager.lastSeekDebugReason = "feature_disabled";
            return;
        }
        TrackSnapshot current = new MusicStateDetector(c).read();
        TrackSnapshot liveBase;
        if (current != null && current.hasText() && current.hasSeekRange()) liveBase = current;
        else if (TrackOverlayManager.lastTrackSnapshot != null && TrackOverlayManager.lastTrackSnapshot.hasText()) liveBase = TrackOverlayManager.lastTrackSnapshot;
        else liveBase = current;
        current = MusicStateDetector.enrichWithLivePlaybackState(c, liveBase);
        if (current == null || !current.hasText()) {
            TrackOverlayManager.lastSeekDebugReason = "no_track";
            if (TrackOverlayManager.lastTrackSnapshot != null && TrackOverlayManager.lastTrackSnapshot.hasText()) {
                scheduleSeekProgressUpdates(c, false);
            } else {
                TrackOverlayManager.cancelSeekCallbacks();
            }
            return;
        }
        TrackOverlayManager.syncSeekSessionState(current);
        if (!TrackOverlayManager.safeKey(current).equals(TrackOverlayManager.safeKey(TrackOverlayManager.lastTrackSnapshot))) {
            TrackOverlayManager.lastTrackSnapshot = current;
        } else {
            long duration = current.durationMs > 1000L ? current.durationMs : TrackOverlayManager.effectiveSeekDurationMs();
            long position = current.positionMs >= 0L ? current.positionMs : TrackOverlayManager.effectiveSeekPositionMs();
            TrackOverlayManager.lastTrackSnapshot = new TrackSnapshot(
                    current.sourcePackage,
                    current.title,
                    current.artist,
                    current.playing,
                    current.sourceType,
                    current.albumArt != null ? current.albumArt : TrackOverlayManager.lastTrackSnapshot.albumArt,
                    duration,
                    position
            );
        }
        if (!TrackOverlayManager.hasEffectiveSeekRange()) {
            TrackOverlayManager.lastSeekDebugReason = "no_range";
            if (TrackOverlayManager.seekContainer.getVisibility() == android.widget.LinearLayout.VISIBLE) {
                updateSeekBarVisibility(c, prefs);
            }
            scheduleSeekProgressUpdates(c, false);
            return;
        }
        if (TrackOverlayManager.seekContainer.getVisibility() != android.widget.LinearLayout.VISIBLE) {
            updateSeekBarVisibility(c, prefs);
        }
        long duration = Math.max(1L, TrackOverlayManager.effectiveSeekDurationMs());
        long position = Math.max(0L, TrackOverlayManager.effectiveSeekPositionMs());
        int progress = Math.max(0, Math.min(1000, Math.round((position / (float) duration) * 1000f)));
        TrackOverlayManager.seekBarView.setProgress(progress);
        TrackOverlayManager.lastSeekProgressRefreshAt = System.currentTimeMillis();
        TrackOverlayManager.lastSeekDebugReason = "polling";
        scheduleSeekProgressUpdates(c, false);
    }

    static void trySeekCurrentPosition(int progress) {
        if (TrackOverlayManager.lastTrackSnapshot == null || !TrackOverlayManager.lastTrackSnapshot.hasText()) return;
        Context c = TrackOverlayManager.lastAppContext;
        if (c == null) return;
        long duration = TrackOverlayManager.effectiveSeekDurationMs();
        if (duration <= 0L) return;
        long target = Math.min(duration, Math.max(0L, Math.round((progress / 1000f) * duration)));
        boolean ok = MusicStateDetector.seekTo(c, TrackOverlayManager.lastTrackSnapshot.sourcePackage, target);
        TrackOverlayManager.lastSeekDebugReason = ok ? "seek_ok" : "seek_failed";
        if (ok) {
            TrackOverlayManager.lastTrackSnapshot = new TrackSnapshot(
                    TrackOverlayManager.lastTrackSnapshot.sourcePackage,
                    TrackOverlayManager.lastTrackSnapshot.title,
                    TrackOverlayManager.lastTrackSnapshot.artist,
                    TrackOverlayManager.lastTrackSnapshot.playing,
                    TrackOverlayManager.lastTrackSnapshot.sourceType,
                    TrackOverlayManager.lastTrackSnapshot.albumArt,
                    duration,
                    target
            );
            TrackOverlayManager.seekSession.applyUserSeek(target);
        }
    }
}
