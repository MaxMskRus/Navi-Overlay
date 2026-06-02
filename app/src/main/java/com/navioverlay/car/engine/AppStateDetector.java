package com.navioverlay.car.engine;

import android.content.Context;
import android.text.TextUtils;
import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.services.ForegroundDetector;
import com.navioverlay.car.services.ForegroundState;

/**
 * Определяет, действительно ли выбранный навигатор сейчас является основным экраном.
 * Главный источник — AccessibilityService. UsageStats используется только как запасной вариант.
 */
public final class AppStateDetector {
    private static final long REVERSE_HIDE_30S_MS = 30_000L;
    private static final long REVERSE_POLICY_RELEASE_STABLE_MS = 1_200L;
    private static final long REVERSE_POLICY_TRACK_MIN_HOLD_MS = 2_500L;
    private static final long REVERSE_TOPWAY_DEFAULT_FAILSAFE_MS = 45_000L;
    private static final long XIAOMI_HOME_TRIGGER_DEBOUNCE_MS = 900L;
    private static final long XIAOMI_HOME_FALLBACK_SUPPRESS_MS = 4500L;
    private final Context app;
    private final Prefs prefs;
    private long lastNavigatorVisibleAt = 0L;
    private boolean reversePolicyActive = false;
    private long reversePolicyStartedAt = 0L;
    private long reversePolicyUntilAt = 0L;
    private String reverseTrackKeyAtStart = "";
    private long reversePolicyReleaseCandidateAt = 0L;
    private static final long SHORT_OTHER_APP_GRACE_MS = 4500L;

    public AppStateDetector(Context context) {
        app = context.getApplicationContext();
        prefs = new Prefs(app);
    }

