package com.navioverlay.car.services;

import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Constants;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Потокобезопасное состояние видимого приложения.
 *
 * Системные окна, шторка, лаунчер, камера заднего вида и оболочки ГУ могут временно становиться
 * foreground-пакетом. В этот момент не надо считать, что навигатор окончательно закрыт: храним
 * последний реально видимый выбранный навигатор и помечаем такие окна как transient.
 */
public final class ForegroundState {
    private ForegroundState() {}

    private static final String SELF_OVERLAY_PACKAGE = "com.navioverlay.car";

    private static volatile String currentPackage = "";
    private static volatile String currentClassName = "";
    private static volatile String currentWindowHint = "";
    private static volatile long updatedAt = 0;
    private static volatile String lastTriggerPackage = "";
    private static volatile long lastTriggerAt = 0;
    private static volatile String lastExternalPackage = "";
    private static volatile long lastExternalAt = 0;
    private static volatile long lastXiaomiHomeAt = 0;
    private static volatile long lastTopwayLauncherAt = 0;
    private static volatile boolean transientSystemWindow = false;
    private static volatile long transientUiUntilAt = 0;
    private static volatile boolean reverseCameraLatched = false;
    private static volatile long reverseCameraEnteredAt = 0;
    private static volatile long reverseCameraLastSignalAt = 0;
    private static volatile long reverseCameraReleaseCandidateAt = 0;
    private static volatile String reverseCameraLastSignalPackage = "";
    private static volatile boolean reverseExternalActive = false;
    private static volatile long reverseExternalStartedAt = 0L;
    private static volatile String reverseExternalSource = "";
    private static volatile long volumeUiUntilAt = 0;
    private static volatile long volumeUiLastSignalAt = 0;
    private static volatile long topwayBaseVolumeSignalAt = 0;
    private static volatile long topwayVolumeTransitionUntilAt = 0;
    private static volatile long topwayMuteBurstStartedAt = 0L;
    private static volatile String topwayMuteOriginalPackage = "";
    private static volatile long radarUiUntilAt = 0;
    private static volatile long radarUiLastSignalAt = 0;
    private static final Set<String> KNOWN_RADAR_PACKAGES = new HashSet<>(Arrays.asList(Constants.KNOWN_RADAR_PACKAGES));

    // TS10S reverse does not behave like a normal stable foreground app.
    // We must not release it just because launcher/system windows flashed for a moment.
    // Standard TS10S mode now relies on explicit OFF signals and only falls back to failsafe.
    private static final long REVERSE_RELEASE_STABLE_MS = 1100L;
    private static final long REVERSE_MIN_HOLD_AFTER_SIGNAL_MS = 900L;
    private static final long REVERSE_FAILSAFE_MAX_MS = 90_000L;
    private static final long REVERSE_SIGNAL_RECENT_MS = 1800L;
    private static final long VOLUME_UI_HOLD_MS = 2500L;
    private static final long TOPWAY_LAUNCHER_VOLUME_CONTEXT_MS = 1800L;
    private static final long TOPWAY_VOLUME_TRANSITION_HOLD_MS = 6500L;
    private static final long TOPWAY_MUTE_BURST_IGNORE_MS = 2200L;
    private static final long RADAR_UI_HOLD_MS = 2800L;

    public static void set(String pkg) { set(pkg, null); }

    public static void set(String pkg, Set<String> triggerPackages) {
        long now = System.currentTimeMillis();
        String p = pkg == null ? "" : pkg;
        if (shouldIgnoreTopwayMuteBurstPackage(p, triggerPackages, now)) {
            updatedAt = now;
            transientSystemWindow = true;
            if (isVolumeUiPackage(p)) markVolumeUiSignal(p);
            if (isRadarAppPackage(p)) markRadarUiSignal();
            return;
        }
        currentPackage = p;
        updatedAt = now;
        if (!p.isEmpty() && !p.equals(SELF_OVERLAY_PACKAGE)) {
            lastExternalPackage = p;
            lastExternalAt = updatedAt;
        }
        if (Prefs.isMiuiCompatibilityActive() && isXiaomiHomeLauncherPackage(p)) {
            lastXiaomiHomeAt = updatedAt;
        }
        if (Prefs.isTopwayCompatibilityActive() && isTopwayLauncherPackage(p)) {
            lastTopwayLauncherAt = updatedAt;
        }
        transientSystemWindow = isTransientPackage(p);
        if (isReverseCameraPackage(p)) markReverseCameraSignal(p);
        if (isVolumeUiPackage(p)) markVolumeUiSignal(p);
        if (isRadarAppPackage(p)) markRadarUiSignal();
        if (triggerPackages != null && triggerPackages.contains(p)) {
            lastTriggerPackage = p;
            lastTriggerAt = updatedAt;
            transientSystemWindow = false;
        }
        evaluateReverseLatch(p, triggerPackages);
    }

