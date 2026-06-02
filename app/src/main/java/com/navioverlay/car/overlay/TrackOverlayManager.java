package com.navioverlay.car.overlay;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.navioverlay.car.core.OverlayFonts;
import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Ui;
import com.navioverlay.car.engine.MusicStateDetector;
import com.navioverlay.car.engine.TrackSnapshot;
import com.navioverlay.car.services.ForegroundState;

public final class TrackOverlayManager {
    private TrackOverlayManager() {}

    static LinearLayout overlayView;
    static LinearLayout reactionTopRow;
    static LinearLayout reactionMiddleRow;
    static LinearLayout reactionBottomRow;
    static LinearLayout reactionLeftSlot;
    static LinearLayout reactionRightSlot;
    static LinearLayout panelView;
    static LinearLayout contentRow;
    static LinearLayout specialFixedRow;
    static LinearLayout specialRightColumn;
    static ImageView albumArtView;
    static ImageView yandexLikeView;
    static ImageView yandexDislikeView;
    static OutlineTextView lineView;
    static LinearLayout seekContainer;
    static SeekBar seekBarView;
    static LinearLayout controlsRow;
    static WindowManager wm;
    static WindowManager.LayoutParams currentParams;
    static boolean hostAttached = false;
    static boolean contentSoftHidden = false;
    static String lastTitle = "";
    static String lastArtist = "";
    static String lastRenderedText = "";
    static Bitmap lastAlbumArt;
    static boolean controlsVisible = false;
    static int lastDesign = -1;
    static final Handler h = new Handler(Looper.getMainLooper());
    static final Runnable hideTask = TrackOverlayManager::hideOnMain;
    static final Runnable testHideTask = TrackOverlayManager::hideTestOnMain;
    static final Runnable undimTask = TrackOverlayManager::restoreAlphaOnMain;
    static final Runnable hideEditModeTask = TrackOverlayManager::hideEditModeOnMain;
    static final Runnable collapseHiddenHostTask = TrackOverlayManager::collapseHiddenHostOnMain;
    static final Runnable recoveryTask = TrackOverlayManager::attemptDeferredRecoveryOnMain;
    static final Runnable seekProgressTask = TrackOverlayManager::updateSeekProgressOnMain;
    static final Runnable albumArtSingleTapTask = TrackOverlayManager::performAlbumArtSingleTapOnMain;
    static final Runnable albumArtTapDecisionTask = TrackOverlayManager::performAlbumArtTapDecisionOnMain;
    static final Runnable albumArtRefreshTask = TrackOverlayManager::refreshAlbumArtOnMain;
    static final Runnable albumArtTemporaryHideLiftTask = TrackOverlayManager::endAlbumArtTemporaryHideOnMain;
    static ObjectAnimator marqueeAnimator;
    static int lastAppliedPosition = -1;
    static boolean lastAppliedCustomPosition = false;
    static int lastAppliedOffsetX = -1;
    static int lastAppliedOffsetY = -1;
    static boolean fixedWindowEditMode = false;
    static boolean resizingFixedWindow = false;
    static float pinchStartSpanX = 0f;
    static int pinchStartWidth = 0;
    static int downX;
    static int downY;
    static int downGravity;
    static float touchX;
    static float touchY;
    static boolean dragging;
    static boolean dragArmed;
    static boolean longPressTriggered;
    static Runnable pendingLongPressTask;
    static long lastTapUpMs = 0L;
    static long lastAlbumArtTapUpMs = 0L;
    static int albumArtTapCount = 0;
    static float albumArtDownX = 0f;
    static float albumArtDownY = 0f;
    static final long DOUBLE_TAP_MS = 320L;
    static final int TAP_SLOP_PX = 12;
    static final long EDIT_MODE_TIMEOUT_MS = 4000L;
    static final long HIDDEN_HOST_COLLAPSE_DELAY_MS = 2000L;
    static final int TEST_DISPLAY_MS = 5000;
    static long testModeUntilAt = 0L;
    static long volumeDimUntilAt = 0L;
    static long albumArtTemporaryHideUntilAt = 0L;
    static long sessionVisibleUntilAt = 0L;
    static boolean sessionContinuous = false;
    static boolean pauseHideFrozen = false;
    static boolean sessionRecoveryRestartRequested = false;
    static long transientRecoveryNotBeforeAt = 0L;
    static long lastControlledRecoveryAt = 0L;
    static Context lastAppContext;
    static final long CONTROLLED_RECOVERY_BACKOFF_MS = 1800L;
    static TrackSnapshot lastTrackSnapshot = TrackSnapshot.empty();
    static final SeekSessionState seekSession = new SeekSessionState();
    static boolean seekTrackingActive = false;
    static boolean seekTouchActive = false;
    static long lastSeekProgressRefreshAt = 0L;
    static volatile String lastSeekDebugReason = "init";
    static Bitmap placeholderAlbumArtBitmap;
    static int albumArtRetryCount = 0;
    static boolean albumArtWaitingForReal = false;