    public Result read(TrackSnapshot track) {
        long now = System.currentTimeMillis();
        long graceMs = Math.max(5000L, prefs.navGraceMs());
        boolean filterDisabled = !prefs.showOnlyWithTrigger();
        boolean accEnabled = ForegroundDetector.isAccessibilityEnabled(app);
        int reverseMode = prefs.reverseBehavior();
        boolean miuiCompat = prefs.isMiuiCompatibilityMode();
        boolean topwayCompat = prefs.isTopwayCompatibilityMode();

        String accessibilityPkg = TrackSnapshot.clean(ForegroundState.get());
        long accessibilityAge = ForegroundState.ageMs();
        boolean accessibilityFresh = !accessibilityPkg.isEmpty() && accessibilityAge < 5000L;

        String usagePkg = TrackSnapshot.clean(ForegroundDetector.currentByUsage(app));
        String pkg = !accessibilityPkg.isEmpty() ? accessibilityPkg : usagePkg;
        String self = app.getPackageName();

        boolean reverseSignalNow = ForegroundState.hasRecentReverseCameraSignal()
                || ForegroundState.isReverseCameraPackage(accessibilityPkg)
                || ForegroundState.isReverseCameraPackage(usagePkg);
        boolean reverseCameraForeground = reverseSignalNow
                || (reverseMode == Prefs.REVERSE_BEHAVIOR_DEFAULT
                && (ForegroundState.isReverseCameraActive() || prefs.reverseActivePersisted()));
        boolean volumeUiForeground = ForegroundState.isVolumeUiActive()
                || ForegroundState.isVolumeUiPackage(accessibilityPkg)
                || ForegroundState.isVolumeUiPackage(usagePkg);
        String radarPkg = ForegroundState.isRadarAppPackage(accessibilityPkg) ? accessibilityPkg
                : (ForegroundState.isRadarAppPackage(usagePkg) ? usagePkg : "");
        boolean radarUiForeground = !radarPkg.isEmpty() && !prefs.isConflictApp(radarPkg);
        boolean radarPersistApp = !radarPkg.isEmpty() && prefs.isPersistOverlayApp(radarPkg);
        boolean transientWindow = ForegroundState.isTransientSystemWindow()
                || ForegroundState.hasRecentTransientUi()
                || ForegroundState.isTransientPackage(accessibilityPkg)
                || ForegroundState.isTransientPackage(usagePkg);
        boolean selfOnScreen = (self.equals(accessibilityPkg) && accessibilityFresh)
                || self.equals(usagePkg);
        boolean recentXiaomiHomeForTrigger = miuiCompat
                && prefs.featureHideWithNavigation()
                && ForegroundState.hasRecentXiaomiHomeLauncher(XIAOMI_HOME_TRIGGER_DEBOUNCE_MS);
        boolean recentXiaomiHomeForFallback = miuiCompat
                && prefs.featureHideWithNavigation()
                && ForegroundState.hasRecentXiaomiHomeLauncher(XIAOMI_HOME_FALLBACK_SUPPRESS_MS);
        boolean topwayLauncherForeground = topwayCompat
                && prefs.featureHideWithNavigation()
                && (ForegroundState.isTopwayLauncherPackage(accessibilityPkg)
                || ForegroundState.isTopwayLauncherPackage(usagePkg));
        boolean recentTopwayLauncherForFallback = topwayCompat
                && prefs.featureHideWithNavigation()
                && ForegroundState.hasRecentTopwayLauncher(XIAOMI_HOME_FALLBACK_SUPPRESS_MS);

        boolean reversePolicyHold = applyReversePolicy(now, reverseSignalNow, accessibilityPkg, usagePkg, track, self, topwayCompat);
        if (reverseCameraForeground || reversePolicyHold) {
            prefs.setLastSystemWindow("reverse");
            String reason = reversePolicyHold && !reverseCameraForeground
                    ? reversePolicyReason()
                    : "Активен режим заднего хода / камера заднего вида";
            return new Result(false, pkg, true, reason, true, volumeUiForeground);
        }

        if (filterDisabled) {
            return new Result(true, "disabled-filter", false, "Фильтр навигатора выключен", false, volumeUiForeground);
        }

        if (prefs.isTrigger(accessibilityPkg) && !recentXiaomiHomeForTrigger) {
            ForegroundState.clearRadarUiSignal();
            lastNavigatorVisibleAt = now;
            return new Result(true, accessibilityPkg, false, "Навигатор на экране", false, ForegroundState.isVolumeUiActive());
        }

        boolean accessibilityDecisiveOtherApp = accEnabled
                && accessibilityFresh
                && !accessibilityPkg.isEmpty()
                && !ForegroundState.isTransientPackage(accessibilityPkg)
                && !prefs.isTrigger(accessibilityPkg)
                && !self.equals(accessibilityPkg);
        if (prefs.isTrigger(usagePkg) && !accessibilityDecisiveOtherApp && !recentXiaomiHomeForTrigger) {
            ForegroundState.clearRadarUiSignal();
            prefs.setLastTrigger(usagePkg);
            lastNavigatorVisibleAt = now;
            return new Result(true, usagePkg, false,
                    accEnabled ? "Навигатор определён через UsageStats" : "Навигатор определён через UsageStats, Accessibility выключен",
                    false, ForegroundState.isVolumeUiActive());
        }
        boolean accessibilityOtherApp = accEnabled
                && accessibilityFresh
                && !accessibilityPkg.isEmpty()
                && !ForegroundState.isTransientPackage(accessibilityPkg)
                && !prefs.isTrigger(accessibilityPkg)
                && !self.equals(accessibilityPkg);
        boolean usageOtherApp = !usagePkg.isEmpty()
                && !ForegroundState.isTransientPackage(usagePkg)
                && !prefs.isTrigger(usagePkg)
                && !self.equals(usagePkg);
        boolean accessibilityConflictApp = accessibilityOtherApp && prefs.isConflictApp(accessibilityPkg);
        boolean usageConflictApp = usageOtherApp && prefs.isConflictApp(usagePkg);
        boolean accessibilityPersistApp = accessibilityOtherApp
                && prefs.isPersistOverlayApp(accessibilityPkg)
                && !prefs.isConflictApp(accessibilityPkg);
        boolean usagePersistApp = usageOtherApp
                && prefs.isPersistOverlayApp(usagePkg)
                && !prefs.isConflictApp(usagePkg);
        boolean canUseLastTriggerFallback = transientWindow
                || (TextUtils.isEmpty(accessibilityPkg) && TextUtils.isEmpty(usagePkg));

        if (volumeUiForeground) {
            prefs.setLastSystemWindow("volume");
        }

        if (radarUiForeground
                && !radarPersistApp
                && !topwayLauncherForeground
                && !recentTopwayLauncherForFallback
                && (now - lastNavigatorVisibleAt < graceMs || prefs.displayWhilePlaying())) {
            lastNavigatorVisibleAt = now;
            prefs.setLastSystemWindow("radar");
            return new Result(true, radarPkg, true, "Антирадар поверх навигатора", false, volumeUiForeground, true);
        }

        if (transientWindow
                && now - lastNavigatorVisibleAt < graceMs
                && !recentXiaomiHomeForFallback
                && !recentTopwayLauncherForFallback) {
            prefs.setLastSystemWindow("transient");
            return new Result(true, pkg, true, "Временное системное окно поверх навигатора", false, volumeUiForeground);
        }

        if ((accessibilityConflictApp || usageConflictApp) && now - lastNavigatorVisibleAt < graceMs) {
            String conflictPkg = accessibilityConflictApp ? accessibilityPkg : usagePkg;
            prefs.setLastSystemWindow("conflict");
            return new Result(true, conflictPkg, true, "Внешнее окно из списка конфликтующих приложений", false, volumeUiForeground);
        }

        boolean allowPersistOverlayHold = now - lastNavigatorVisibleAt < graceMs
                || (prefs.displayWhilePlaying() && !prefs.featureHideWithNavigation());
        if ((accessibilityPersistApp || usagePersistApp)
                && allowPersistOverlayHold
                && !topwayLauncherForeground
                && !recentTopwayLauncherForFallback) {
            String persistPkg = accessibilityPersistApp ? accessibilityPkg : usagePkg;
            prefs.setLastSystemWindow("persist_app");
            return new Result(true, persistPkg, false, "Окно удерживается поверх выбранного внешнего приложения", false, volumeUiForeground, false);
        }

        if (prefs.featureSoftRecoverySystemWindows()
                && (accessibilityOtherApp || usageOtherApp)
                && now - lastNavigatorVisibleAt < Math.min(graceMs, SHORT_OTHER_APP_GRACE_MS)
                && !recentTopwayLauncherForFallback) {
            String transientPkg = !accessibilityPkg.isEmpty() ? accessibilityPkg : usagePkg;
            prefs.setLastSystemWindow("transient");
            return new Result(true, transientPkg, true, "Короткое внешнее окно поверх навигатора", false, volumeUiForeground);
        }

        if (accessibilityOtherApp) {
            return new Result(false, accessibilityPkg, false, "Открыто другое приложение", false, volumeUiForeground);
        }

        if (usageOtherApp) {
            return new Result(false, usagePkg, false,
                    accEnabled ? "Навигатор свернут, на экране другое приложение" : "UsageStats показывает другое приложение",
                    false, volumeUiForeground);
        }

        String lastTrigger = TrackSnapshot.clean(ForegroundState.lastTrigger());
        long lastTriggerAgeMs = ForegroundState.lastTriggerAgeMs();
        if (lastTrigger.isEmpty()) {
            lastTrigger = TrackSnapshot.clean(prefs.lastTriggerPackage());
            long persistedAt = prefs.lastTriggerAt();
            lastTriggerAgeMs = persistedAt > 0L ? Math.max(0L, now - persistedAt) : Long.MAX_VALUE;
        }
        if (miuiCompat
                && prefs.featureHideWithNavigation()
                && canUseLastTriggerFallback
                && recentXiaomiHomeForFallback
                && !lastTrigger.isEmpty()
                && lastTriggerAgeMs < 1800L
                && !selfOnScreen
                && (TextUtils.isEmpty(usagePkg) || ForegroundState.isTransientPackage(usagePkg))) {
            return new Result(true, lastTrigger, true,
                    "MIUI launcher хвост после возврата навигатора",
                    false, volumeUiForeground);
        }
        if (canUseLastTriggerFallback
                && !lastTrigger.isEmpty()
                && lastTriggerAgeMs < graceMs
                && !selfOnScreen
                && !recentXiaomiHomeForFallback
                && !recentTopwayLauncherForFallback) {
            return new Result(true, lastTrigger, true,
                    accEnabled ? "Accessibility временно без данных, используем последний навигатор" : "Accessibility выключен, используем последний навигатор",
                    false, volumeUiForeground);
        }

        if (!accEnabled) {
            return new Result(false, usagePkg, false, "Спец. возможности выключены — навигатор определяется нестабильно", false, volumeUiForeground);
        }

        return new Result(false, pkg, false, "Навигатор не на экране", false, volumeUiForeground);
    }