    public static void setWindowSignal(String className, CharSequence windowHint) {
        currentClassName = className == null ? "" : className;
        String text = windowHint == null ? "" : windowHint.toString().trim();
        if (text.length() > 120) text = text.substring(0, 120);
        currentWindowHint = text;
        if (isReverseCameraSignal(currentClassName) || isReverseCameraSignal(currentWindowHint)) {
            markReverseCameraSignal(currentPackage);
        }
        if (isVolumeUiSignal(currentClassName, currentWindowHint, currentPackage)) {
            markVolumeUiSignal(currentPackage);
        }
        if (isRadarAppPackage(currentPackage)) {
            markRadarUiSignal();
        }
    }

    public static String get() { return currentPackage; }
    public static String currentClass() { return currentClassName; }
    public static String currentWindowHint() { return currentWindowHint; }
    public static long ageMs() { return System.currentTimeMillis() - updatedAt; }
    public static String lastTrigger() { return lastTriggerPackage; }
    public static long lastTriggerAgeMs() { return System.currentTimeMillis() - lastTriggerAt; }
    public static String lastExternalPackage() { return lastExternalPackage; }
    public static long lastExternalAgeMs() {
        if (lastExternalAt <= 0L) return Long.MAX_VALUE;
        return Math.max(0L, System.currentTimeMillis() - lastExternalAt);
    }
    public static boolean hasRecentXiaomiHomeLauncher(long withinMs) {
        if (!Prefs.isMiuiCompatibilityActive()) return false;
        if (lastXiaomiHomeAt <= 0L) return false;
        return System.currentTimeMillis() - lastXiaomiHomeAt <= Math.max(0L, withinMs);
    }
    public static boolean hasRecentTopwayLauncher(long withinMs) {
        if (!Prefs.isTopwayCompatibilityActive()) return false;
        if (lastTopwayLauncherAt <= 0L) return false;
        return System.currentTimeMillis() - lastTopwayLauncherAt <= Math.max(0L, withinMs);
    }
    public static boolean isTransientSystemWindow() { return transientSystemWindow && ageMs() < 3500; }
    public static void markTransientUi(long durationMs) {
        transientUiUntilAt = System.currentTimeMillis() + Math.max(500L, durationMs);
    }
    public static boolean hasRecentTransientUi() {
        return transientUiUntilAt > System.currentTimeMillis();
    }
    public static void markReverseCameraSignal() {
        markReverseCameraSignal(currentPackage);
    }
    public static void markReverseCameraSignal(String signalPackage) {
        long now = System.currentTimeMillis();
        reverseCameraLatched = true;
        if (reverseCameraEnteredAt <= 0L) reverseCameraEnteredAt = now;
        reverseCameraLastSignalAt = now;
        reverseCameraReleaseCandidateAt = 0L;
        reverseCameraLastSignalPackage = signalPackage == null ? "" : signalPackage;
    }
    public static boolean isReverseCameraActive() {
        if (reverseExternalActive) return true;
        if (!reverseCameraLatched) return false;
        long now = System.currentTimeMillis();
        if (reverseCameraEnteredAt > 0L && now - reverseCameraEnteredAt > REVERSE_FAILSAFE_MAX_MS) {
            resetReverseCameraState();
            return false;
        }
        return true;
    }
    public static long reverseCameraAgeMs() {
        if (reverseExternalActive && reverseExternalStartedAt > 0L) {
            return Math.max(0L, System.currentTimeMillis() - reverseExternalStartedAt);
        }
        long enteredAt = reverseCameraEnteredAt;
        if (enteredAt <= 0L || !reverseCameraLatched) return -1L;
        return Math.max(0L, System.currentTimeMillis() - enteredAt);
    }
    public static long reverseCameraLastSignalAgeMs() {
        long lastAt = reverseCameraLastSignalAt;
        if (lastAt <= 0L) return -1L;
        return Math.max(0L, System.currentTimeMillis() - lastAt);
    }
    public static String lastReverseCameraSignalPackage() { return reverseCameraLastSignalPackage; }
    public static String reverseExternalSource() { return reverseExternalSource; }
    public static boolean isTopwayReverseSignal() {
        return Prefs.isTopwayCompatibilityActive()
                && ("com.tw.reverse".equalsIgnoreCase(reverseCameraLastSignalPackage)
                || "com.tw.reverse".equalsIgnoreCase(currentPackage));
    }