    public static boolean canDraw(Context c) {
        return Settings.canDrawOverlays(c);
    }

    public static String lastSeekDebugReason() {
        return lastSeekDebugReason == null ? "" : lastSeekDebugReason;
    }

    public static boolean seekSessionHasRange() {
        return seekSession.hasRange();
    }

    public static long seekSessionDurationMs() {
        return seekSession.durationMs();
    }

    public static long seekSessionEstimatedPositionMs() {
        return seekSession.estimatePositionNow();
    }

    public static boolean albumArtWaitingForReal() {
        return albumArtWaitingForReal;
    }

    public static int albumArtRetryCount() {
        return albumArtRetryCount;
    }

    public static void show(Context c, String title, String artist) {
        showInternal(c, title, artist, false);
    }

    public static void showTrack(Context c, TrackSnapshot track) {
        if (track == null) {
            hide();
            return;
        }
        if (isReverseBlocked(c)) {
            hideForReverse(c);
            return;
        }
        TrackSnapshot enriched = MusicStateDetector.enrichWithLivePlaybackState(c, track);
        lastTrackSnapshot = enriched;
        syncSeekSessionState(enriched);
        showInternal(c, enriched.title, enriched.artist, enriched.albumArt, false);
    }

    public static void test(Context c) {
        Context app = c.getApplicationContext();
        final String ft = "Очень длинное название тестовой песни, которое должно переноситься на следующую строку";
        final String fa = "Исполнитель / Группа";
        lastTrackSnapshot = new TrackSnapshot(
                "ru.yandex.music",
                ft,
                fa,
                true,
                TrackSnapshot.SOURCE_NOTIFICATION,
                null,
                304_000L,
                43_000L
        );
        syncSeekSessionState(lastTrackSnapshot);
        h.post(() -> showOrUpdateOnMain(app, ft, fa, null, true, TEST_DISPLAY_MS, true));
    }

    static void showInternal(Context raw, String title, String artist, boolean test) {
        showInternal(raw, title, artist, null, test);
    }

    static void showInternal(Context raw, String title, String artist, Bitmap albumArt, boolean test) {
        Context c = raw.getApplicationContext();
        if (!canDraw(c)) return;
        if (!test && isReverseBlocked(c)) {
            hideForReverse(c);
            return;
        }
        String t = clean(title);
        String a = clean(artist);
        if (t.isEmpty() && a.isEmpty() && !test) return;
        if (t.isEmpty()) t = "Неизвестный трек";
        final String ft = t;
        final String fa = a;
        final Bitmap cover = albumArt;
        h.post(() -> showOrUpdateOnMain(c, ft, fa, cover, test, test ? TEST_DISPLAY_MS : -1, test));
    }

    static String clean(String s) {
        return TrackSnapshot.clean(s);
    }

    static final class DisplayTextSpec {
        final String plainText;
        final String safeTitle;
        final String safeArtist;
        final int format;
        final int artistStart;
        final int artistEnd;
        final int titleStart;
        final int titleEnd;