    private boolean applyReversePolicy(long now, boolean reverseSignalNow, String accessibilityPkg, String usagePkg, TrackSnapshot track, String selfPackage, boolean topwayCompat) {
        int mode = prefs.reverseBehavior();
        if (reverseSignalNow) {
            reversePolicyActive = mode != Prefs.REVERSE_BEHAVIOR_DEFAULT
                    || (topwayCompat && mode == Prefs.REVERSE_BEHAVIOR_DEFAULT && ForegroundState.isTopwayReverseSignal());
            reversePolicyStartedAt = now;
            reversePolicyUntilAt = mode == Prefs.REVERSE_BEHAVIOR_30S ? now + REVERSE_HIDE_30S_MS : 0L;
            reverseTrackKeyAtStart = track != null && track.hasText() ? track.key() : "";
            reversePolicyReleaseCandidateAt = 0L;
            return false;
        }
        if (!reversePolicyActive) return false;
        boolean navigatorVisible = isNavigatorReturnedForReverse(accessibilityPkg, usagePkg, selfPackage);
        boolean stableScreen = isStableForegroundScreen(accessibilityPkg, usagePkg, selfPackage);
        boolean newTrack = track != null && track.hasText() && !track.key().equals(reverseTrackKeyAtStart);
        switch (mode) {
            case Prefs.REVERSE_BEHAVIOR_DEFAULT:
                boolean topwaySignalActive = topwayCompat && ForegroundState.hasRecentReverseCameraSignal();
                boolean persistedReverseActive = prefs.reverseActivePersisted();
                if (topwaySignalActive) {
                    reversePolicyReleaseCandidateAt = 0L;
                    return true;
                }
                if (navigatorVisible && reverseReleaseConditionStable(now)) {
                    releaseReversePolicyHold();
                    return false;
                }
                boolean allowStableScreenRelease = prefs.displayWhilePlaying()
                        || prefs.featureFloating()
                        || !prefs.showOnlyWithTrigger();
                if (allowStableScreenRelease
                        && stableScreen
                        && reverseReleaseConditionStable(now)) {
                    releaseReversePolicyHold();
                    return false;
                }
                if (persistedReverseActive) {
                    reversePolicyReleaseCandidateAt = 0L;
                    return true;
                }
                if (now - reversePolicyStartedAt >= REVERSE_TOPWAY_DEFAULT_FAILSAFE_MS) {
                    releaseReversePolicyHold();
                    return false;
                }
                if (!navigatorVisible && !stableScreen) reversePolicyReleaseCandidateAt = 0L;
                return true;
            case Prefs.REVERSE_BEHAVIOR_UNTIL_NAVIGATOR:
                if (navigatorVisible && reverseReleaseConditionStable(now)) {
                    releaseReversePolicyHold();
                    return false;
                }
                if (!navigatorVisible) reversePolicyReleaseCandidateAt = 0L;
                return true;
            case Prefs.REVERSE_BEHAVIOR_30S:
                if (reversePolicyUntilAt > 0L && now >= reversePolicyUntilAt) {
                    releaseReversePolicyHold();
                    return false;
                }
                return true;
            case Prefs.REVERSE_BEHAVIOR_UNTIL_NAVIGATOR_OR_TRACK:
                if (navigatorVisible && reverseReleaseConditionStable(now)) {
                    releaseReversePolicyHold();
                    return false;
                }
                if (!navigatorVisible && newTrack && now - reversePolicyStartedAt >= REVERSE_POLICY_TRACK_MIN_HOLD_MS
                        && reverseReleaseConditionStable(now)) {
                    releaseReversePolicyHold();
                    return false;
                }
                if (!navigatorVisible && !newTrack) reversePolicyReleaseCandidateAt = 0L;
                return true;
            case Prefs.REVERSE_BEHAVIOR_UNTIL_STABLE_SCREEN:
            case Prefs.REVERSE_BEHAVIOR_INVISIBLE_UNTIL_EXIT:
                if (stableScreen && reverseReleaseConditionStable(now)) {
                    releaseReversePolicyHold();
                    return false;
                }
                if (!stableScreen) reversePolicyReleaseCandidateAt = 0L;
                return true;
            default:
                resetReversePolicy();
                return false;
        }
    }

