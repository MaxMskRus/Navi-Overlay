package com.navioverlay.car.services;

import android.accessibilityservice.AccessibilityService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import com.navioverlay.car.core.Logx;
import com.navioverlay.car.core.Prefs;
import java.util.List;

/**
 * Определяет именно видимое приложение.
 *
 * На Samsung/ГУ после шторки, системных окон, камеры заднего вида или другого transient-window
 * событие возврата в навигатор иногда не приходит. Поэтому сервис дополнительно опрашивает
 * rootInActiveWindow, но делает это аккуратно: когда приложение выключено в настройках — почти спит,
 * а в лог пишет только реальные изменения пакета.
 */
public class NavigatorAccessibilityService extends AccessibilityService {
    private static final long POLL_ENABLED_MS = 900L;
    private static final long POLL_DISABLED_MS = 3000L;
    private static volatile boolean connected = false;
    private static volatile long connectedAt = 0L;
    private static volatile long lastEventAt = 0L;
    private static volatile long lastRootReadAt = 0L;

    private final Handler h = new Handler(Looper.getMainLooper());
    private String lastPackage = "";

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            long next = POLL_ENABLED_MS;
            try {
                Prefs prefs = new Prefs(NavigatorAccessibilityService.this);
                if (prefs.enabled()) {
                    readWindowState(prefs);
                    next = POLL_ENABLED_MS;
                } else {
                    next = POLL_DISABLED_MS;
                }
            } catch (Throwable ignored) {
                next = POLL_DISABLED_MS;
            }
            h.postDelayed(this, next);
        }
    };

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        connected = true;
        connectedAt = System.currentTimeMillis();
        h.removeCallbacksAndMessages(null);
        h.post(poll);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || type == AccessibilityEvent.TYPE_WINDOWS_CHANGED
                || type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            lastEventAt = System.currentTimeMillis();
            Prefs prefs = new Prefs(this);
            CharSequence textHint = null;
            if (event.getText() != null && !event.getText().isEmpty()) {
                textHint = event.getText().get(0);
            } else if (event.getContentDescription() != null) {
                textHint = event.getContentDescription();
            }
            SystemWindowLogRecorder.logTargetOnlyAccessibilityEvent(
                    eventTypeName(type),
                    event.getPackageName().toString(),
                    event.getClassName() == null ? "" : event.getClassName().toString(),
                    textHint
            );
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    || type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                SystemWindowLogRecorder.logAccessibilityEvent(
                        eventTypeName(type),
                        event.getPackageName().toString(),
                        event.getClassName() == null ? "" : event.getClassName().toString(),
                        textHint
                );
            }
            String eventPkg = event.getPackageName().toString();
            String eventClass = event.getClassName() == null ? "" : event.getClassName().toString();
            String foregroundCandidate = resolveForegroundCandidate(event, eventPkg, eventClass);
            if (!foregroundCandidate.isEmpty()) {
                setPackage(foregroundCandidate, prefs);
            }
            ForegroundState.setWindowSignal(
                    eventClass,
                    textHint
            );
        }
    }

    private void readWindowState(Prefs prefs) {
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root != null && root.getPackageName() != null) {
                lastRootReadAt = System.currentTimeMillis();
                String rootPkg = root.getPackageName().toString();
                String rootClass = root.getClassName() == null ? "" : root.getClassName().toString();
                SystemWindowLogRecorder.logRootWindow(
                        rootPkg,
                        rootClass
                );
                if (!isSelfOverlayNoise(rootPkg, rootClass)) {
                    setPackage(rootPkg, prefs);
                }
                ForegroundState.setWindowSignal(
                        rootClass,
                        root.getText() != null ? root.getText() : root.getContentDescription()
                );
            }
            probeAllWindowsForReverse();
        } catch (Throwable ignored) {
        } finally {
            try { if (root != null) root.recycle(); } catch (Throwable ignored) {}
        }
    }

    private void probeAllWindowsForReverse() {
        List<AccessibilityWindowInfo> windows;
        try {
            windows = getWindows();
        } catch (Throwable ignored) {
            return;
        }
        if (windows == null || windows.isEmpty()) return;
        for (AccessibilityWindowInfo window : windows) {
            if (window == null) continue;
            AccessibilityNodeInfo node = null;
            try {
                node = window.getRoot();
                if (node == null) continue;
                CharSequence pkg = node.getPackageName();
                CharSequence cls = node.getClassName();
                CharSequence hint = node.getText() != null ? node.getText() : node.getContentDescription();
                if (pkg != null && ForegroundState.isReverseCameraPackage(pkg.toString())) {
                    ForegroundState.markReverseCameraSignal(pkg.toString());
                }
                ForegroundState.setWindowSignal(
                        cls == null ? "" : cls.toString(),
                        hint
                );
            } catch (Throwable ignored) {
            } finally {
                try { if (node != null) node.recycle(); } catch (Throwable ignored) {}
            }
        }
    }

    private void setPackage(String pkg, Prefs prefs) {
        String safe = pkg == null ? "" : pkg;
        ForegroundState.set(safe, prefs.triggers());
        if (prefs.isTrigger(safe)) {
            prefs.setLastTrigger(safe);
        }
        if (!safe.equals(lastPackage)) {
            lastPackage = safe;
            Logx.d("foreground(accessibility)=" + safe);
        }
    }

    @Override public void onInterrupt() {}

    @Override public void onDestroy() {
        connected = false;
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    public static boolean isServiceConnected() { return connected; }
    public static long connectedAt() { return connectedAt; }
    public static long lastEventAt() { return lastEventAt; }
    public static long lastRootReadAt() { return lastRootReadAt; }

    private String resolveForegroundCandidate(AccessibilityEvent event, String eventPkg, String eventClass) {
        if (event == null || eventPkg == null) return "";
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            return "";
        }
        if (type == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            if (!isStrongWindowsChange(event)) {
                return "";
            }
            String interactivePkg = resolveInteractiveWindowPackage();
            if (!interactivePkg.isEmpty()) {
                return interactivePkg;
            }
        }
        if (isSelfOverlayNoise(eventPkg, eventClass)) {
            return "";
        }
        return eventPkg;
    }

    private boolean isStrongWindowsChange(AccessibilityEvent event) {
        if (event == null) return false;
        if (Build.VERSION.SDK_INT < 28) return true;
        int changes = event.getWindowChanges();
        int strongMask = AccessibilityEvent.WINDOWS_CHANGE_ACTIVE
                | AccessibilityEvent.WINDOWS_CHANGE_FOCUSED
                | AccessibilityEvent.WINDOWS_CHANGE_ADDED
                | AccessibilityEvent.WINDOWS_CHANGE_REMOVED;
        return (changes & strongMask) != 0;
    }

    private String resolveInteractiveWindowPackage() {
        List<AccessibilityWindowInfo> windows;
        try {
            windows = getWindows();
        } catch (Throwable ignored) {
            return "";
        }
        if (windows == null || windows.isEmpty()) return "";
        String activeCandidate = "";
        for (AccessibilityWindowInfo window : windows) {
            if (window == null) continue;
            AccessibilityNodeInfo node = null;
            try {
                node = window.getRoot();
                if (node == null || node.getPackageName() == null) continue;
                String pkg = node.getPackageName().toString();
                String cls = node.getClassName() == null ? "" : node.getClassName().toString();
                if (isSelfOverlayNoise(pkg, cls)) continue;
                if (window.isFocused()) return pkg;
                if (window.isActive() && activeCandidate.isEmpty()) {
                    activeCandidate = pkg;
                }
            } catch (Throwable ignored) {
            } finally {
                try { if (node != null) node.recycle(); } catch (Throwable ignored) {}
            }
        }
        return activeCandidate;
    }

    private boolean isSelfOverlayNoise(String pkg, String className) {
        if (!getPackageName().equals(pkg)) return false;
        String cls = className == null ? "" : className;
        return "android.widget.LinearLayout".equals(cls)
                || "android.widget.FrameLayout".equals(cls)
                || "android.widget.TextView".equals(cls);
    }

    private static String eventTypeName(int type) {
        switch (type) {
            case AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED:
                return "TYPE_WINDOW_STATE_CHANGED";
            case AccessibilityEvent.TYPE_WINDOWS_CHANGED:
                return "TYPE_WINDOWS_CHANGED";
            case AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED:
                return "TYPE_WINDOW_CONTENT_CHANGED";
            default:
                return String.valueOf(type);
        }
    }
}