        DisplayTextSpec(String plainText, String safeTitle, String safeArtist, int format,
                        int artistStart, int artistEnd, int titleStart, int titleEnd) {
            this.plainText = plainText == null ? "" : plainText;
            this.safeTitle = safeTitle == null ? "" : safeTitle;
            this.safeArtist = safeArtist == null ? "" : safeArtist;
            this.format = format;
            this.artistStart = artistStart;
            this.artistEnd = artistEnd;
            this.titleStart = titleStart;
            this.titleEnd = titleEnd;
        }

        boolean hasArtistSpan() {
            return artistStart >= 0 && artistEnd > artistStart;
        }

        boolean hasTitleSpan() {
            return titleStart >= 0 && titleEnd > titleStart;
        }
    }

    static DisplayTextSpec buildDisplayTextSpec(String title, String artist, Prefs prefs) {
        String safeTitle = clean(title);
        String safeArtist = clean(artist);
        if (safeTitle.isEmpty()) safeTitle = "Неизвестный трек";
        int format = prefs == null ? Prefs.TEXT_FORMAT_ARTIST_TITLE : prefs.textOutputFormat();
        if (format == Prefs.TEXT_FORMAT_TITLE_ONLY) {
            return new DisplayTextSpec(safeTitle, safeTitle, safeArtist, format, -1, -1, 0, safeTitle.length());
        }
        if (format == Prefs.TEXT_FORMAT_ARTIST_ONLY) {
            String artistOnly = safeArtist.isEmpty() ? safeTitle : safeArtist;
            boolean titleFallback = safeArtist.isEmpty();
            return new DisplayTextSpec(
                    artistOnly,
                    safeTitle,
                    safeArtist,
                    format,
                    titleFallback ? -1 : 0,
                    titleFallback ? -1 : artistOnly.length(),
                    titleFallback ? 0 : -1,
                    titleFallback ? artistOnly.length() : -1
            );
        }
        if (safeArtist.isEmpty()) {
            return new DisplayTextSpec(safeTitle, safeTitle, safeArtist, format, -1, -1, 0, safeTitle.length());
        }
        String separator = " - ";
        if (format == Prefs.TEXT_FORMAT_TITLE_ARTIST) {
            String plain = safeTitle + separator + safeArtist;
            return new DisplayTextSpec(
                    plain,
                    safeTitle,
                    safeArtist,
                    format,
                    safeTitle.length() + separator.length(),
                    plain.length(),
                    0,
                    safeTitle.length()
            );
        }
        String plain = safeArtist + separator + safeTitle;
        return new DisplayTextSpec(
                plain,
                safeTitle,
                safeArtist,
                format,
                0,
                safeArtist.length(),
                safeArtist.length() + separator.length(),
                plain.length()
        );
    }

    static String format(String title, String artist, Prefs prefs) {
        return buildDisplayTextSpec(title, artist, prefs).plainText;
    }

    static void showOrUpdateOnMain(Context c, String title, String artist, Bitmap albumArt, boolean forceRestartTimer, int overrideHideMs, boolean testMode) {
        TrackOverlayRenderDelegate.showOrUpdateOnMain(c, title, artist, albumArt, forceRestartTimer, overrideHideMs, testMode);
    }

    static boolean isTestModeActive() {
        return TrackOverlayRuntimeHelper.isTestModeActive();
    }

    static boolean isTestModeActiveAt(long now) {
        return TrackOverlayRuntimeHelper.isTestModeActiveAt(now);
    }

    static boolean shouldSessionBeVisibleAt(long now) {
        return TrackOverlayRuntimeHelper.shouldSessionBeVisibleAt(now);
    }

    public static boolean shouldSessionBeVisibleNow() {
        return TrackOverlayRuntimeHelper.shouldSessionBeVisibleAt(SystemClock.uptimeMillis());
    }