    private String reversePolicyReason() {
        switch (prefs.reverseBehavior()) {
            case Prefs.REVERSE_BEHAVIOR_UNTIL_NAVIGATOR:
                return "Задний ход: ждём возврат навигатора";
            case Prefs.REVERSE_BEHAVIOR_30S:
                return "Задний ход: скрываем окно на 30 секунд";
            case Prefs.REVERSE_BEHAVIOR_UNTIL_NAVIGATOR_OR_TRACK:
                return "Задний ход: ждём навигатор или новый трек";
            case Prefs.REVERSE_BEHAVIOR_UNTIL_STABLE_SCREEN:
                return "Задний ход: ждём появление обычного экрана";
            case Prefs.REVERSE_BEHAVIOR_INVISIBLE_UNTIL_EXIT:
                return "Задний ход: делаем окно невидимым до безопасного возврата";
            default:
                return "Задний ход: стандартная логика TS10S ждёт подтверждённый выход и безопасный возврат";
        }
    }

    private boolean isStableForegroundScreen(String accessibilityPkg, String usagePkg, String selfPackage) {
        return isStableForegroundPackage(accessibilityPkg, selfPackage) || isStableForegroundPackage(usagePkg, selfPackage);
    }

    private boolean isNavigatorReturnedForReverse(String accessibilityPkg, String usagePkg, String selfPackage) {
        boolean accessibilityFresh = !TextUtils.isEmpty(accessibilityPkg) && ForegroundState.ageMs() < 5_000L;
        if (accessibilityFresh && prefs.isTrigger(accessibilityPkg) && !selfPackage.equals(accessibilityPkg)) {
            return true;
        }
        if (!ForegroundDetector.isAccessibilityEnabled(app)
                && prefs.isTrigger(usagePkg)
                && !selfPackage.equals(usagePkg)
                && !ForegroundState.isTransientPackage(usagePkg)) {
            return true;
        }
        return false;
    }

