package com.navioverlay.car.engine;

import android.content.Context;
import com.navioverlay.car.core.Logx;
import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.overlay.TrackOverlayManager;

/** Единственное место, где принимается решение показывать overlay или нет. */
public final class StateEngine {
    private static final long SAME_TRACK_SUPPRESS_MS = 6000L;
    private static volatile String lastDecisionReason = "init";

    private final Context app;
    private final Prefs prefs;
    private String lastShownKey = "";
    private String lastShownPackage = "";
    private String lastShownTitle = "";
    private String lastShownArtist = "";
    private long lastShownAt = 0L;
    private boolean wasNavigatorVisible = false;
    private boolean wasPlayerActive = false;
    private boolean wasTrackPlaying = false;
    private boolean wasReverseCameraActive = false;
    private boolean wasVolumeUiActive = false;
    private boolean wasRadarUiActive = false;
    private long pausedVisibleUntilAt = 0L;
    private long lastDebugAt = 0L;
    private static final long PAUSED_HOLD_MS = 2500L;

    public StateEngine(Context context) {
        app = context.getApplicationContext();
        prefs = new Prefs(app);
    }

    public int tick(AppStateDetector.Result appState, TrackSnapshot track) {
        if (!prefs.enabled()) {
            setDecisionReason("disabled");
            TrackOverlayManager.hideNow();
            return 2500;
        }
        boolean reverseBlocked = appState != null && appState.reverseCameraActive;
        if (reverseBlocked) {
            setDecisionReason("hide_reverse_camera");
            wasNavigatorVisible = false;
            wasReverseCameraActive = true;
            lastShownKey = "";
            lastShownPackage = "";
            lastShownTitle = "";
            lastShownArtist = "";
            TrackOverlayManager.hideForReverse(app);
            debug(System.currentTimeMillis(), "reverse blocked before show");
            return 1000;
        }
        if (appState == null) {
            setDecisionReason("app_state_null");
            return 2500;
        }
        boolean miuiRestoreAfterNav = prefs.isMiuiCompatibilityMode()
                && !wasNavigatorVisible
                && appState.navigatorVisible
                && com.navioverlay.car.services.ForegroundState.isTransientPackage(appState.foregroundPackage);
        if (appState.volumeUiActive) {
            if (miuiRestoreAfterNav) {
                debug(System.currentTimeMillis(), "skip volume hold on miui restore fg=" + appState.foregroundPackage);
            } else {
            boolean topwayVolumeContext = prefs.isTopwayCompatibilityMode()
                    && com.navioverlay.car.services.ForegroundState.isTopwayVolumeContext();
            boolean persistentDisplay = prefs.displayWhilePlaying();
            boolean activeTimedSession = TrackOverlayManager.shouldSessionBeVisibleNow();
            boolean presentedOverlay = TrackOverlayManager.isSessionCurrentlyPresentedNow();
            boolean shouldHoldVolume = topwayVolumeContext || persistentDisplay || activeTimedSession || presentedOverlay;
            setDecisionReason(shouldHoldVolume ? "hold_volume_ui" : "hide_volume_ui");
            wasNavigatorVisible = true;
            wasVolumeUiActive = true;
            if (prefs.featureVolumeDim()) {
                TrackOverlayManager.dimTemporarily(app);
            }
            if (!shouldHoldVolume) {
                TrackOverlayManager.hide();
                debug(System.currentTimeMillis(), "standard volume ui hide fg=" + appState.foregroundPackage);
                return 350;
            }
            debug(System.currentTimeMillis(), (topwayVolumeContext ? "topway" : "persistent") + " volume hold fg=" + appState.foregroundPackage);
            return 900;
            }
        }
        if (appState.radarUiActive) {
            boolean persistentDisplay = prefs.displayWhilePlaying();
            boolean activeTimedSession = TrackOverlayManager.shouldSessionBeVisibleNow();
            boolean presentedOverlay = TrackOverlayManager.isSessionCurrentlyPresentedNow();
            boolean shouldHoldRadar = persistentDisplay || activeTimedSession || presentedOverlay;
            setDecisionReason(shouldHoldRadar ? "hold_radar_ui" : "hide_radar_ui");
            wasNavigatorVisible = true;
            wasRadarUiActive = true;
            if (prefs.featureRadarDim()) {
                TrackOverlayManager.dimTemporarily(app);
            }
            if (!shouldHoldRadar) {
                TrackOverlayManager.hide();
                debug(System.currentTimeMillis(), "radar ui hide fg=" + appState.foregroundPackage);
                return 350;
            }
            debug(System.currentTimeMillis(), "radar hold fg=" + appState.foregroundPackage);
            return 900;
        }

        boolean floating = prefs.featureFloating();
        boolean nav = floating || appState.navigatorVisible;
        boolean hasTrack = track != null && track.hasText();
        long now = System.currentTimeMillis();
        boolean canResumePaused = hasTrack && (TrackSnapshot.SOURCE_MEDIA_SESSION.equals(track.sourceType)
                || TrackSnapshot.SOURCE_NOTIFICATION.equals(track.sourceType));
        boolean playingNow = hasTrack && track.playing;
        if (prefs.pauseBehavior() == Prefs.PAUSE_BEHAVIOR_KEEP && canResumePaused) {
            if (wasTrackPlaying && !playingNow) {
                TrackOverlayManager.pauseAutoHideForPause();
            } else if (!wasTrackPlaying && playingNow) {
                TrackOverlayManager.resumeAutoHideAfterPause(app);
            }
        }
        if (canResumePaused && wasTrackPlaying && !playingNow && prefs.pauseBehavior() == Prefs.PAUSE_BEHAVIOR_SHORT) {
            pausedVisibleUntilAt = now + PAUSED_HOLD_MS;
        } else if (playingNow) {
            pausedVisibleUntilAt = 0L;
        }
        boolean activePlayer;
        switch (prefs.pauseBehavior()) {
            case Prefs.PAUSE_BEHAVIOR_HIDE:
                activePlayer = playingNow;
                break;
            case Prefs.PAUSE_BEHAVIOR_SHORT:
                activePlayer = hasTrack && (playingNow
                        || TrackSnapshot.SOURCE_LAST_GOOD.equals(track.sourceType)
                        || (canResumePaused && now < pausedVisibleUntilAt));
                break;
            case Prefs.PAUSE_BEHAVIOR_KEEP:
            default:
                activePlayer = hasTrack && (playingNow
                        || TrackSnapshot.SOURCE_MEDIA_SESSION.equals(track.sourceType)
                        || TrackSnapshot.SOURCE_NOTIFICATION.equals(track.sourceType)
                        || TrackSnapshot.SOURCE_LAST_GOOD.equals(track.sourceType));
                break;
        }
        boolean enteredNavigator = !wasNavigatorVisible;
        boolean softRecoveryMode = prefs.featureSoftRecoverySystemWindows();
        boolean conflictOverlay = prefs.isConflictApp(appState.foregroundPackage);
        boolean recentTransientUi = softRecoveryMode && com.navioverlay.car.services.ForegroundState.hasRecentTransientUi();
        boolean persistRadarContext = prefs.isPersistOverlayApp(appState.foregroundPackage)
                && com.navioverlay.car.services.ForegroundState.isRadarAppPackage(appState.foregroundPackage);
        if (persistRadarContext && prefs.featureRadarDim()) {
            TrackOverlayManager.dimTemporarily(app);
        }

        if (!nav) {
            if (recentTransientUi) {
                setDecisionReason("hold_recent_transient_nav_false");
                wasNavigatorVisible = true;
                TrackOverlayManager.noteTransientInterruption(app, 2400L);
                debug(now, "hold: recent transient while nav=false fg=" + appState.foregroundPackage);
                return 700;
            }
            setDecisionReason("hide_nav_false");
            wasNavigatorVisible = false;
            wasPlayerActive = false;
            wasTrackPlaying = false;
            wasRadarUiActive = false;
            pausedVisibleUntilAt = 0L;
            TrackOverlayManager.hideNow();
            debug(now, "sleep: nav=false fg=" + appState.foregroundPackage);
            return 3000;
        }

        if (softRecoveryMode && appState.transientOverlay) {
            setDecisionReason("hold_soft_transient_overlay");
            wasNavigatorVisible = true;
            TrackOverlayManager.noteTransientInterruption(app, 2400L);
            debug(now, "transient overlay soft-hold fg=" + appState.foregroundPackage);
            return 900;
        }

        if (!activePlayer) {
            if (recentTransientUi) {
                setDecisionReason("hold_recent_transient_music_false");
                wasNavigatorVisible = true;
                TrackOverlayManager.noteTransientInterruption(app, 2400L);
                debug(now, "hold: recent transient while music=false fg=" + appState.foregroundPackage);
                return 700;
            }
            setDecisionReason("hide_music_inactive");
            wasNavigatorVisible = true;
            wasPlayerActive = false;
            wasTrackPlaying = false;
            wasRadarUiActive = false;
            TrackOverlayManager.hideNow();
            debug(now, "nav=true music=false fg=" + appState.foregroundPackage);
            return 1500;
        }

        if (prefs.isMiuiCompatibilityMode()
                && enteredNavigator
                && appState.transientOverlay
                && hasTrack
                && activePlayer) {
            setDecisionReason("show_overlay_miui_restore");
            Logx.d("ENGINE miui restore overlay fg=" + appState.foregroundPackage);
            TrackOverlayManager.markRestoreRequired();
            TrackOverlayManager.showTrack(app, track);
            lastShownKey = track.key();
            lastShownPackage = safe(track.sourcePackage);
            lastShownTitle = safe(track.title);
            lastShownArtist = safe(track.artist);
            lastShownAt = now;
            wasNavigatorVisible = true;
            wasPlayerActive = true;
            wasTrackPlaying = playingNow;
            wasReverseCameraActive = false;
            wasVolumeUiActive = false;
            wasRadarUiActive = false;
            return 700;
        }

        if (appState.transientOverlay) {
            setDecisionReason("hold_transient_overlay");
            wasNavigatorVisible = true;
            if (softRecoveryMode || conflictOverlay) {
                TrackOverlayManager.noteTransientInterruption(app, 2400L);
            }
            debug(now, "transient overlay, keep engine warm fg=" + appState.foregroundPackage);
            return 900;
        }

        if (TrackSnapshot.SOURCE_LAST_GOOD.equals(track.sourceType)) {
            setDecisionReason("wait_last_good_metadata");
            wasNavigatorVisible = true;
            debug(now, "waiting fresh metadata, keep polling fg=" + appState.foregroundPackage);
            return 450;
        }

        boolean enteredPlayerActive = !wasPlayerActive;
        boolean restoreAfterReverse = wasReverseCameraActive && hasTrack && activePlayer;
        boolean restoreAfterVolume = wasVolumeUiActive
                && hasTrack
                && activePlayer
                && (prefs.displayWhilePlaying()
                || TrackOverlayManager.shouldSessionBeVisibleNow()
                || TrackOverlayManager.isSessionCurrentlyPresentedNow());
        boolean restoreAfterRadar = wasRadarUiActive
                && hasTrack
                && activePlayer
                && (prefs.displayWhilePlaying()
                || TrackOverlayManager.shouldSessionBeVisibleNow()
                || TrackOverlayManager.isSessionCurrentlyPresentedNow());
        boolean sameTrack = sameLogicalTrack(track, lastShownPackage, lastShownTitle, lastShownArtist);
        boolean changed = !sameTrack;
        boolean sameTrackSuppressed = sameTrack && (now - lastShownAt) < SAME_TRACK_SUPPRESS_MS;
        boolean coolDownPassed = now - lastShownAt > Math.max(1000, Math.min(4000, prefs.displayMs()));
        boolean restoreAfterNav = enteredNavigator && prefs.featureHideWithNavigation();
        boolean restoreWhilePlaying = enteredNavigator && prefs.displayWhilePlaying() && hasTrack;
        boolean shownThisTick = false;
        if ((restoreAfterReverse || restoreAfterVolume || restoreAfterRadar || restoreAfterNav || restoreWhilePlaying || enteredPlayerActive || !sameTrackSuppressed)
                && (changed || restoreAfterReverse || restoreAfterVolume || restoreAfterRadar || restoreAfterNav || restoreWhilePlaying || enteredPlayerActive || (enteredNavigator && coolDownPassed))) {
            setDecisionReason("show_overlay");
            Logx.d("ENGINE show overlay fg=" + appState.foregroundPackage + " reason=" + (floating ? "floating" : appState.reason));
            if (enteredNavigator) {
                TrackOverlayManager.markRestoreRequired();
            }
            TrackOverlayManager.showTrack(app, track);
            shownThisTick = true;
            if (changed) prefs.pushRecentTrack(track.artist, track.title);
            lastShownKey = track.key();
            lastShownPackage = safe(track.sourcePackage);
            lastShownTitle = safe(track.title);
            lastShownArtist = safe(track.artist);
            lastShownAt = now;
        }
        if (!shownThisTick) {
            if (sameTrackSuppressed && !changed) {
                setDecisionReason("suppress_same_track");
            } else {
                setDecisionReason(appState.transientOverlay ? "steady_transient_poll" : "steady_poll");
            }
        }
        wasNavigatorVisible = true;
        wasPlayerActive = true;
        wasTrackPlaying = playingNow;
        wasReverseCameraActive = false;
        wasVolumeUiActive = false;
        wasRadarUiActive = false;
        return appState.transientOverlay ? 900 : 700;
    }

    private void debug(long now, String msg) {
        if (now - lastDebugAt > 5000) {
            lastDebugAt = now;
            Logx.d("ENGINE " + msg);
        }
    }

    private static void setDecisionReason(String reason) {
        lastDecisionReason = reason == null ? "" : reason;
    }

    public static String lastDecisionReason() {
        return lastDecisionReason;
    }

    private static boolean sameLogicalTrack(TrackSnapshot track, String pkg, String title, String artist) {
        if (track == null) return false;
        String currentPkg = safe(track.sourcePackage);
        String currentTitle = safe(track.title);
        String currentArtist = safe(track.artist);
        String shownPkg = safe(pkg);
        String shownTitle = safe(title);
        String shownArtist = safe(artist);
        if (currentPkg.isEmpty() || shownPkg.isEmpty()) return false;
        if (!currentPkg.equals(shownPkg)) return false;
        if (!currentTitle.isEmpty() && !shownTitle.isEmpty() && currentTitle.equals(shownTitle)) {
            return currentArtist.isEmpty() || shownArtist.isEmpty() || currentArtist.equals(shownArtist);
        }
        return false;
    }

    private static String safe(String value) {
        return value == null ? "" : TrackSnapshot.clean(value);
    }
}