    public static boolean isSessionCurrentlyPresentedNow() {
        return TrackOverlayRuntimeHelper.isSessionCurrentlyPresented();
    }

    static int remainingSessionMs(long now, Prefs prefs) {
        return TrackOverlayRuntimeHelper.remainingSessionMs(now, prefs);
    }

    static boolean isPauseHoldModeActive(Prefs prefs) {
        return TrackOverlayRuntimeHelper.isPauseHoldModeActive(prefs);
    }

    public static void pauseAutoHideForPause() {
        h.post(TrackOverlayManager::pauseAutoHideForPauseOnMain);
    }

    public static void resumeAutoHideAfterPause(Context raw) {
        Context app = raw == null ? null : raw.getApplicationContext();
        h.post(() -> resumeAutoHideAfterPauseOnMain(app));
    }

    static void pauseAutoHideForPauseOnMain() {
        pauseHideFrozen = true;
        h.removeCallbacks(hideTask);
        h.removeCallbacks(testHideTask);
    }

    static void resumeAutoHideAfterPauseOnMain(Context app) {
        if (!pauseHideFrozen) return;
        pauseHideFrozen = false;
        if (app == null) app = lastAppContext;
        if (app == null) return;
        Prefs prefs = new Prefs(app);
        if (isTestModeActive()) {
            testModeUntilAt = SystemClock.uptimeMillis() + TEST_DISPLAY_MS;
            restartTestHideTimerForMs(TEST_DISPLAY_MS);
            return;
        }
        if (prefs.displayWhilePlaying()) {
            sessionContinuous = true;
            sessionVisibleUntilAt = Long.MAX_VALUE;
            h.removeCallbacks(hideTask);
            return;
        }
        int ms = Math.max(1000, prefs.displayMs());
        sessionContinuous = false;
        sessionVisibleUntilAt = SystemClock.uptimeMillis() + ms;
        restartHideTimerForMs(ms);
    }

    static boolean isHostActuallyVisible() {
        return TrackOverlayRuntimeHelper.isHostActuallyVisible();
    }

    static boolean isSessionCurrentlyPresented() {
        return TrackOverlayRuntimeHelper.isSessionCurrentlyPresented();
    }

    static void restoreVisibleContentState() {
        TrackOverlayRuntimeHelper.restoreVisibleContentState();
    }

    static void createOverlayViews(Context c) {
        TrackOverlayRenderDelegate.createOverlayViews(c);
    }

    static boolean shouldUseExpandedFixedAlbumArt(Prefs p) {
        return p.featureFixedWindow() && p.featureControls() && !p.featureSeekBar() && p.featureAlbumArt();
    }

