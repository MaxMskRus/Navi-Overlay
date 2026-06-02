package com.navioverlay.car.engine;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.media.MediaDescription;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import com.navioverlay.car.core.Logx;
import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.services.MusicNotificationListenerService;
import java.util.List;

/**
 * Читает состояние музыки по запросу. Не ждёт callbacks.
 * Источники: MediaSession (основной), активные notification (fallback), AudioManager (играет/не играет).
 */
public final class MusicStateDetector {
    private static final long LAST_GOOD_TTL_MS = 1500L;
    private static final long LAST_GOOD_PAUSED_KEEP_TTL_MS = 30L * 60L * 1000L;

    private final Context app;
    private final Prefs prefs;
    private TrackSnapshot lastGood = TrackSnapshot.empty();
    private long lastGoodAt = 0L;

    public MusicStateDetector(Context context) {
        app = context.getApplicationContext();
        prefs = new Prefs(app);
    }

    public TrackSnapshot read() {
        boolean audioActive = isAudioPlaybackActive();
        boolean notificationsFresh = MusicNotificationListenerService.hasFreshNotifications();
        boolean notificationsUsable = notificationsFresh || MusicNotificationListenerService.hasUsableNotifications();
        StatusBarNotification[] notifications = notificationsUsable ? MusicNotificationListenerService.latestNotifications() : new StatusBarNotification[0];
        TrackSnapshot fromSession = readFromMediaSessions(notifications);
        TrackSnapshot fromNotifications = notificationsUsable ? readFromActiveNotifications(notifications, audioActive, notificationsFresh) : TrackSnapshot.empty();
        fromSession = mergeArtwork(fromSession, fromNotifications);
        fromNotifications = mergeArtwork(fromNotifications, fromSession);
        if (fromSession.hasText() && fromSession.hasAlbumArt()) rememberArtwork(fromSession);
        if (fromNotifications.hasText() && fromNotifications.hasAlbumArt()) rememberArtwork(fromNotifications);
        if (fromSession.hasText() && !fromSession.hasAlbumArt() && canReuseArtwork(fromSession)) {
            fromSession = withLastGoodArtwork(fromSession);
        }
        if (fromNotifications.hasText() && !fromNotifications.hasAlbumArt() && canReuseArtwork(fromNotifications)) {
            fromNotifications = withLastGoodArtwork(fromNotifications);
        }
        if (fromSession.hasText() && fromSession.playing) return rememberAndPersist(fromSession);
        if (fromNotifications.hasText() && fromNotifications.playing) return rememberAndPersist(fromNotifications);
        if (fromNotifications.hasText()) return persistSeenTrack(fromNotifications);
        if (fromSession.hasText()) return persistSeenTrack(fromSession);

        if (audioActive && lastGood.hasText() && System.currentTimeMillis() - lastGoodAt < LAST_GOOD_TTL_MS) {
            return persistSeenTrack(new TrackSnapshot(lastGood.sourcePackage, lastGood.title, lastGood.artist, true, TrackSnapshot.SOURCE_LAST_GOOD, lastGood.albumArt, lastGood.durationMs, lastGood.positionMs));
        }
        if (prefs.pauseBehavior() == Prefs.PAUSE_BEHAVIOR_KEEP
                && lastGood.hasText()
                && System.currentTimeMillis() - lastGoodAt < LAST_GOOD_PAUSED_KEEP_TTL_MS) {
            return persistSeenTrack(new TrackSnapshot(
                    lastGood.sourcePackage,
                    lastGood.title,
                    lastGood.artist,
                    false,
                    TrackSnapshot.SOURCE_LAST_GOOD,
                    lastGood.albumArt,
                    lastGood.durationMs,
                    lastGood.positionMs
            ));
        }
        return TrackSnapshot.empty();
    }

    private TrackSnapshot remember(TrackSnapshot s) {
        if (s != null && s.hasText() && s.playing) {
            lastGood = s;
            lastGoodAt = System.currentTimeMillis();
        }
        return s == null ? TrackSnapshot.empty() : s;
    }

    private TrackSnapshot rememberAndPersist(TrackSnapshot s) {
        return persistSeenTrack(remember(s));
    }

    private TrackSnapshot persistSeenTrack(TrackSnapshot s) {
        if (s != null && s.hasText()) {
            prefs.setLastSeenTrack(s.sourcePackage, s.artist, s.title);
        }
        return s == null ? TrackSnapshot.empty() : s;
    }

