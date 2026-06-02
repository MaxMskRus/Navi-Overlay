package com.navioverlay.car.services;

import android.app.Notification;
import android.app.PendingIntent;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import com.navioverlay.car.core.Logx;
import com.navioverlay.car.engine.MusicStateDetector;
import com.navioverlay.car.engine.TrackSnapshot;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Нужен не как основной триггер, а как разрешённый системный доступ к MediaSession
 * и как fallback-хранилище активных музыкальных уведомлений.
 */
public class MusicNotificationListenerService extends NotificationListenerService {
    private static final String YANDEX_MUSIC_PACKAGE = "ru.yandex.music";
    private static volatile StatusBarNotification[] latest = new StatusBarNotification[0];
    private static volatile long latestUpdatedAt = 0L;
    private static volatile MusicNotificationListenerService liveService;
    private static volatile long lastManualRefreshAt = 0L;
    private static volatile Notification.Action cachedYandexLikeAction;
    private static volatile Notification.Action cachedYandexDislikeAction;
    private static volatile boolean cachedYandexLikeSelected = false;
    private static volatile boolean cachedYandexDislikeSelected = false;
    private static volatile String cachedYandexTrackKey = "";
    private static final long STALE_MS = 30_000L;
    private static final long FALLBACK_STALE_MS = 90_000L;
    private static final long MANUAL_REFRESH_THROTTLE_MS = 1200L;
    private static final int MAX_TRACK_REACTION_CACHE = 80;
    private static final Map<String, ReactionState> recentYandexReactions = new LinkedHashMap<String, ReactionState>(MAX_TRACK_REACTION_CACHE + 1, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, ReactionState> eldest) {
            return size() > MAX_TRACK_REACTION_CACHE;
        }
    };

    @Override public void onListenerConnected(){
        super.onListenerConnected();
        liveService = this;
        Logx.d("NotificationListener connected");
        refreshLatest();
        MonitorService.poke(this);
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn){
        logNotification("posted", sbn);
        refreshLatest();
        MonitorService.poke(this);
    }
    @Override public void onNotificationRemoved(StatusBarNotification sbn){
        logNotification("removed", sbn);
        refreshLatest();
        MonitorService.poke(this);
    }

    private void refreshLatest(){
        try {
            latest = getActiveNotifications();
            latestUpdatedAt = System.currentTimeMillis();
            captureYandexActionCache(latest);
        } catch (SecurityException se) {
            Logx.e("NotificationListener access unavailable", se);
        } catch (RuntimeException re) {
            Logx.e("getActiveNotifications failed", re);
        }
    }

    @Override public void onListenerDisconnected() {
        super.onListenerDisconnected();
        if (liveService == this) liveService = null;
        latest = new StatusBarNotification[0];
        latestUpdatedAt = 0L;
    }

    private void logNotification(String phase, StatusBarNotification sbn) {
        if (sbn == null) return;
        CharSequence title = null;
        CharSequence text = null;
        try {
            Bundle extras = sbn.getNotification() == null ? null : sbn.getNotification().extras;
            if (extras != null) {
                title = extras.getCharSequence("android.title");
                text = extras.getCharSequence("android.text");
            }
        } catch (Throwable ignored) {}
        SystemWindowLogRecorder.logNotificationEvent(phase, sbn.getPackageName(), title, text);
    }

    public static StatusBarNotification[] latestNotifications(){
        ensureLatestSnapshot(false);
        return latest;
    }
    public static int latestNotificationsCount() {
        ensureLatestSnapshot(false);
        StatusBarNotification[] snapshot = latest;
        return snapshot == null ? 0 : snapshot.length;
    }
    public static long latestNotificationsAgeMs() {
        long ts = latestUpdatedAt;
        if (ts <= 0L) return Long.MAX_VALUE;
        return Math.max(0L, System.currentTimeMillis() - ts);
    }
    public static long staleThresholdMs() { return STALE_MS; }
    public static long fallbackStaleThresholdMs() { return FALLBACK_STALE_MS; }
    public static boolean hasFreshNotifications() {
        ensureLatestSnapshot(false);
        return latestUpdatedAt > 0L && latestNotificationsAgeMs() <= STALE_MS;
    }
    public static boolean hasUsableNotifications() {
        ensureLatestSnapshot(false);
        return latestUpdatedAt > 0L
                && latestNotificationsCount() > 0
                && latestNotificationsAgeMs() <= FALLBACK_STALE_MS;
    }

    public static boolean hasYandexMusicReactionActions() {
        return findYandexMusicLikeAction() != null
                || findYandexMusicDislikeAction() != null
                || MusicStateDetector.hasYandexReactionCustomActions(liveService);
    }

    public static boolean isYandexMusicLikeSelected(TrackSnapshot track) {
        String trackKey = keyForSnapshot(track);
        Notification.Action action = findYandexMusicLikeAction();
        if (!trackKey.isEmpty() && action != null && trackKey.equals(currentYandexNotificationTrackKey())) {
            return isSelectedLabel(action.title, false);
        }
        ReactionState state = getReactionState(trackKey);
        if (state != null) return state.likeSelected;
        return trackKey.isEmpty() ? (action != null ? isSelectedLabel(action.title, false) : cachedYandexLikeSelected) : false;
    }

    public static boolean isYandexMusicDislikeSelected(TrackSnapshot track) {
        String trackKey = keyForSnapshot(track);
        Notification.Action action = findYandexMusicDislikeAction();
        if (!trackKey.isEmpty() && action != null && trackKey.equals(currentYandexNotificationTrackKey())) {
            return isSelectedLabel(action.title, true);
        }
        ReactionState state = getReactionState(trackKey);
        if (state != null) return state.dislikeSelected;
        return trackKey.isEmpty() ? (action != null ? isSelectedLabel(action.title, true) : cachedYandexDislikeSelected) : false;
    }

    public static boolean performYandexMusicLikeAction(TrackSnapshot track) {
        boolean currentlySelected = isYandexMusicLikeSelected(track);
        Notification.Action action = findYandexMusicLikeAction();
        if (sendAction(action)) {
            noteOptimisticYandexLikeToggle(track, currentlySelected);
            return true;
        }
        boolean ok = MusicStateDetector.performYandexReactionCustomAction(liveService, false);
        if (ok) noteOptimisticYandexLikeToggle(track, currentlySelected);
        return ok;
    }

    public static boolean performYandexMusicDislikeAction(TrackSnapshot track) {
        Notification.Action action = findYandexMusicDislikeAction();
        if (sendAction(action)) {
            noteOptimisticYandexReaction(track, true);
            return true;
        }
        boolean ok = MusicStateDetector.performYandexReactionCustomAction(liveService, true);
        if (ok) noteOptimisticYandexReaction(track, true);
        return ok;
    }

    public static void noteOptimisticYandexReaction(TrackSnapshot track, boolean dislike) {
        if (dislike) {
            cachedYandexLikeSelected = false;
            cachedYandexDislikeSelected = false;
        } else {
            cachedYandexLikeSelected = true;
            cachedYandexDislikeSelected = false;
        }
        String trackKey = keyForSnapshot(track);
        if (!trackKey.isEmpty()) {
            putReactionState(trackKey, new ReactionState(!dislike, false));
        }
    }

    private static void noteOptimisticYandexLikeToggle(TrackSnapshot track, boolean currentlySelected) {
        if (currentlySelected) {
            cachedYandexLikeSelected = false;
            cachedYandexDislikeSelected = false;
            String trackKey = keyForSnapshot(track);
            if (!trackKey.isEmpty()) {
                putReactionState(trackKey, new ReactionState(false, false));
            }
            return;
        }
        noteOptimisticYandexReaction(track, false);
    }

    private static boolean sendAction(Notification.Action action) {
        if (action == null || action.actionIntent == null) return false;
        try {
            action.actionIntent.send();
            return true;
        } catch (PendingIntent.CanceledException e) {
            if (action == cachedYandexLikeAction) cachedYandexLikeAction = null;
            if (action == cachedYandexDislikeAction) cachedYandexDislikeAction = null;
            Logx.e("Yandex Music action canceled", e);
            return false;
        }
    }

    private static Notification.Action findYandexMusicLikeAction() {
        ensureLatestSnapshot(true);
        for (StatusBarNotification sbn : latest) {
            if (sbn == null || !YANDEX_MUSIC_PACKAGE.equals(sbn.getPackageName())) continue;
            Notification.Action[] actions = sbn.getNotification() == null ? null : sbn.getNotification().actions;
            if (actions == null) continue;
            for (Notification.Action action : actions) {
                if (action == null) continue;
                String label = normalizeLabel(action.title);
                if (label.contains("не нравится")) continue;
                if (label.contains("нравится")) return action;
            }
        }
        return cachedYandexLikeAction;
    }

    private static Notification.Action findYandexMusicDislikeAction() {
        ensureLatestSnapshot(true);
        for (StatusBarNotification sbn : latest) {
            if (sbn == null || !YANDEX_MUSIC_PACKAGE.equals(sbn.getPackageName())) continue;
            Notification.Action[] actions = sbn.getNotification() == null ? null : sbn.getNotification().actions;
            if (actions == null) continue;
            for (Notification.Action action : actions) {
                if (action == null) continue;
                if (normalizeLabel(action.title).contains("не нравится")) return action;
            }
        }
        return cachedYandexDislikeAction;
    }

    private static boolean isSelectedLabel(CharSequence title, boolean dislike) {
        String label = normalizeLabel(title);
        if (label.isEmpty()) return false;
        boolean selected = label.startsWith("выбрано ");
        boolean target = dislike ? label.contains("не нравится") : (label.contains("нравится") && !label.contains("не нравится"));
        return selected && target;
    }

    private static String normalizeLabel(CharSequence title) {
        return title == null ? "" : title.toString().trim().toLowerCase();
    }

    private static void ensureLatestSnapshot(boolean force) {
        MusicNotificationListenerService service = liveService;
        if (service == null) return;
        long now = System.currentTimeMillis();
        boolean stale = latestUpdatedAt <= 0L || latestNotificationsAgeMs() > (force ? 1500L : STALE_MS);
        boolean empty = latest == null || latest.length == 0;
        if (!force && !stale && !empty) return;
        if (!force && !empty && latestNotificationsAgeMs() <= 1500L) return;
        if (now - lastManualRefreshAt < MANUAL_REFRESH_THROTTLE_MS) return;
        lastManualRefreshAt = now;
        try {
            service.refreshLatest();
        } catch (Throwable t) {
            Logx.e("manual notification refresh failed", t);
        }
    }

    private static void captureYandexActionCache(StatusBarNotification[] snapshot) {
        if (snapshot == null) return;
        for (StatusBarNotification sbn : snapshot) {
            if (sbn == null || !YANDEX_MUSIC_PACKAGE.equals(sbn.getPackageName())) continue;
            Notification n = sbn.getNotification();
            Notification.Action[] actions = n == null ? null : n.actions;
            if (actions == null) continue;
            boolean likeSelected = false;
            boolean dislikeSelected = false;
            for (Notification.Action action : actions) {
                if (action == null) continue;
                String label = normalizeLabel(action.title);
                if (label.contains("не нравится")) {
                    cachedYandexDislikeAction = action;
                    cachedYandexDislikeSelected = isSelectedLabel(action.title, true);
                    dislikeSelected = cachedYandexDislikeSelected;
                } else if (label.contains("нравится")) {
                    cachedYandexLikeAction = action;
                    cachedYandexLikeSelected = isSelectedLabel(action.title, false);
                    likeSelected = cachedYandexLikeSelected;
                }
            }
            String trackKey = keyFromNotification(sbn);
            if (!trackKey.isEmpty()) {
                cachedYandexTrackKey = trackKey;
                putReactionState(trackKey, new ReactionState(likeSelected, dislikeSelected));
            }
        }
    }

    private static String currentYandexNotificationTrackKey() {
        ensureLatestSnapshot(false);
        if (!cachedYandexTrackKey.isEmpty()) return cachedYandexTrackKey;
        if (latest == null) return "";
        for (StatusBarNotification sbn : latest) {
            String key = keyFromNotification(sbn);
            if (!key.isEmpty()) return key;
        }
        return "";
    }

    private static String keyFromNotification(StatusBarNotification sbn) {
        if (sbn == null || !YANDEX_MUSIC_PACKAGE.equals(sbn.getPackageName())) return "";
        try {
            Notification n = sbn.getNotification();
            Bundle extras = n == null ? null : n.extras;
            CharSequence title = extras == null ? null : extras.getCharSequence("android.title");
            CharSequence text = extras == null ? null : extras.getCharSequence("android.text");
            return keyOf(sbn.getPackageName(), text == null ? "" : text.toString(), title == null ? "" : title.toString());
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String keyForSnapshot(TrackSnapshot track) {
        if (track == null) return "";
        return keyOf(track.sourcePackage, track.artist, track.title);
    }

    private static String keyOf(String pkg, String artist, String title) {
        String p = TrackSnapshot.clean(pkg);
        String a = TrackSnapshot.clean(artist);
        String t = TrackSnapshot.clean(title);
        if (p.isEmpty() || t.isEmpty()) return "";
        return p + "|" + a + "|" + t;
    }

    private static ReactionState getReactionState(String trackKey) {
        if (trackKey == null || trackKey.isEmpty()) return null;
        synchronized (recentYandexReactions) {
            return recentYandexReactions.get(trackKey);
        }
    }

    private static void putReactionState(String trackKey, ReactionState state) {
        if (trackKey == null || trackKey.isEmpty() || state == null) return;
        synchronized (recentYandexReactions) {
            recentYandexReactions.put(trackKey, state);
        }
    }

    private static final class ReactionState {
        final boolean likeSelected;
        final boolean dislikeSelected;

        ReactionState(boolean likeSelected, boolean dislikeSelected) {
            this.likeSelected = likeSelected;
            this.dislikeSelected = dislikeSelected;
        }
    }
}