    static void detachFromParent(android.view.View view) {
        if (view == null) return;
        android.view.ViewParent parent = view.getParent();
        if (parent instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) parent).removeView(view);
        }
    }

    static void ensureNormalLayout() {
        TrackOverlayRenderDelegate.ensureNormalLayout();
    }

    static void ensureSpecialFixedLayout() {
        TrackOverlayRenderDelegate.ensureSpecialFixedLayout();
    }

    static void applyAlbumArt(Context c, Prefs p, Bitmap albumArt) {
        TrackOverlayRenderDelegate.applyAlbumArt(c, p, albumArt);
    }

    static int estimateExpandedFixedAlbumArtPx(Context c, Prefs p, int textSize, int fallbackPx) {
        return TrackOverlayRenderDelegate.estimateExpandedFixedAlbumArtPx(c, p, textSize, fallbackPx);
    }

    static void scheduleAlbumArtRefreshIfNeeded(Context c, Prefs p, Bitmap rawAlbumArt) {
        TrackOverlayRenderDelegate.scheduleAlbumArtRefreshIfNeeded(c, p, rawAlbumArt);
    }

    static void resetAlbumArtRetryState() {
        cancelAlbumArtCallbacks();
        albumArtWaitingForReal = false;
        albumArtRetryCount = 0;
    }

    static void resetFixedWindowEditState() {
        TrackOverlayRuntimeHelper.resetFixedWindowEditState();
    }

    static void resetTouchState() {
        TrackOverlayRuntimeHelper.resetTouchState();
    }

    static void resetSeekState() {
        TrackOverlayRuntimeHelper.resetSeekState();
    }

    static void cancelHideCallbacks() {
        h.removeCallbacks(hideTask);
        h.removeCallbacks(testHideTask);
    }

    static void cancelSeekCallbacks() {
        h.removeCallbacks(seekProgressTask);
    }

    static void cancelAlbumArtCallbacks() {
        h.removeCallbacks(albumArtRefreshTask);
    }

    static void cancelAlbumArtSingleTapCallback() {
        h.removeCallbacks(albumArtSingleTapTask);
        h.removeCallbacks(albumArtTapDecisionTask);
    }

    static void cancelEditCallbacks() {
        h.removeCallbacks(hideEditModeTask);
        h.removeCallbacks(collapseHiddenHostTask);
    }

    static void cancelRecoveryCallbacks() {
        h.removeCallbacks(recoveryTask);
    }

    static void cancelDimCallbacks() {
        h.removeCallbacks(undimTask);
    }

    static void cancelAllScheduledCallbacks() {
        cancelHideCallbacks();
        cancelSeekCallbacks();
        cancelAlbumArtCallbacks();
        cancelAlbumArtSingleTapCallback();
        cancelEditCallbacks();
        cancelRecoveryCallbacks();
        cancelDimCallbacks();
    }

    static void resetRenderedContentState() {
        TrackOverlayRuntimeHelper.resetRenderedContentState();
    }

    static void resetSessionTimingState() {
        TrackOverlayRuntimeHelper.resetSessionTimingState();
    }

    static void refreshAlbumArtOnMain() {
        TrackOverlayRenderDelegate.refreshAlbumArtOnMain();
    }

    static void addControlButton(Context c, LinearLayout row, String text, int keyCode) {
        TextView b = new TextView(c);
        b.setText(text);
        b.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setTextColor(0xFFFFFFFF);
        b.setIncludeFontPadding(false);
        b.setOnClickListener(v -> sendMediaKey(c, keyCode));
        row.addView(b);
    }

    static ImageView buildReactionImageButton(Context c, int resId, boolean dislike) {
        ImageView v = new ImageView(c);
        v.setImageResource(resId);
        v.setBackground(null);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setAdjustViewBounds(true);
        v.setOnClickListener(view -> {
            view.animate().cancel();
            if (dislike) {
                view.animate().alpha(0.22f).scaleX(1.08f).scaleY(1.08f).setDuration(85L).withEndAction(() ->
                        view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150L).start()
                ).start();
            } else {
                view.animate().scaleX(1.16f).scaleY(1.16f).setDuration(90L).withEndAction(() ->
                        view.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
                ).start();
            }
            if (dislike) com.navioverlay.car.services.MusicNotificationListenerService.performYandexMusicDislikeAction(lastTrackSnapshot);
            else com.navioverlay.car.services.MusicNotificationListenerService.performYandexMusicLikeAction(lastTrackSnapshot);
            if (lastAppContext != null) {
                h.postDelayed(() -> refresh(lastAppContext), 180L);
                h.postDelayed(() -> refresh(lastAppContext), 520L);
            }
        });
        return v;
    }

    static void applyControlsLayout(Context c, Prefs p) {
        MediaControlsLayoutHelper.applyControlsLayout(c, p, controlsRow);
    }

    static void sendMediaKey(Context c, int keyCode) {
        try {
            AudioManager am = (AudioManager) c.getApplicationContext().getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            long now = SystemClock.uptimeMillis();
            am.dispatchMediaKeyEvent(new android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_DOWN, keyCode, 0));
            am.dispatchMediaKeyEvent(new android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_UP, keyCode, 0));
        } catch (Throwable ignored) {}
    }

    static void applyStyle(Prefs p) {
        TrackOverlayRenderDelegate.applyStyle(p);
    }

    static void updateControlsVisibility(Context c, Prefs p) {
        TrackOverlayRenderDelegate.updateControlsVisibility(c, p);
    }

    static void updateSeekBarVisibility(Context c, Prefs p) {
        TrackOverlayRenderDelegate.updateSeekBarVisibility(c, p);
    }

    static void applySeekBarColors(Prefs p) {
        TrackOverlayRenderDelegate.applySeekBarColors(p);
    }

    static void scheduleSeekProgressUpdates(Context c, boolean immediate) {
        TrackOverlayRenderDelegate.scheduleSeekProgressUpdates(c, immediate);
    }

    static void updateSeekProgressOnMain() {
        TrackOverlayRenderDelegate.updateSeekProgressOnMain();
    }

    static String safeKey(TrackSnapshot track) {
        return TrackOverlayRuntimeHelper.safeKey(track);
    }

    static void syncSeekSessionState(TrackSnapshot snapshot) {
        TrackOverlayRuntimeHelper.syncSeekSessionState(snapshot);
    }

    static boolean hasEffectiveSeekRange() {
        return TrackOverlayRuntimeHelper.hasEffectiveSeekRange();
    }

    static long effectiveSeekDurationMs() {
        return TrackOverlayRuntimeHelper.effectiveSeekDurationMs();
    }

    static long effectiveSeekPositionMs() {
        return TrackOverlayRuntimeHelper.effectiveSeekPositionMs();
    }

    static void trySeekCurrentPosition(int progress) {
        TrackOverlayRenderDelegate.trySeekCurrentPosition(progress);
    }

    static void restartHideTimer(Prefs prefs) {
        cancelHideCallbacks();
        if (prefs != null && prefs.displayWhilePlaying()) return;
        int ms = prefs != null ? prefs.displayMs() : 0;
        if (ms > 0) h.postDelayed(hideTask, ms);
    }

    static void restartHideTimerForMs(int ms) {
        cancelHideCallbacks();
        if (ms > 0) h.postDelayed(hideTask, ms);
    }

    static void restartTestHideTimerForMs(int ms) {
        cancelHideCallbacks();
        if (ms > 0) h.postDelayed(testHideTask, ms);
    }

    static int applySmartTextLayout(Context c, Prefs p, String text) {
        return TrackOverlayRenderDelegate.applySmartTextLayout(c, p, text);
    }

    static void applyFixedWindowTextBehavior(int textWidth, float measuredTextWidth) {
        TrackOverlayRenderDelegate.applyFixedWindowTextBehavior(textWidth, measuredTextWidth);
    }

    static int resolveTextGravity(Prefs prefs, boolean coverVisible, boolean fixedWindow) {
        if (fixedWindow) return Gravity.START | Gravity.CENTER_VERTICAL;
        if (prefs.textAlign() == Prefs.TEXT_ALIGN_LEFT) return Gravity.START | Gravity.CENTER_VERTICAL;
        return coverVisible ? Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL : Gravity.CENTER;
    }

    static void startMarquee(int overflow) {
        TrackOverlayRenderDelegate.startMarquee(overflow);
    }

    static void cancelMarquee() {
        TrackOverlayRenderDelegate.cancelMarquee();
    }

    static boolean canUseAlbumArtActions(Context c) {
        return TrackOverlayInteractionDelegate.canUseAlbumArtActions(c);
    }

    static boolean handleAlbumArtTouch(Context c, android.view.MotionEvent event) {
        return TrackOverlayInteractionDelegate.handleAlbumArtTouch(c, event);
    }

    static void performAlbumArtSingleTapOnMain() {
        TrackOverlayInteractionDelegate.performAlbumArtSingleTapOnMain();
    }

    static void performAlbumArtTapDecisionOnMain() {
        TrackOverlayInteractionDelegate.performAlbumArtTapDecisionOnMain();
    }

    static void startAlbumArtTemporaryHide(Context c) {
        TrackOverlayInteractionDelegate.startAlbumArtTemporaryHide(c);
    }

    static void endAlbumArtTemporaryHideOnMain() {
        TrackOverlayInteractionDelegate.endAlbumArtTemporaryHideOnMain();
    }

    static void openCurrentPlayerAppOnMain(Context c) {
        TrackOverlayInteractionDelegate.openCurrentPlayerAppOnMain(c);
    }

    static void showEditMode(Context c) {
        TrackOverlayInteractionDelegate.showEditMode(c);
    }

    static float getHorizontalSpan(android.view.MotionEvent e) {
        return TrackOverlayInteractionDelegate.getHorizontalSpan(e);
    }

    static boolean beginPinchResize(Context c, android.view.MotionEvent e, Prefs prefs) {
        return TrackOverlayInteractionDelegate.beginPinchResize(c, e, prefs);
    }

    static boolean updatePinchResize(Context c, android.view.MotionEvent e) {
        return TrackOverlayInteractionDelegate.updatePinchResize(c, e);
    }

    static void finishPinchResize(Context c) {
        TrackOverlayInteractionDelegate.finishPinchResize(c);
    }

    static void keepEditModeAlive() {
        TrackOverlayInteractionDelegate.keepEditModeAlive();
    }

    static void hideEditModeOnMain() {
        TrackOverlayInteractionDelegate.hideEditModeOnMain();
    }

    static void keepWindowInsideScreen(Context c, int screenWidth, int screenHeight, int targetWidth) {
        TrackOverlayInteractionDelegate.keepWindowInsideScreen(c, screenWidth, screenHeight, targetWidth);
    }

    static DisplayMetrics getRealDisplayMetrics(Context c) {
        return TrackOverlayRuntimeHelper.getRealDisplayMetrics(c);
    }

    static boolean handleTouch(Context c, android.view.MotionEvent e) {
        return TrackOverlayInteractionDelegate.handleTouch(c, e);
    }

    static void cancelLongPressTask() {
        TrackOverlayInteractionDelegate.cancelLongPressTask();
    }

    static void snapToNearestZone(Context c) {
        TrackOverlayInteractionDelegate.snapToNearestZone(c);
    }

    static void resetToSelectedPreset(Context c) {
        TrackOverlayInteractionDelegate.resetToSelectedPreset(c);
    }

    static WindowManager.LayoutParams params(Context c, Prefs p) {
        return TrackOverlayInteractionDelegate.params(c, p);
    }

    public static void dimTemporarily(Context raw) {
        TrackOverlayInteractionDelegate.dimTemporarily(raw);
    }

    static void restoreAlphaOnMain() {
        TrackOverlayInteractionDelegate.restoreAlphaOnMain();
    }

    static int effectiveWindowAlphaPercent(Prefs prefs) {
        return OverlayRenderHelper.effectiveWindowAlphaPercent(prefs, volumeDimUntilAt, SystemClock.uptimeMillis());
    }

    static void applyPanelBackground(Context c, int bgColor, int strokeWidth, int strokeColor, int corner, int alphaPercent, int design) {
        OverlayRenderHelper.applyPanelBackground(c, panelView, bgColor, strokeWidth, strokeColor, corner, alphaPercent, design);
    }

    static void applyPanelBackgroundAlpha(int alphaPercent) {
        OverlayRenderHelper.applyPanelBackgroundAlpha(panelView, alphaPercent);
    }

    static void applyContentDimAlpha(float alpha) {
        OverlayRenderHelper.applyContentDimAlpha(lineView, albumArtView, controlsRow, seekContainer, reactionTopRow, reactionBottomRow, reactionLeftSlot, reactionRightSlot, yandexLikeView, yandexDislikeView, alpha);
    }

    static int windowPercentToDrawableAlpha(int alphaPercent) {
        return OverlayRenderHelper.windowPercentToDrawableAlpha(alphaPercent);
    }

    static boolean sameBitmap(Bitmap a, Bitmap b) {
        return OverlayRenderHelper.sameBitmap(a, b);
    }

    public static void refresh(Context c) {
        TrackOverlayVisibilityDelegate.refresh(c);
    }

    public static void noteTransientInterruption(Context raw, long quietMs) {
        TrackOverlayVisibilityDelegate.noteTransientInterruption(raw, quietMs);
    }

    public static void requestRecoveryIfNeeded(Context raw, TrackSnapshot track) {
        TrackOverlayVisibilityDelegate.requestRecoveryIfNeeded(raw, track);
    }

    public static void hide() {
        h.post(TrackOverlayManager::hideByEngineOnMain);
    }

    public static void hideForReverse(Context raw) {
        Context app = raw == null ? lastAppContext : raw.getApplicationContext();
        h.post(() -> hideForReverseOnMain(app));
    }

    public static void hideNow() {
        h.post(TrackOverlayManager::hideNowRespectingTestModeOnMain);
    }

    public static void hideNowForce() {
        h.post(TrackOverlayManager::hardResetOverlay);
    }

    public static void markRestoreRequired() {
        h.post(() -> {
            lastRenderedText = "";
            lastAlbumArt = null;
        });
    }

    static void hideByEngineOnMain() {
        TrackOverlayVisibilityDelegate.hideByEngineOnMain();
    }

    static void hideForReverseOnMain(Context c) {
        TrackOverlayVisibilityDelegate.hideForReverseOnMain(c);
    }

    static void hideNowRespectingTestModeOnMain() {
        TrackOverlayVisibilityDelegate.hideNowRespectingTestModeOnMain();
    }

    static void hideOnMain() {
        TrackOverlayVisibilityDelegate.hideOnMain();
    }

    static boolean shouldUseInvisibleReverseMode(Context c) {
        return TrackOverlayVisibilityDelegate.shouldUseInvisibleReverseMode(c);
    }

    static void invisibleReverseHoldOnMain() {
        TrackOverlayVisibilityDelegate.invisibleReverseHoldOnMain();
    }

    static void transientHoldOnMain() {
        TrackOverlayVisibilityDelegate.transientHoldOnMain();
    }

    static void hideTestOnMain() {
        TrackOverlayVisibilityDelegate.hideTestOnMain();
    }

    static void removeOldViewSafely() {
        TrackOverlayVisibilityDelegate.removeOldViewSafely();
    }

    static void hideContentOnMain() {
        TrackOverlayVisibilityDelegate.hideContentOnMain();
    }

    static void collapseHiddenHostOnMain() {
        TrackOverlayVisibilityDelegate.collapseHiddenHostOnMain();
    }

    static void setOverlayTouchThrough(boolean enabled) {
        TrackOverlayVisibilityDelegate.setOverlayTouchThrough(enabled);
    }

    static void setOverlayCollapsedFootprint(boolean collapsed) {
        TrackOverlayVisibilityDelegate.setOverlayCollapsedFootprint(collapsed);
    }

    static void clearOverlayState() {
        TrackOverlayVisibilityDelegate.clearOverlayState();
    }

    static void hardResetOverlay() {
        TrackOverlayVisibilityDelegate.hardResetOverlay();
    }

    static void attemptDeferredRecoveryOnMain() {
        TrackOverlayVisibilityDelegate.attemptDeferredRecoveryOnMain();
    }

    static void attemptRecoveryIfNeededOnMain(Context c, String title, String artist, Bitmap albumArt) {
        TrackOverlayVisibilityDelegate.attemptRecoveryIfNeededOnMain(c, title, artist, albumArt);
    }

    static void detachHostKeepSessionState() {
        TrackOverlayVisibilityDelegate.detachHostKeepSessionState();
    }

    static boolean isReverseBlocked(Context c) {
        return TrackOverlayRuntimeHelper.isReverseBlocked(c);
    }

    static void applyTrackText(Prefs p, String title, String artist) {
        TrackOverlayRuntimeHelper.applyTrackText(p, title, artist);
    }
}