    private void rememberArtwork(TrackSnapshot s) {
        if (s != null && s.hasText() && s.hasAlbumArt()) {
            lastGood = new TrackSnapshot(s.sourcePackage, s.title, s.artist, s.playing, s.sourceType, s.albumArt, s.durationMs, s.positionMs);
            lastGoodAt = System.currentTimeMillis();
        }
    }

    private boolean canReuseArtwork(TrackSnapshot s) {
        if (s == null || !s.hasText() || !lastGood.hasText() || !lastGood.hasAlbumArt()) return false;
        if (!TrackSnapshot.clean(s.sourcePackage).equals(TrackSnapshot.clean(lastGood.sourcePackage))) return false;
        String sTitle = TrackSnapshot.clean(s.title);
        String lgTitle = TrackSnapshot.clean(lastGood.title);
        if (!sTitle.isEmpty() && !lgTitle.isEmpty() && !sTitle.equals(lgTitle)) return false;
        if (!s.playing && !TrackSnapshot.SOURCE_MEDIA_SESSION.equals(s.sourceType) && !TrackSnapshot.SOURCE_NOTIFICATION.equals(s.sourceType)) return false;
        return System.currentTimeMillis() - lastGoodAt < 12000L;
    }

    private TrackSnapshot withLastGoodArtwork(TrackSnapshot s) {
        return new TrackSnapshot(s.sourcePackage, s.title, s.artist, s.playing, s.sourceType, lastGood.albumArt, s.durationMs, s.positionMs);
    }

    private TrackSnapshot mergeArtwork(TrackSnapshot primary, TrackSnapshot secondary) {
        if (primary == null || !primary.hasText() || primary.hasAlbumArt()) return primary == null ? TrackSnapshot.empty() : primary;
        if (secondary == null || !secondary.hasText() || !secondary.hasAlbumArt()) return primary;
        if (!TrackSnapshot.clean(primary.sourcePackage).equals(TrackSnapshot.clean(secondary.sourcePackage))) return primary;
        String pTitle = TrackSnapshot.clean(primary.title);
        String sTitle = TrackSnapshot.clean(secondary.title);
        if (!pTitle.isEmpty() && !sTitle.isEmpty() && !pTitle.equals(sTitle)) return primary;
        return new TrackSnapshot(primary.sourcePackage, primary.title, primary.artist, primary.playing, primary.sourceType, secondary.albumArt, primary.durationMs, primary.positionMs);
    }