    public static void setExternalReverseState(boolean active, String source) {
        long now = System.currentTimeMillis();
        if (active) {
            reverseExternalActive = true;
            if (reverseExternalStartedAt <= 0L) reverseExternalStartedAt = now;
            reverseExternalSource = source == null ? "" : source;
            markReverseCameraSignal(source);
            return;
        }
        reverseExternalActive = false;
        reverseExternalStartedAt = 0L;
        reverseExternalSource = "";
        resetReverseCameraState();
    }

    public static void markVolumeUiSignal() {
        markVolumeUiSignal(currentPackage);
    }

    public static void markVolumeUiSignal(String pkg) {
        long now = System.currentTimeMillis();
        volumeUiLastSignalAt = now;
        volumeUiUntilAt = now + VOLUME_UI_HOLD_MS;
        if (!Prefs.isTopwayCompatibilityActive()) {
            topwayBaseVolumeSignalAt = 0L;
            topwayVolumeTransitionUntilAt = 0L;
            return;
        }
        if (Prefs.isTopwayCompatibilityActive() && isDirectTopwayVolumePackage(pkg)) {
            topwayBaseVolumeSignalAt = now;
        }
        if (Prefs.isTopwayCompatibilityActive() && isTransitionTopwayVolumePackage(pkg)) {
            topwayVolumeTransitionUntilAt = now + TOPWAY_VOLUME_TRANSITION_HOLD_MS;
        }
    }

    public static boolean isVolumeUiActive() {
        long untilAt = volumeUiUntilAt;
        return untilAt > System.currentTimeMillis();
    }

    public static long volumeUiAgeMs() {
        long lastAt = volumeUiLastSignalAt;
        if (lastAt <= 0L || !isVolumeUiActive()) return -1L;
        return Math.max(0L, System.currentTimeMillis() - lastAt);
    }

    public static boolean hasRecentTopwayVolumeTransition() {
        return Prefs.isTopwayCompatibilityActive() && topwayVolumeTransitionUntilAt > System.currentTimeMillis();
    }

    public static void markRadarUiSignal() {
        long now = System.currentTimeMillis();
        radarUiLastSignalAt = now;
        radarUiUntilAt = now + RADAR_UI_HOLD_MS;
    }

    public static boolean isRadarUiActive() {
        long untilAt = radarUiUntilAt;
        return untilAt > System.currentTimeMillis();
    }

    public static long radarUiAgeMs() {
        long lastAt = radarUiLastSignalAt;
        if (lastAt <= 0L || !isRadarUiActive()) return -1L;
        return Math.max(0L, System.currentTimeMillis() - lastAt);
    }
    public static void clearRadarUiSignal() {
        radarUiLastSignalAt = 0L;
        radarUiUntilAt = 0L;
    }

