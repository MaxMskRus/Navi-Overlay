package com.navioverlay.car.overlay;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;

import com.navioverlay.car.R;
import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Ui;
import com.navioverlay.car.engine.MusicStateDetector;
import com.navioverlay.car.engine.TrackSnapshot;

final class TrackOverlayViewFactory {
    private TrackOverlayViewFactory() {}

    static void createOverlayViews(Context c) {
        TrackOverlayManager.overlayView = new LinearLayout(c);
        TrackOverlayManager.overlayView.setOrientation(LinearLayout.VERTICAL);
        TrackOverlayManager.overlayView.setGravity(Gravity.CENTER_HORIZONTAL);
        TrackOverlayManager.overlayView.setClipToPadding(false);
        TrackOverlayManager.overlayView.setClipChildren(false);

        TrackOverlayManager.reactionTopRow = new LinearLayout(c);
        TrackOverlayManager.reactionTopRow.setOrientation(LinearLayout.HORIZONTAL);
        TrackOverlayManager.reactionTopRow.setGravity(Gravity.CENTER_VERTICAL);
        TrackOverlayManager.reactionTopRow.setClipToPadding(false);
        TrackOverlayManager.reactionTopRow.setClipChildren(false);
        TrackOverlayManager.reactionTopRow.setVisibility(LinearLayout.GONE);
        TrackOverlayManager.overlayView.addView(TrackOverlayManager.reactionTopRow, new LinearLayout.LayoutParams(-2, -2));

        TrackOverlayManager.reactionMiddleRow = new LinearLayout(c);
        TrackOverlayManager.reactionMiddleRow.setOrientation(LinearLayout.HORIZONTAL);
        TrackOverlayManager.reactionMiddleRow.setGravity(Gravity.CENTER_VERTICAL);
        TrackOverlayManager.reactionMiddleRow.setClipToPadding(false);
        TrackOverlayManager.reactionMiddleRow.setClipChildren(false);
        TrackOverlayManager.overlayView.addView(TrackOverlayManager.reactionMiddleRow, new LinearLayout.LayoutParams(-2, -2));

        TrackOverlayManager.reactionLeftSlot = new LinearLayout(c);
        TrackOverlayManager.reactionLeftSlot.setOrientation(LinearLayout.HORIZONTAL);
        TrackOverlayManager.reactionLeftSlot.setGravity(Gravity.CENTER);
        TrackOverlayManager.reactionLeftSlot.setClipToPadding(false);
        TrackOverlayManager.reactionLeftSlot.setClipChildren(false);
        TrackOverlayManager.reactionMiddleRow.addView(TrackOverlayManager.reactionLeftSlot, new LinearLayout.LayoutParams(0, -2));

        TrackOverlayManager.panelView = new LinearLayout(c);
        TrackOverlayManager.panelView.setOrientation(LinearLayout.VERTICAL);
        TrackOverlayManager.panelView.setGravity(Gravity.CENTER);
        TrackOverlayManager.panelView.setClipToPadding(false);
        TrackOverlayManager.panelView.setClipChildren(false);
        TrackOverlayManager.panelView.setVisibility(LinearLayout.GONE);
        TrackOverlayManager.panelView.setOnTouchListener((v, e) -> TrackOverlayManager.handleTouch(c, e));
        TrackOverlayManager.reactionMiddleRow.addView(TrackOverlayManager.panelView, new LinearLayout.LayoutParams(-2, -2));

        TrackOverlayManager.reactionRightSlot = new LinearLayout(c);
        TrackOverlayManager.reactionRightSlot.setOrientation(LinearLayout.HORIZONTAL);
        TrackOverlayManager.reactionRightSlot.setGravity(Gravity.CENTER);
        TrackOverlayManager.reactionRightSlot.setClipToPadding(false);
        TrackOverlayManager.reactionRightSlot.setClipChildren(false);
        TrackOverlayManager.reactionMiddleRow.addView(TrackOverlayManager.reactionRightSlot, new LinearLayout.LayoutParams(0, -2));

        TrackOverlayManager.reactionBottomRow = new LinearLayout(c);
        TrackOverlayManager.reactionBottomRow.setOrientation(LinearLayout.HORIZONTAL);
        TrackOverlayManager.reactionBottomRow.setGravity(Gravity.CENTER_VERTICAL);
        TrackOverlayManager.reactionBottomRow.setClipToPadding(false);
        TrackOverlayManager.reactionBottomRow.setClipChildren(false);
        TrackOverlayManager.reactionBottomRow.setVisibility(LinearLayout.GONE);
        LinearLayout.LayoutParams bottomLp = new LinearLayout.LayoutParams(-2, -2);
        bottomLp.topMargin = Ui.dp(c, 6);
        TrackOverlayManager.overlayView.addView(TrackOverlayManager.reactionBottomRow, bottomLp);

        TrackOverlayManager.yandexLikeView = TrackOverlayManager.buildReactionImageButton(c, R.drawable.ic_yandex_like, false);
        TrackOverlayManager.yandexDislikeView = TrackOverlayManager.buildReactionImageButton(c, R.drawable.ic_yandex_dislike, true);

        TrackOverlayManager.contentRow = new LinearLayout(c);
        TrackOverlayManager.contentRow.setOrientation(LinearLayout.HORIZONTAL);
        TrackOverlayManager.contentRow.setGravity(Gravity.CENTER_VERTICAL);
        TrackOverlayManager.contentRow.setClipToPadding(false);
        TrackOverlayManager.contentRow.setClipChildren(false);
        TrackOverlayManager.panelView.addView(TrackOverlayManager.contentRow, new LinearLayout.LayoutParams(-1, -2));

        TrackOverlayManager.specialFixedRow = new LinearLayout(c);
        TrackOverlayManager.specialFixedRow.setOrientation(LinearLayout.HORIZONTAL);
        TrackOverlayManager.specialFixedRow.setGravity(Gravity.CENTER_VERTICAL);
        TrackOverlayManager.specialFixedRow.setClipToPadding(false);
        TrackOverlayManager.specialFixedRow.setClipChildren(false);

        TrackOverlayManager.specialRightColumn = new LinearLayout(c);
        TrackOverlayManager.specialRightColumn.setOrientation(LinearLayout.VERTICAL);
        TrackOverlayManager.specialRightColumn.setGravity(Gravity.CENTER_HORIZONTAL);
        TrackOverlayManager.specialRightColumn.setClipToPadding(false);
        TrackOverlayManager.specialRightColumn.setClipChildren(false);

        TrackOverlayManager.albumArtView = new ImageView(c);
        TrackOverlayManager.albumArtView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        TrackOverlayManager.albumArtView.setVisibility(ImageView.GONE);
        TrackOverlayManager.albumArtView.setOnTouchListener((v, event) -> TrackOverlayManager.handleAlbumArtTouch(c, event));
        TrackOverlayManager.contentRow.addView(TrackOverlayManager.albumArtView, new LinearLayout.LayoutParams(0, 0));

        TrackOverlayManager.lineView = new OutlineTextView(c);
        TrackOverlayManager.lineView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        TrackOverlayManager.lineView.getPaint().setFakeBoldText(true);
        TrackOverlayManager.lineView.setGravity(Gravity.CENTER);
        TrackOverlayManager.lineView.setHorizontallyScrolling(false);
        TrackOverlayManager.contentRow.addView(TrackOverlayManager.lineView, new LinearLayout.LayoutParams(-2, -2));

        TrackOverlayManager.seekContainer = new LinearLayout(c);
        TrackOverlayManager.seekContainer.setOrientation(LinearLayout.VERTICAL);
        TrackOverlayManager.seekContainer.setVisibility(LinearLayout.GONE);
        TrackOverlayManager.panelView.addView(TrackOverlayManager.seekContainer, new LinearLayout.LayoutParams(-1, -2));

        TrackOverlayManager.seekBarView = new SeekBar(c);
        TrackOverlayManager.seekBarView.setMax(1000);
        TrackOverlayManager.seekBarView.setSplitTrack(false);
        TrackOverlayManager.seekBarView.setPadding(0, 0, 0, 0);
        TrackOverlayManager.seekBarView.setOnTouchListener((v, event) -> {
            TrackOverlayManager.seekTouchActive = true;
            v.getParent().requestDisallowInterceptTouchEvent(true);
            if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                TrackOverlayManager.seekTouchActive = false;
            }
            return false;
        });
        TrackOverlayManager.seekBarView.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                long duration = TrackOverlayManager.effectiveSeekDurationMs();
                if (!fromUser || !TrackOverlayManager.seekTrackingActive || TrackOverlayManager.lastTrackSnapshot == null || duration <= 0L) return;
                long target = Math.min(duration, Math.max(0L, Math.round((progress / 1000f) * duration)));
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