    private TrackSnapshot readFromMediaSessions(StatusBarNotification[] notifications) {
        try {
            MediaSessionManager msm = (MediaSessionManager) app.getSystemService(Context.MEDIA_SESSION_SERVICE);
            ComponentName listener = new ComponentName(app, MusicNotificationListenerService.class);
            List<MediaController> controllers = msm.getActiveSessions(listener);
            if (controllers == null) return TrackSnapshot.empty();

            TrackSnapshot fallback = TrackSnapshot.empty();
            for (MediaController c : controllers) {
                if (c == null) continue;
                String pkg = c.getPackageName();
                if (pkg == null || pkg.isEmpty()) continue;
                if (!prefs.players().isEmpty() && !prefs.isPlayer(pkg)) continue;

                boolean playing = isPlaying(c);
                MediaMetadata m = c.getMetadata();
                if (m == null) continue;
                String title = first(m.getString(MediaMetadata.METADATA_KEY_TITLE), m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE));
                String artist = first(m.getString(MediaMetadata.METADATA_KEY_ARTIST), m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST), m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE));
                Bitmap albumArt = normalizeBitmap(firstBitmap(
                        m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART),
                        m.getBitmap(MediaMetadata.METADATA_KEY_ART),
                        m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON),
                        metadataDescriptionBitmap(m)));
                long durationMs = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
                long positionMs = currentPosition(c);
                TrackSnapshot s = new TrackSnapshot(pkg, title, artist, playing, TrackSnapshot.SOURCE_MEDIA_SESSION, albumArt, durationMs, positionMs);
                if (s.hasText() && playing) return s;
                if (s.hasText() && hasActiveNotificationForPackage(notifications, pkg)) fallback = s;
            }
            return fallback;
        } catch (SecurityException se) {
            Logx.e("MediaSession permission/listener unavailable", se);
            return TrackSnapshot.empty();
        } catch (Throwable t) {
            Logx.e("readFromMediaSessions failed", t);
            return TrackSnapshot.empty();
        }
    }

    private TrackSnapshot readFromActiveNotifications(StatusBarNotification[] arr, boolean audioActive, boolean notificationsFresh) {
        try {
            if (arr == null) return TrackSnapshot.empty();
            if (!notificationsFresh && !audioActive) return TrackSnapshot.empty();
            for (StatusBarNotification sbn : arr) {
                if (sbn == null || sbn.getNotification() == null) continue;
                String pkg = sbn.getPackageName();
                if (pkg == null || pkg.isEmpty()) continue;
                if (!prefs.players().isEmpty() && !prefs.isPlayer(pkg)) continue;
                Notification n = sbn.getNotification();
                Bundle e = n.extras;
                if (e == null) continue;
                String title = str(e.getCharSequence(Notification.EXTRA_TITLE));
                String text = str(e.getCharSequence(Notification.EXTRA_TEXT));
                String big = str(e.getCharSequence(Notification.EXTRA_BIG_TEXT));
                String sub = str(e.getCharSequence(Notification.EXTRA_SUB_TEXT));
                String artist = first(text, big, sub);
                Bitmap albumArt = normalizeBitmap(extractNotificationArt(n, e));
                long durationMs = -1L;
                long positionMs = -1L;
                if (canReusePlaybackState(pkg)) {
                    durationMs = lastGood.durationMs;
                    positionMs = lastGood.positionMs;
                }
                TrackSnapshot s = new TrackSnapshot(pkg, title, artist, audioActive, TrackSnapshot.SOURCE_NOTIFICATION, albumArt, durationMs, positionMs);
                if (s.hasText()) return s;
            }
        } catch (Throwable t) {
            Logx.e("readFromActiveNotifications failed", t);
        }
        return TrackSnapshot.empty();
    }

    private boolean canReusePlaybackState(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        if (!pkg.equals(TrackSnapshot.clean(lastGood.sourcePackage))) return false;
        return lastGood.hasSeekRange() && System.currentTimeMillis() - lastGoodAt < 8000L;
    }

    private boolean hasActiveNotificationForPackage(StatusBarNotification[] arr, String pkg) {
        if (arr == null || pkg == null || pkg.isEmpty()) return false;
        for (StatusBarNotification sbn : arr) {
            if (sbn == null) continue;
            if (pkg.equals(sbn.getPackageName()) && sbn.getNotification() != null) return true;
        }
        return false;
    }

    private static boolean isPlaying(MediaController c) {
        try {
            PlaybackState s = c.getPlaybackState();
            if (s == null) return false;
            int st = s.getState();
            return st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
                    || st == PlaybackState.STATE_FAST_FORWARDING || st == PlaybackState.STATE_REWINDING
                    || st == PlaybackState.STATE_SKIPPING_TO_NEXT || st == PlaybackState.STATE_SKIPPING_TO_PREVIOUS;
        } catch (Throwable t) { return false; }
    }

    private static long currentPosition(MediaController c) {
        try {
            PlaybackState s = c.getPlaybackState();
            if (s == null) return -1L;
            long position = Math.max(-1L, s.getPosition());
            if (position < 0L) return -1L;
            int state = s.getState();
            if (state == PlaybackState.STATE_PLAYING
                    || state == PlaybackState.STATE_BUFFERING
                    || state == PlaybackState.STATE_FAST_FORWARDING
                    || state == PlaybackState.STATE_REWINDING) {
                long updatedAt = s.getLastPositionUpdateTime();
                float speed = s.getPlaybackSpeed();
                if (updatedAt > 0L && speed > 0f) {
                    long delta = SystemClock.elapsedRealtime() - updatedAt;
                    if (delta > 0L) {
                        position += Math.round(delta * speed);
                    }
                }
            }
            return position;
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    public static boolean seekTo(Context context, String packageName, long positionMs) {
        if (context == null || packageName == null || packageName.isEmpty() || positionMs < 0L) return false;
        try {
            Context app = context.getApplicationContext();
            MediaSessionManager msm = (MediaSessionManager) app.getSystemService(Context.MEDIA_SESSION_SERVICE);
            ComponentName listener = new ComponentName(app, MusicNotificationListenerService.class);
            List<MediaController> controllers = msm == null ? null : msm.getActiveSessions(listener);
            if (controllers == null) return false;
            for (MediaController c : controllers) {
                if (c == null || !packageName.equals(c.getPackageName())) continue;
                MediaController.TransportControls controls = c.getTransportControls();
                if (controls == null) continue;
                controls.seekTo(positionMs);
                return true;
            }
        } catch (Throwable t) {
            Logx.e("seekTo failed", t);
        }
        return false;
    }

    public static TrackSnapshot enrichWithLivePlaybackState(Context context, TrackSnapshot base) {
        if (context == null || base == null || !base.hasText()) return base == null ? TrackSnapshot.empty() : base;
        String packageName = TrackSnapshot.clean(base.sourcePackage);
        if (packageName.isEmpty()) return base;
        try {
            Context app = context.getApplicationContext();
            MediaSessionManager msm = (MediaSessionManager) app.getSystemService(Context.MEDIA_SESSION_SERVICE);
            ComponentName listener = new ComponentName(app, MusicNotificationListenerService.class);
            List<MediaController> controllers = msm == null ? null : msm.getActiveSessions(listener);
            if (controllers == null) return base;
            for (MediaController c : controllers) {
                if (c == null || !packageName.equals(c.getPackageName())) continue;
                MediaMetadata m = c.getMetadata();
                String title = base.title;
                String artist = base.artist;
                long durationMs = base.durationMs;
                if (m != null) {
                    String metaTitle = first(m.getString(MediaMetadata.METADATA_KEY_TITLE), m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE));
                    String metaArtist = first(m.getString(MediaMetadata.METADATA_KEY_ARTIST), m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST), m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE));
                    if (!metaTitle.isEmpty()) title = metaTitle;
                    if (!metaArtist.isEmpty()) artist = metaArtist;
                    long metaDuration = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
                    if (metaDuration > 1000L) durationMs = metaDuration;
                }
                long positionMs = currentPosition(c);
                boolean playing = isPlaying(c) || base.playing;
                if (positionMs < 0L && durationMs <= 0L) return base;
                long safeDuration = durationMs > 0L ? durationMs : base.durationMs;
                long safePosition = positionMs >= 0L ? positionMs : base.positionMs;
                return new TrackSnapshot(packageName, title, artist, playing, base.sourceType, base.albumArt, safeDuration, safePosition);
            }
        } catch (Throwable t) {
            Logx.e("enrichWithLivePlaybackState failed", t);
        }
        return base;
    }

    public static boolean hasYandexReactionCustomActions(Context context) {
        return findYandexReactionCustomAction(context, false) != null
                && findYandexReactionCustomAction(context, true) != null;
    }

    public static boolean performYandexReactionCustomAction(Context context, boolean dislike) {
        ReactionCustomAction found = findYandexReactionCustomAction(context, dislike);
        if (found == null || found.controller == null || found.action == null) return false;
        try {
            found.controller.getTransportControls().sendCustomAction(found.action.getAction(), null);
            return true;
        } catch (Throwable t) {
            Logx.e("Yandex Music custom reaction action failed", t);
            return false;
        }
    }

    private static ReactionCustomAction findYandexReactionCustomAction(Context context, boolean dislike) {
        if (context == null) return null;
        try {
            Context app = context.getApplicationContext();
            MediaSessionManager msm = (MediaSessionManager) app.getSystemService(Context.MEDIA_SESSION_SERVICE);
            ComponentName listener = new ComponentName(app, MusicNotificationListenerService.class);
            List<MediaController> controllers = msm == null ? null : msm.getActiveSessions(listener);
            if (controllers == null) return null;

            for (MediaController controller : controllers) {
                if (controller == null) continue;
                if (!"ru.yandex.music".equals(controller.getPackageName())) continue;
                PlaybackState state = controller.getPlaybackState();
                List<PlaybackState.CustomAction> actions = state == null ? null : state.getCustomActions();
                if (actions == null) continue;

                for (PlaybackState.CustomAction action : actions) {
                    if (action == null) continue;
                    String probe = ((action.getAction() == null ? "" : action.getAction()) + " "
                            + (action.getName() == null ? "" : action.getName().toString()))
                            .trim()
                            .toLowerCase(java.util.Locale.ROOT);

                    boolean looksDislike = probe.contains("dislike")
                            || probe.contains("thumb_down")
                            || probe.contains("thumbdown")
                            || probe.contains("не нравится");
                    boolean looksLike = !looksDislike && (
                            probe.contains("like")
                                    || probe.contains("thumb_up")
                                    || probe.contains("thumbup")
                                    || probe.contains("нравится")
                    );

                    if (dislike && looksDislike) return new ReactionCustomAction(controller, action);
                    if (!dislike && looksLike) return new ReactionCustomAction(controller, action);
                }
            }
        } catch (Throwable t) {
            Logx.e("find Yandex Music custom reaction action failed", t);
        }
        return null;
    }

    private static final class ReactionCustomAction {
        final MediaController controller;
        final PlaybackState.CustomAction action;

        ReactionCustomAction(MediaController controller, PlaybackState.CustomAction action) {
            this.controller = controller;
            this.action = action;
        }
    }

    private boolean isAudioPlaybackActive() {
        try {
            AudioManager audioManager = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
            return audioManager != null && audioManager.isMusicActive();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String first(String... values) {
        if (values == null) return "";
        for (String v : values) {
            v = TrackSnapshot.clean(v);
            if (!v.isEmpty()) return v;
        }
        return "";
    }

    private Bitmap extractNotificationArt(Notification notification, Bundle extras) {
        Bitmap fromExtras = firstBitmap(
                bitmapOf(extras.get(Notification.EXTRA_LARGE_ICON_BIG)),
                bitmapOf(extras.get(Notification.EXTRA_LARGE_ICON)),
                bitmapOf(extras.get(Notification.EXTRA_PICTURE)),
                bitmapOf(extras.get("android.picture")),
                bitmapOf(extras.get("android.pictureIcon")));
        if (fromExtras != null) return fromExtras;

        try {
            Icon icon = notification.getLargeIcon();
            return bitmapOf(icon);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Bitmap firstBitmap(Bitmap... values) {
        if (values == null) return null;
        for (Bitmap value : values) {
            if (value != null && value.getWidth() > 0 && value.getHeight() > 0) return value;
        }
        return null;
    }

    private Bitmap normalizeBitmap(Bitmap bitmap) {
        if (bitmap == null) return null;
        try {
            int maxSide = Math.max(512, Math.round(app.getResources().getDisplayMetrics().density * 220f));
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            if (width <= 0 || height <= 0) return null;
            if (width <= maxSide && height <= maxSide) return bitmap;
            float scale = Math.min((float) maxSide / width, (float) maxSide / height);
            int targetW = Math.max(1, Math.round(width * scale));
            int targetH = Math.max(1, Math.round(height * scale));
            return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true);
        } catch (Throwable t) {
            Logx.e("normalizeBitmap failed", t);
            return null;
        }
    }

    private Bitmap bitmapOf(Object value) {
        if (value instanceof Bitmap) return (Bitmap) value;
        if (value instanceof Icon) return bitmapOf((Icon) value);
        if (value instanceof BitmapDrawable) return ((BitmapDrawable) value).getBitmap();
        if (value instanceof Drawable && value instanceof BitmapDrawable) return ((BitmapDrawable) value).getBitmap();
        return null;
    }

    private Bitmap bitmapOf(Icon icon) {
        if (icon == null) return null;
        try {
            Drawable drawable = icon.loadDrawable(app);
            if (drawable instanceof BitmapDrawable) return ((BitmapDrawable) drawable).getBitmap();
        } catch (Throwable ignored) {}
        return null;
    }

    private Bitmap metadataDescriptionBitmap(MediaMetadata metadata) {
        if (metadata == null) return null;
        try {
            MediaDescription description = metadata.getDescription();
            if (description == null) return null;
            Bitmap iconBitmap = description.getIconBitmap();
            if (iconBitmap != null) return iconBitmap;
            return bitmapFromUri(description.getIconUri());
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Bitmap bitmapFromUri(Uri uri) {
        if (uri == null) return null;
        String scheme = uri.getScheme();
        if (scheme == null) return null;
        if (!"content".equalsIgnoreCase(scheme)
                && !"android.resource".equalsIgnoreCase(scheme)
                && !"file".equalsIgnoreCase(scheme)) {
            return null;
        }
        try {
            Drawable drawable = Drawable.createFromStream(app.getContentResolver().openInputStream(uri), uri.toString());
            if (drawable instanceof BitmapDrawable) return ((BitmapDrawable) drawable).getBitmap();
        } catch (Throwable ignored) {}
        return null;
    }

    private static String str(CharSequence c) { return c == null ? "" : TrackSnapshot.clean(c.toString()); }
}