    public static boolean isReverseCameraPackage(String p) {
        if (p == null || p.length() == 0) return false;
        String v = p.toLowerCase();
        return v.equals("com.tw.reverse")
                || v.equals("com.reversecar")
                || v.contains("reversecar")
                || v.contains("backcar")
                || v.contains("rearcamera")
                || v.contains("rear.camera")
                || v.contains("rearview")
                || v.contains("rear.view")
                || v.contains(".reverse")
                || v.endsWith(".reverse")
                || v.contains(".driving")
                || v.endsWith(".driving")
                || v.contains("driving2")
                || v.contains("backsight")
                || v.contains("back_sight");
    }

    public static boolean hasReverseCameraSignal() {
        return reverseExternalActive
                || isReverseCameraActive()
                || isReverseCameraSignal(currentClassName)
                || isReverseCameraSignal(currentWindowHint);
    }

    public static boolean hasRecentReverseCameraSignal() {
        if (isReverseCameraPackage(currentPackage)) return true;
        if (isReverseCameraSignal(currentClassName) || isReverseCameraSignal(currentWindowHint)) return true;
        long ageMs = reverseCameraLastSignalAgeMs();
        return ageMs >= 0L && ageMs <= REVERSE_SIGNAL_RECENT_MS;
    }

    public static boolean isVolumeUiPackage(String p) {
        if (p == null || p.length() == 0) return false;
        String v = p.toLowerCase();
        if (v.equals("com.tw.service")
                || v.equals("com.tw.vol")
                || v.equals("com.syu.carui")) {
            if (!Prefs.isTopwayCompatibilityActive()) return false;
            return isVolumeUiSignal(currentClassName, currentWindowHint, p);
        }
        return Prefs.isTopwayCompatibilityActive() && v.equals("com.dofun.variety") && isTopwayLauncherVolumeContext();
    }

    public static boolean isRadarAppPackage(String p) {
        if (p == null || p.length() == 0) return false;
        return KNOWN_RADAR_PACKAGES.contains(p);
    }

    public static boolean hasExplicitVolumeUiSignal() {
        return isVolumeUiSignal(currentClassName, currentWindowHint, currentPackage);
    }

    private static boolean isReverseCameraSignal(String value) {
        if (value == null || value.length() == 0) return false;
        String v = value.toLowerCase();
        return v.contains("reversecar")
                || v.contains("backcar")
                || v.contains("back car")
                || v.contains("backsight")
                || v.contains("back_sight")
                || v.contains("rearview")
                || v.contains("rear view")
                || v.contains("rearcamera")
                || v.contains("rear camera")
                || v.contains("reverse camera")
                || v.contains("360car")
                || v.contains("360 car")
                || v.contains("frontrearcam")
                || v.contains("front rear cam")
                || v.contains("reverse stop")
                || v.contains("driving2");
    }

    private static boolean isVolumeUiSignal(String className, String windowHint, String pkg) {
        if (pkg == null || pkg.length() == 0) return false;
        String pkgLow = pkg.toLowerCase();
        boolean knownVolumePkg = pkgLow.equals("com.tw.service")
                || pkgLow.equals("com.tw.vol")
                || pkgLow.equals("com.syu.carui");
        boolean topwayLauncherPkg = pkgLow.equals("com.dofun.variety");
        boolean genericSystemVolumePkg = pkgLow.equals("com.android.systemui")
                || pkgLow.contains("systemui")
                || pkgLow.contains("volume");
        if (!knownVolumePkg && !topwayLauncherPkg && !genericSystemVolumePkg) return false;
        String cls = className == null ? "" : className.toLowerCase();
        String hint = windowHint == null ? "" : windowHint.toLowerCase();
        boolean temperatureLike = isTemperatureLikeHint(hint);
        boolean volumeWords = hint.contains("volume")
                || hint.contains("громк")
                || hint.contains("мультимедиа")
                || hint.contains("media");
        boolean strongSignal = cls.contains("seekbar")
                || cls.contains("volume")
                || volumeWords;
        boolean numericLevel = isPlainVolumeLevelHint(hint);
        if (knownVolumePkg || topwayLauncherPkg) {
            if (!Prefs.isTopwayCompatibilityActive()) return false;
            if (temperatureLike) return false;
            return strongSignal || numericLevel;
        }
        return cls.contains("volume") || volumeWords || numericLevel;
    }