            @Override public void onStartTrackingTouch(SeekBar seekBar) {
                TrackOverlayManager.seekTrackingActive = true;
                TrackOverlayManager.cancelHideCallbacks();
            }

            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                TrackOverlayManager.trySeekCurrentPosition(seekBar.getProgress());
                TrackOverlayManager.seekTrackingActive = false;
                TrackOverlayManager.seekTouchActive = false;
                Context ctx = seekBar.getContext().getApplicationContext();
                TrackOverlayManager.restartHideTimer(new Prefs(ctx));
                TrackOverlayManager.scheduleSeekProgressUpdates(ctx, true);
            }
        });
        TrackOverlayManager.seekContainer.addView(TrackOverlayManager.seekBarView, new LinearLayout.LayoutParams(-1, -2));

        TrackOverlayManager.controlsRow = new LinearLayout(c);
        TrackOverlayManager.controlsRow.setOrientation(LinearLayout.HORIZONTAL);
        TrackOverlayManager.controlsRow.setGravity(Gravity.CENTER);
        TrackOverlayManager.controlsRow.setClipToPadding(false);
        TrackOverlayManager.controlsRow.setClipChildren(false);
        TrackOverlayManager.controlsRow.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 8));
        TrackOverlayManager.addControlButton(c, TrackOverlayManager.controlsRow, "⏮", android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        TrackOverlayManager.addControlButton(c, TrackOverlayManager.controlsRow, "⏯", android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        TrackOverlayManager.addControlButton(c, TrackOverlayManager.controlsRow, "⏭", android.view.KeyEvent.KEYCODE_MEDIA_NEXT);
        TrackOverlayManager.panelView.addView(TrackOverlayManager.controlsRow, new LinearLayout.LayoutParams(-1, -2));
        YandexMusicReactionOverlayHelper.update(c, new Prefs(c), 0, 0);
        TrackOverlayManager.controlsVisible = true;
        TrackOverlayManager.lastDesign = -1;
    }

    static void ensureNormalLayout() {
        if (TrackOverlayManager.panelView == null || TrackOverlayManager.contentRow == null || TrackOverlayManager.lineView == null || TrackOverlayManager.controlsRow == null || TrackOverlayManager.albumArtView == null) return;
        TrackOverlayManager.panelView.removeView(TrackOverlayManager.specialFixedRow);
        if (TrackOverlayManager.panelView.indexOfChild(TrackOverlayManager.contentRow) < 0) {
            TrackOverlayManager.panelView.addView(TrackOverlayManager.contentRow, 0, new LinearLayout.LayoutParams(-1, -2));
        }
        TrackOverlayManager.detachFromParent(TrackOverlayManager.albumArtView);
        TrackOverlayManager.detachFromParent(TrackOverlayManager.lineView);
        TrackOverlayManager.detachFromParent(TrackOverlayManager.controlsRow);
        TrackOverlayManager.contentRow.removeAllViews();
        TrackOverlayManager.contentRow.addView(TrackOverlayManager.albumArtView, new LinearLayout.LayoutParams(0, 0));
        TrackOverlayManager.contentRow.addView(TrackOverlayManager.lineView, new LinearLayout.LayoutParams(-2, -2));
        if (TrackOverlayManager.panelView.indexOfChild(TrackOverlayManager.seekContainer) < 0) {
            TrackOverlayManager.panelView.addView(TrackOverlayManager.seekContainer, new LinearLayout.LayoutParams(-1, -2));
        }
        if (TrackOverlayManager.panelView.indexOfChild(TrackOverlayManager.controlsRow) < 0) {
            TrackOverlayManager.panelView.addView(TrackOverlayManager.controlsRow, new LinearLayout.LayoutParams(-1, -2));
        }
        TrackOverlayManager.specialRightColumn.removeAllViews();
        TrackOverlayManager.contentRow.setVisibility(LinearLayout.VISIBLE);
    }

    static void ensureSpecialFixedLayout() {
        if (TrackOverlayManager.panelView == null || TrackOverlayManager.contentRow == null || TrackOverlayManager.lineView == null || TrackOverlayManager.controlsRow == null || TrackOverlayManager.albumArtView == null || TrackOverlayManager.specialFixedRow == null || TrackOverlayManager.specialRightColumn == null) return;
        TrackOverlayManager.panelView.removeView(TrackOverlayManager.contentRow);
        TrackOverlayManager.panelView.removeView(TrackOverlayManager.controlsRow);
        TrackOverlayManager.detachFromParent(TrackOverlayManager.albumArtView);
        TrackOverlayManager.detachFromParent(TrackOverlayManager.lineView);
        TrackOverlayManager.detachFromParent(TrackOverlayManager.controlsRow);
        TrackOverlayManager.specialFixedRow.removeAllViews();
        TrackOverlayManager.specialRightColumn.removeAllViews();
        TrackOverlayManager.specialFixedRow.addView(TrackOverlayManager.albumArtView, new LinearLayout.LayoutParams(0, 0));
        TrackOverlayManager.specialRightColumn.addView(TrackOverlayManager.lineView, new LinearLayout.LayoutParams(-1, -2));
        TrackOverlayManager.specialRightColumn.addView(TrackOverlayManager.controlsRow, new LinearLayout.LayoutParams(-1, -2));
        TrackOverlayManager.specialFixedRow.addView(TrackOverlayManager.specialRightColumn, new LinearLayout.LayoutParams(0, -2, 1f));
        if (TrackOverlayManager.panelView.indexOfChild(TrackOverlayManager.specialFixedRow) < 0) {
            TrackOverlayManager.panelView.addView(TrackOverlayManager.specialFixedRow, 0, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    static void applyAlbumArt(Context c, Prefs p, Bitmap albumArt) {
        if (TrackOverlayManager.contentRow == null || TrackOverlayManager.albumArtView == null || TrackOverlayManager.lineView == null) return;
        boolean wantsCover = p.featureAlbumArt();
        Bitmap effectiveArt = albumArt;
        if (wantsCover && (effectiveArt == null || effectiveArt.isRecycled()) && TrackOverlayManager.lastTrackSnapshot != null && TrackOverlayManager.lastTrackSnapshot.hasText()) {
            effectiveArt = AlbumArtHelper.getPlaceholderAlbumArt(c, Math.max(1, p.textSize()), TrackOverlayManager.placeholderAlbumArtBitmap);
            if (effectiveArt != null) TrackOverlayManager.placeholderAlbumArtBitmap = effectiveArt;
        }
        boolean showCover = wantsCover && effectiveArt != null && !effectiveArt.isRecycled();
        boolean specialLayout = showCover && TrackOverlayManager.shouldUseExpandedFixedAlbumArt(p);
        if (specialLayout) ensureSpecialFixedLayout();
        else ensureNormalLayout();
        TrackOverlayManager.contentRow.setGravity(showCover ? Gravity.CENTER_VERTICAL : Gravity.CENTER);
        TrackOverlayManager.lineView.setGravity(showCover
                ? (specialLayout ? (Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL) : (Gravity.START | Gravity.CENTER_VERTICAL))
                : TrackOverlayManager.resolveTextGravity(p, false, false));
        if (showCover) {
            int textSize = Math.max(1, p.textSize());
            int artDp = Math.max(44, Math.min(92, Math.round(textSize * 2.15f)));
            int baseArtPx = Ui.dp(c, artDp);
            int artPx = specialLayout
                    ? TrackOverlayRenderDelegate.estimateExpandedFixedAlbumArtPx(c, p, textSize, baseArtPx)
                    : baseArtPx;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(artPx, artPx);
            lp.gravity = Gravity.CENTER_VERTICAL;
            lp.setMargins(0, 0, Ui.dp(c, Math.max(10, Math.min(18, Math.round(textSize * 0.42f)))), 0);
            TrackOverlayManager.albumArtView.setLayoutParams(lp);
            TrackOverlayManager.albumArtView.setImageBitmap(effectiveArt);
            int radius = Math.max(12, Math.min(22, Math.round(textSize * 0.55f)));
            TrackOverlayManager.albumArtView.setBackground(Ui.stroke(0x22141B2A, 1, 0x44FFFFFF, radius, c));
            TrackOverlayManager.albumArtView.setClipToOutline(true);
            TrackOverlayManager.albumArtView.setAlpha(1f);
            TrackOverlayManager.albumArtView.setVisibility(ImageView.VISIBLE);
        } else {
            ensureNormalLayout();
            TrackOverlayManager.albumArtView.setImageDrawable(null);
            TrackOverlayManager.albumArtView.setAlpha(1f);
            TrackOverlayManager.albumArtView.setVisibility(ImageView.GONE);
            TrackOverlayManager.albumArtView.setLayoutParams(new LinearLayout.LayoutParams(0, 0));
        }
    }

    static void scheduleAlbumArtRefreshIfNeeded(Context c, Prefs p, Bitmap rawAlbumArt) {
        TrackOverlayManager.cancelAlbumArtCallbacks();
        if (!AlbumArtHelper.shouldScheduleRefresh(p, rawAlbumArt, TrackOverlayManager.lastTrackSnapshot)) {
            TrackOverlayManager.resetAlbumArtRetryState();
            return;
        }
        TrackOverlayManager.albumArtWaitingForReal = true;
        long delayMs = AlbumArtHelper.nextRetryDelayMs(TrackOverlayManager.albumArtRetryCount);
        if (delayMs < 0L) return;
        TrackOverlayManager.h.postDelayed(TrackOverlayManager.albumArtRefreshTask, delayMs);
    }

    static void refreshAlbumArtOnMain() {
        Context c = TrackOverlayManager.lastAppContext;
        if (c == null || !TrackOverlayManager.albumArtWaitingForReal || TrackOverlayManager.lastTrackSnapshot == null || !TrackOverlayManager.lastTrackSnapshot.hasText()) return;
        Prefs p = new Prefs(c);
        if (!p.featureAlbumArt()) {
            TrackOverlayManager.resetAlbumArtRetryState();
            return;
        }
        TrackSnapshot refreshed = new MusicStateDetector(c).read();
        if (refreshed != null
                && refreshed.hasText()
                && TrackOverlayManager.safeKey(refreshed).equals(TrackOverlayManager.safeKey(TrackOverlayManager.lastTrackSnapshot))
                && refreshed.hasAlbumArt()) {
            TrackOverlayManager.lastTrackSnapshot = new TrackSnapshot(
                    refreshed.sourcePackage,
                    refreshed.title,
                    refreshed.artist,
                    refreshed.playing,
                    refreshed.sourceType,
                    refreshed.albumArt,
                    refreshed.durationMs,
                    refreshed.positionMs
            );
            TrackOverlayManager.lastAlbumArt = refreshed.albumArt;
            TrackOverlayManager.resetAlbumArtRetryState();
            applyAlbumArt(c, p, refreshed.albumArt);
            TrackOverlayRenderDelegate.applySmartTextLayout(c, p, TrackOverlayManager.lastRenderedText);
            return;
        }
        TrackOverlayManager.albumArtRetryCount++;
        if (TrackOverlayManager.albumArtRetryCount < AlbumArtHelper.maxRetryCount()) {
            TrackOverlayManager.h.postDelayed(TrackOverlayManager.albumArtRefreshTask, 900L);
        } else {
            TrackOverlayManager.resetAlbumArtRetryState();
        }
    }
}