    private boolean reverseReleaseConditionStable(long now) {
        if (reversePolicyReleaseCandidateAt <= 0L) {
            reversePolicyReleaseCandidateAt = now;
            return false;
        }
        return now - reversePolicyReleaseCandidateAt >= REVERSE_POLICY_RELEASE_STABLE_MS;
    }

    private boolean isStableForegroundPackage(String pkg, String selfPackage) {
        if (TextUtils.isEmpty(pkg)) return false;
        if (pkg.equals(selfPackage)) return false;
        if (ForegroundState.isTransientPackage(pkg)) return false;
        return !ForegroundState.isReverseCameraPackage(pkg)
                && !ForegroundState.isVolumeUiPackage(pkg)
                && !ForegroundState.isRadarAppPackage(pkg);
    }

    private void resetReversePolicy() {
        reversePolicyActive = false;
        reversePolicyStartedAt = 0L;
        reversePolicyUntilAt = 0L;
        reverseTrackKeyAtStart = "";
        reversePolicyReleaseCandidateAt = 0L;
    }

    private void releaseReversePolicyHold() {
        if (prefs.reverseActivePersisted()) {
            prefs.setReverseActivePersisted(false, "policy_release");
        }
        ForegroundState.setExternalReverseState(false, "policy_release");
        resetReversePolicy();
    }

    public static final class Result {
        public final boolean navigatorVisible;
        public final String foregroundPackage;
        public final boolean transientOverlay;
        public final String reason;
        public final boolean reverseCameraActive;
        public final boolean volumeUiActive;
        public final boolean radarUiActive;
        public Result(boolean navigatorVisible, String foregroundPackage, boolean transientOverlay, String reason) {
            this(navigatorVisible, foregroundPackage, transientOverlay, reason, false, false, false);
        }
        public Result(boolean navigatorVisible, String foregroundPackage, boolean transientOverlay, String reason, boolean reverseCameraActive) {
            this(navigatorVisible, foregroundPackage, transientOverlay, reason, reverseCameraActive, false, false);
        }
        public Result(boolean navigatorVisible, String foregroundPackage, boolean transientOverlay, String reason, boolean reverseCameraActive, boolean volumeUiActive) {
            this(navigatorVisible, foregroundPackage, transientOverlay, reason, reverseCameraActive, volumeUiActive, false);
        }
        public Result(boolean navigatorVisible, String foregroundPackage, boolean transientOverlay, String reason, boolean reverseCameraActive, boolean volumeUiActive, boolean radarUiActive) {
            this.navigatorVisible = navigatorVisible;
            this.foregroundPackage = foregroundPackage == null ? "" : foregroundPackage;
            this.transientOverlay = transientOverlay;
            this.reason = reason == null ? "" : reason;
            this.reverseCameraActive = reverseCameraActive;
            this.volumeUiActive = volumeUiActive;
            this.radarUiActive = radarUiActive;
        }
    }
}
