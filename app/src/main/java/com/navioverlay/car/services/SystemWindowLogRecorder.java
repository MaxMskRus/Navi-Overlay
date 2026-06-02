package com.navioverlay.car.services;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import com.navioverlay.car.core.Prefs;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class SystemWindowLogRecorder {
    private static final Object LOCK = new Object();
    private static final int MAX_LINES = 1200;
    private static final long STATE_REPEAT_MS = 500L;
    private static final long CONTENT_REPEAT_MS = 1500L;
    private static final long TARGET_REPEAT_MS = 500L;
    private static final long TARGET_ENGINE_REPEAT_MS = 1500L;
    private static final long TARGET_CONTEXT_WINDOW_MS = 7000L;
    private static final String SELF_PACKAGE = "com.navioverlay.car";

    private static boolean recording = false;
    private static long startedAt = 0L;
    private static StringBuilder lines = new StringBuilder();
    private static String lastAccessibilityPackage = "";
    private static String lastAccessibilityClass = "";
    private static String lastWindowText = "";
    private static String lastEvent = "";
    private static String lastLoggedA11ySignature = "";
    private static long lastLoggedA11yAt = 0L;
    private static String lastLoggedRootSignature = "";
    private static long lastLoggedRootAt = 0L;
    private static String targetPackage = "";
    private static long targetContextUntilAt = 0L;
    private static String lastTargetA11ySignature = "";
    private static long lastTargetA11yAt = 0L;
    private static String lastTargetNotificationSignature = "";
    private static long lastTargetNotificationAt = 0L;
    private static String lastTargetEngineSignature = "";
    private static long lastTargetEngineAt = 0L;

    private SystemWindowLogRecorder() {}

    public static void start(Context context) {
        synchronized (LOCK) {
            recording = true;
            startedAt = System.currentTimeMillis();
            lines = new StringBuilder();
            lastAccessibilityPackage = "";
            lastAccessibilityClass = "";
            lastWindowText = "";
            lastEvent = "";
            lastLoggedA11ySignature = "";
            lastLoggedA11yAt = 0L;
            lastLoggedRootSignature = "";
            lastLoggedRootAt = 0L;
            targetPackage = context == null ? "" : cleanPackage(new Prefs(context).systemWindowLogTargetPackage());
            targetContextUntilAt = 0L;
            lastTargetA11ySignature = "";
            lastTargetA11yAt = 0L;
            lastTargetNotificationSignature = "";
            lastTargetNotificationAt = 0L;
            lastTargetEngineSignature = "";
            lastTargetEngineAt = 0L;
            appendLocked("[APP] Logging started");
        }
    }

    public static void stop() {
        synchronized (LOCK) {
            if (!recording) return;
            appendLocked("[APP] Logging stopped");
            recording = false;
        }
    }

    public static boolean isRecording() {
        synchronized (LOCK) {
            return recording;
        }
    }

    public static void reloadTargetPackage(Context context) {
        synchronized (LOCK) {
            targetPackage = context == null ? "" : cleanPackage(new Prefs(context).systemWindowLogTargetPackage());
            targetContextUntilAt = 0L;
            lastTargetA11ySignature = "";
            lastTargetA11yAt = 0L;
            lastTargetNotificationSignature = "";
            lastTargetNotificationAt = 0L;
            lastTargetEngineSignature = "";
            lastTargetEngineAt = 0L;
        }
    }

    public static void clear() {
        synchronized (LOCK) {
            lines = new StringBuilder();
            startedAt = 0L;
            lastAccessibilityPackage = "";
            lastAccessibilityClass = "";
            lastWindowText = "";
            lastEvent = "";
            lastLoggedA11ySignature = "";
            lastLoggedA11yAt = 0L;
            lastLoggedRootSignature = "";
            lastLoggedRootAt = 0L;
            targetPackage = "";
            targetContextUntilAt = 0L;
            lastTargetA11ySignature = "";
            lastTargetA11yAt = 0L;
            lastTargetNotificationSignature = "";
            lastTargetNotificationAt = 0L;
            lastTargetEngineSignature = "";
            lastTargetEngineAt = 0L;
            recording = false;
        }
    }

    public static void logAccessibilityEvent(String eventName, String pkg, String cls, CharSequence textHint) {
        synchronized (LOCK) {
            lastAccessibilityPackage = safe(pkg);
            lastAccessibilityClass = safe(cls);
            lastWindowText = cleanWindowText(textHint);
            lastEvent = safe(eventName);
            if (!recording) return;
            long now = System.currentTimeMillis();
            logTargetAccessibilityLocked(eventName, pkg, cls, lastWindowText, now);
            if (shouldSkipAccessibilityEvent(eventName, pkg, cls, lastWindowText)) return;
            String signature = eventName + "|" + safe(pkg) + "|" + safe(cls) + "|" + lastWindowText;
            long repeatMs = "TYPE_WINDOW_STATE_CHANGED".equals(eventName) ? STATE_REPEAT_MS : CONTENT_REPEAT_MS;
            if (signature.equals(lastLoggedA11ySignature) && now - lastLoggedA11yAt < repeatMs) return;
            lastLoggedA11ySignature = signature;
            lastLoggedA11yAt = now;
            StringBuilder sb = new StringBuilder();
            sb.append("[A11Y] event=").append(safe(eventName))
                    .append(" pkg=").append(safe(pkg))
                    .append(" class=").append(safe(cls));
            if (!lastWindowText.isEmpty()) sb.append(" text=").append(lastWindowText);
            appendLocked(sb.toString());
        }
    }

    public static void logTargetOnlyAccessibilityEvent(String eventName, String pkg, String cls, CharSequence textHint) {
        synchronized (LOCK) {
            lastAccessibilityPackage = safe(pkg);
            lastAccessibilityClass = safe(cls);
            lastWindowText = cleanWindowText(textHint);
            lastEvent = safe(eventName);
            if (!recording) return;
            logTargetAccessibilityLocked(eventName, pkg, cls, lastWindowText, System.currentTimeMillis());
        }
    }

    public static void logRootWindow(String pkg, String cls) {
        synchronized (LOCK) {
            if (!recording) return;
            if (SELF_PACKAGE.equals(safe(pkg))) return;
            String signature = safe(pkg) + "|" + safe(cls);
            long now = System.currentTimeMillis();
            if (signature.equals(lastLoggedRootSignature)) return;
            lastLoggedRootSignature = signature;
            lastLoggedRootAt = now;
            appendLocked("[ROOT] pkg=" + safe(pkg) + " class=" + safe(cls));
        }
    }

    public static void logNotificationEvent(String phase, String pkg, CharSequence title, CharSequence text) {
        synchronized (LOCK) {
            if (!recording || !isTargetPackage(pkg)) return;
            long now = System.currentTimeMillis();
            targetContextUntilAt = now + TARGET_CONTEXT_WINDOW_MS;
            String cleanTitle = cleanWindowText(title);
            String cleanText = cleanWindowText(text);
            String signature = safe(phase) + "|" + safe(pkg) + "|" + cleanTitle + "|" + cleanText;
            if (signature.equals(lastTargetNotificationSignature) && now - lastTargetNotificationAt < TARGET_REPEAT_MS) return;
            lastTargetNotificationSignature = signature;
            lastTargetNotificationAt = now;
            StringBuilder sb = new StringBuilder();
            sb.append("[TARGET_NOTIF] phase=").append(safe(phase))
                    .append(" pkg=").append(safe(pkg));
            if (!cleanTitle.isEmpty()) sb.append(" title=").append(cleanTitle);
            if (!cleanText.isEmpty()) sb.append(" text=").append(cleanText);
            appendLocked(sb.toString());
        }
    }

    public static void logEngineSnapshot(String decision, String foregroundPackage, boolean navigatorVisible,
                                         boolean transientOverlay, boolean reverseCameraActive,
                                         boolean volumeUiActive, boolean radarUiActive, String reason,
                                         String trackPackage, String title, String artist) {
        synchronized (LOCK) {
            if (!recording || targetPackage.isEmpty()) return;
            long now = System.currentTimeMillis();
            boolean targetForeground = isTargetPackage(foregroundPackage);
            boolean targetRecent = now <= targetContextUntilAt;
            if (!targetForeground && !targetRecent) return;
            if (targetForeground) targetContextUntilAt = now + TARGET_CONTEXT_WINDOW_MS;
            String signature = safe(decision) + "|" + safe(foregroundPackage) + "|" + navigatorVisible + "|"
                    + transientOverlay + "|" + reverseCameraActive + "|" + volumeUiActive + "|"
                    + radarUiActive + "|" + safe(trackPackage) + "|" + cleanWindowText(title) + "|" + cleanWindowText(artist);
            if (signature.equals(lastTargetEngineSignature) && now - lastTargetEngineAt < TARGET_ENGINE_REPEAT_MS) return;
            lastTargetEngineSignature = signature;
            lastTargetEngineAt = now;
            StringBuilder sb = new StringBuilder();
            sb.append("[TARGET_ENGINE] decision=").append(safe(decision))
                    .append(" fg=").append(safe(foregroundPackage))
                    .append(" nav=").append(navigatorVisible)
                    .append(" transient=").append(transientOverlay)
                    .append(" reverse=").append(reverseCameraActive)
                    .append(" volume=").append(volumeUiActive)
                    .append(" radar=").append(radarUiActive);
            if (!safe(reason).equals("-")) sb.append(" reason=").append(safe(reason));
            if (!safe(trackPackage).equals("-")) sb.append(" trackPkg=").append(safe(trackPackage));
            String cleanTitle = cleanWindowText(title);
            String cleanArtist = cleanWindowText(artist);
            if (!cleanArtist.isEmpty() || !cleanTitle.isEmpty()) {
                sb.append(" track=");
                if (!cleanArtist.isEmpty() && !cleanTitle.isEmpty()) sb.append(cleanArtist).append(" - ").append(cleanTitle);
                else if (!cleanTitle.isEmpty()) sb.append(cleanTitle);
                else sb.append(cleanArtist);
            }
            appendLocked(sb.toString());
        }
    }

    public static String previewTail(int maxChars) {
        synchronized (LOCK) {
            String text = lines == null ? "" : lines.toString();
            if (text.length() <= maxChars) return text;
            return text.substring(text.length() - maxChars);
        }
    }

    public static String buildReport(Context context) {
        synchronized (LOCK) {
            StringBuilder out = new StringBuilder();
            out.append("Navi Overlay system window log\n");
            out.append("Generated: ").append(formatTimestamp(System.currentTimeMillis())).append("\n\n");
            out.append("Accessibility enabled: ").append(ForegroundDetector.isAccessibilityEnabled(context)).append("\n");
            out.append("Accessibility service connected: ").append(NavigatorAccessibilityService.isServiceConnected()).append("\n");
            out.append("Logging enabled: ").append(recording).append("\n");
            out.append("Usage access: ").append(ForegroundDetector.hasUsageAccess(context)).append("\n");
            out.append("Usage current package: ").append(safe(ForegroundDetector.currentByUsage(context))).append("\n");
            String focused = !targetPackage.isEmpty() ? targetPackage : cleanPackage(new Prefs(context).systemWindowLogTargetPackage());
            out.append("Focused package: ").append(focused.isEmpty() ? "-" : focused).append("\n");
            out.append("Last accessibility package: ").append(safe(lastAccessibilityPackage)).append("\n");
            out.append("Last accessibility class: ").append(safe(lastAccessibilityClass)).append("\n");
            out.append("Last window text: ").append(lastWindowText.isEmpty() ? "-" : lastWindowText).append("\n");
            out.append("Last event: ").append(lastEvent.isEmpty() ? "-" : lastEvent).append("\n");
            if (startedAt > 0L) {
                out.append("Started at: ").append(formatTimestamp(startedAt)).append("\n");
            }
            out.append("\n");
            out.append(lines);
            return out.toString();
        }
    }

    public static String saveToDownloads(Context context) throws Exception {
        String fileName = "system_window_log_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".txt";
        byte[] data = buildReport(context).getBytes(StandardCharsets.UTF_8);
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            Uri uri = context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IllegalStateException("Failed to create download entry");
            try (OutputStream os = context.getContentResolver().openOutputStream(uri)) {
                if (os == null) throw new IllegalStateException("Failed to open output stream");
                os.write(data);
            }
            return fileName;
        }
        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (dir != null && !dir.exists()) dir.mkdirs();
        File out = new File(dir, fileName);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(data);
        }
        return out.getAbsolutePath();
    }

    private static void appendLocked(String line) {
        if (lines == null) lines = new StringBuilder();
        lines.append(formatTime(System.currentTimeMillis())).append(" ").append(line).append("\n");
        trimIfNeededLocked();
    }

    private static void trimIfNeededLocked() {
        int lineCount = 0;
        for (int i = 0; i < lines.length(); i++) {
            if (lines.charAt(i) == '\n') lineCount++;
        }
        if (lineCount <= MAX_LINES) return;
        int toRemove = lineCount - MAX_LINES;
        int idx = 0;
        while (toRemove > 0 && idx < lines.length()) {
            if (lines.charAt(idx++) == '\n') toRemove--;
        }
        if (idx > 0 && idx < lines.length()) {
            lines.delete(0, idx);
        }
    }

    private static String safe(String value) {
        return value == null || value.trim().isEmpty() ? "-" : value.trim();
    }

    private static String cleanWindowText(CharSequence value) {
        if (value == null) return "";
        String text = value.toString().trim().replace('\n', ' ');
        if (text.length() > 140) text = text.substring(0, 140);
        return text;
    }

    private static boolean shouldSkipAccessibilityEvent(String eventName, String pkg, String cls, String text) {
        String safePkg = safe(pkg);
        String safeCls = safe(cls);
        boolean contentChanged = "TYPE_WINDOW_CONTENT_CHANGED".equals(eventName);
        if (SELF_PACKAGE.equals(safePkg) && contentChanged) return true;
        if (!contentChanged) return false;
        if (isGenericClass(safeCls) && !isMeaningfulText(text)) return true;
        if (!text.isEmpty() && !isMeaningfulText(text) && isGenericClass(safeCls)) return true;
        if (isSpecialPackage(safePkg)) {
            return isGenericClass(safeCls) && !isMeaningfulText(text);
        }
        return false;
    }

    private static void logTargetAccessibilityLocked(String eventName, String pkg, String cls, String text, long now) {
        if (!isTargetPackage(pkg)) return;
        targetContextUntilAt = now + TARGET_CONTEXT_WINDOW_MS;
        String signature = safe(eventName) + "|" + safe(pkg) + "|" + safe(cls) + "|" + safe(text);
        if (signature.equals(lastTargetA11ySignature) && now - lastTargetA11yAt < TARGET_REPEAT_MS) return;
        lastTargetA11ySignature = signature;
        lastTargetA11yAt = now;
        StringBuilder sb = new StringBuilder();
        sb.append("[TARGET_A11Y] event=").append(safe(eventName))
                .append(" pkg=").append(safe(pkg))
                .append(" class=").append(safe(cls));
        if (!safe(text).equals("-")) sb.append(" text=").append(text);
        appendLocked(sb.toString());
    }

    private static boolean isTargetPackage(String pkg) {
        return !targetPackage.isEmpty() && targetPackage.equals(cleanPackage(pkg));
    }

    private static String cleanPackage(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean isSpecialPackage(String pkg) {
        String low = pkg == null ? "" : pkg.toLowerCase(Locale.ROOT);
        return low.contains("reverse")
                || low.contains("camera")
                || low.contains("backcar")
                || low.contains("systemui")
                || low.contains("volume")
                || low.equals("com.tw.service")
                || low.equals("com.tw.vol")
                || low.equals("com.syu.carui")
                || low.equals("com.dofun.variety")
                || ForegroundState.isRadarAppPackage(pkg);
    }

    private static boolean isGenericClass(String cls) {
        String low = cls == null ? "" : cls.toLowerCase(Locale.ROOT);
        return low.endsWith("framelayout")
                || low.endsWith("scrollview")
                || low.endsWith("textview")
                || low.endsWith("view")
                || low.endsWith("viewgroup")
                || low.endsWith("linearlayout")
                || low.endsWith("relativelayout")
                || low.endsWith("button")
                || low.endsWith("imageview")
                || low.endsWith("recyclerview");
    }

    private static boolean isMeaningfulText(String text) {
        if (text == null) return false;
        String value = text.trim();
        if (value.isEmpty()) return false;
        if (value.length() >= 8) return true;
        if (value.contains(" ")) return true;
        for (int i = 0; i < value.length(); i++) {
            if (Character.isDigit(value.charAt(i))) return true;
        }
        return false;
    }

    private static String formatTime(long millis) {
        return new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date(millis));
    }

    private static String formatTimestamp(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(millis));
    }
}