    private static boolean isTopwayLauncherVolumeContext() {
        long now = System.currentTimeMillis();
        if (topwayBaseVolumeSignalAt <= 0L || now - topwayBaseVolumeSignalAt > TOPWAY_LAUNCHER_VOLUME_CONTEXT_MS) {
            return false;
        }
        String cls = currentClassName == null ? "" : currentClassName.toLowerCase();
        String hint = currentWindowHint == null ? "" : currentWindowHint.toLowerCase();
        boolean launcherLike = cls.contains("launcher") || cls.contains("linearlayout") || cls.contains("frame");
        boolean hintLooksVolume = !isTemperatureLikeHint(hint)
                && (isPlainVolumeLevelHint(hint) || hint.contains("volume") || hint.contains("громк"));
        return launcherLike && hintLooksVolume;
    }

    public static boolean isTopwayVolumeContext() {
        if (!Prefs.isTopwayCompatibilityActive()) return false;
        String pkg = currentPackage == null ? "" : currentPackage.toLowerCase();
        if (pkg.equals("com.tw.service")
                || pkg.equals("com.tw.vol")
                || pkg.equals("com.syu.carui")) {
            return isVolumeUiSignal(currentClassName, currentWindowHint, currentPackage);
        }
        return pkg.equals("com.dofun.variety") && isTopwayLauncherVolumeContext();
    }

    private static boolean isDirectTopwayVolumePackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        String value = pkg.toLowerCase();
        return value.equals("com.tw.service")
                || value.equals("com.tw.vol")
                || value.equals("com.syu.carui");
    }

    private static boolean isTransitionTopwayVolumePackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        String value = pkg.toLowerCase();
        return value.equals("com.tw.service")
                || value.equals("com.tw.vol")
                || value.equals("com.syu.carui");
    }

    private static boolean isPlainVolumeLevelHint(String hint) {
        if (hint == null) return false;
        String value = hint.trim();
        if (value.isEmpty()) return false;
        return value.matches("\\d{1,2}") || value.matches("\\d{1,3}%");
    }

    private static boolean isTemperatureLikeHint(String hint) {
        if (hint == null) return false;
        String value = hint.trim().toLowerCase();
        if (value.isEmpty()) return false;
        return value.contains("°")
                || value.contains("℃")
                || value.contains("℉")
                || value.contains("°c")
                || value.contains("°f")
                || value.contains("celsius")
                || value.contains("fahrenheit");
    }

    private static void evaluateReverseLatch(String pkg, Set<String> triggerPackages) {
        if (!reverseCameraLatched) return;
        long now = System.currentTimeMillis();
        if (isReverseCameraPackage(pkg)) {
            reverseCameraReleaseCandidateAt = 0L;
            return;
        }
        if (isTopwayReverseSignal() || reverseExternalActive) {
            reverseCameraReleaseCandidateAt = 0L;
            return;
        }
        if (now - reverseCameraLastSignalAt < REVERSE_MIN_HOLD_AFTER_SIGNAL_MS) {
            reverseCameraReleaseCandidateAt = 0L;
            return;
        }
        if (isStableExitPackage(pkg, triggerPackages)) {
            if (reverseCameraReleaseCandidateAt <= 0L) {
                reverseCameraReleaseCandidateAt = now;
                return;
            }
            if (now - reverseCameraReleaseCandidateAt >= REVERSE_RELEASE_STABLE_MS) {
                resetReverseCameraState();
            }
        } else {
            reverseCameraReleaseCandidateAt = 0L;
        }
    }

    private static boolean isStableExitPackage(String pkg, Set<String> triggerPackages) {
        if (pkg == null || pkg.isEmpty()) return false;
        String p = pkg.toLowerCase();
        if (p.equals(SELF_OVERLAY_PACKAGE)) return false;
        if (isReverseCameraPackage(p) || isVolumeUiPackage(p)) return false;
        if (p.equals("com.android.systemui") || p.equals("android") || p.contains("systemui")) return false;
        if (triggerPackages != null && triggerPackages.contains(pkg)) return true;
        return !isTransientPackage(p);
    }

    private static void resetReverseCameraState() {
        reverseCameraLatched = false;
        reverseCameraEnteredAt = 0L;
        reverseCameraLastSignalAt = 0L;
        reverseCameraReleaseCandidateAt = 0L;
        reverseCameraLastSignalPackage = "";
    }

    public static boolean isTransientPackage(String p) {
        if (p == null || p.length() == 0) return false;
        return p.equals("android")
                || p.equals("com.android.systemui")
                || p.equals("com.google.android.permissioncontroller")
                || p.equals("com.android.permissioncontroller")
                || p.startsWith("com.samsung.android.app.aodservice")
                || p.startsWith("com.samsung.android.bixby")
                || p.startsWith("com.samsung.android.app.settings")
                || p.startsWith("com.miui.")
                || p.startsWith("com.huawei.systemmanager")
                || p.contains("systemui")
                || isVolumeUiPackage(p)
                || isReverseCameraPackage(p)
                || p.contains("reverse")
                || p.contains("camera");
    }

    public static boolean isXiaomiHomeLauncherPackage(String p) {
        if (p == null || p.isEmpty()) return false;
        String v = p.toLowerCase();
        return v.equals("com.miui.home")
                || v.equals("com.mi.android.globallauncher")
                || v.equals("com.mi.android.launcher");
    }

    public static boolean isTopwayLauncherPackage(String p) {
        if (p == null || p.isEmpty()) return false;
        return "com.dofun.variety".equalsIgnoreCase(p);
    }

    public static void beginTopwayMuteBurst() {
        if (!Prefs.isTopwayCompatibilityActive()) return;
        String original = resolveTopwayMuteOriginalPackage(null);
        if (original.isEmpty()) return;
        topwayMuteOriginalPackage = original;
        topwayMuteBurstStartedAt = System.currentTimeMillis();
    }

    private static boolean shouldIgnoreTopwayMuteBurstPackage(String pkg, Set<String> triggerPackages, long now) {
        if (!Prefs.isTopwayCompatibilityActive()) return false;
        if (pkg == null || pkg.isEmpty()) return false;
        if (isReverseCameraPackage(pkg)) {
            clearTopwayMuteBurst();
            return false;
        }
        boolean burstActive = topwayMuteBurstStartedAt > 0L
                && now - topwayMuteBurstStartedAt <= TOPWAY_MUTE_BURST_IGNORE_MS
                && !topwayMuteOriginalPackage.isEmpty();
        if (burstActive && (pkg.equals(topwayMuteOriginalPackage) || (triggerPackages != null && triggerPackages.contains(pkg)))) {
            clearTopwayMuteBurst();
            return false;
        }
        if (burstActive && isTopwayMuteNoisePackage(pkg)) {
            return true;
        }
        if (burstActive && now - topwayMuteBurstStartedAt > TOPWAY_MUTE_BURST_IGNORE_MS) {
            clearTopwayMuteBurst();
        }
        return false;
    }

    private static String resolveTopwayMuteOriginalPackage(Set<String> triggerPackages) {
        if (triggerPackages != null && triggerPackages.contains(currentPackage)) {
            return currentPackage;
        }
        if (!lastTriggerPackage.isEmpty() && triggerPackages != null && triggerPackages.contains(lastTriggerPackage)) {
            return lastTriggerPackage;
        }
        if (!lastTriggerPackage.isEmpty()) {
            return lastTriggerPackage;
        }
        if (!currentPackage.isEmpty()
                && !SELF_OVERLAY_PACKAGE.equals(currentPackage)
                && !isTopwayMuteNoisePackage(currentPackage)
                && !isTransientPackage(currentPackage)) {
            return currentPackage;
        }
        return "";
    }

    private static boolean isTopwayMuteNoisePackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        String value = pkg.toLowerCase();
        return value.equals("com.tw.service")
                || value.equals("com.tw.vol")
                || value.equals("com.syu.carui")
                || value.equals("com.dofun.variety")
                || value.equals("com.mybedy.antiradar");
    }

    private static void clearTopwayMuteBurst() {
        topwayMuteBurstStartedAt = 0L;
        topwayMuteOriginalPackage = "";
    }
}
