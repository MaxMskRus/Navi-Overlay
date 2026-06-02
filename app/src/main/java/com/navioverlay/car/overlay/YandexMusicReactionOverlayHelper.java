package com.navioverlay.car.overlay;

import android.content.Context;
import android.graphics.PorterDuff;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.navioverlay.car.R;
import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Ui;
import com.navioverlay.car.services.MusicNotificationListenerService;

final class YandexMusicReactionOverlayHelper {
    private static final String YANDEX_MUSIC_PACKAGE = "ru.yandex.music";
    private static float dimMirrorAlpha = 1f;

    private YandexMusicReactionOverlayHelper() {}

    static int sideReserveWidthPx(Context c, Prefs p) {
        if (!shouldReserveSides(p)) return 0;
        if (p.yandexReactionsPosition() != Prefs.YANDEX_REACTIONS_POSITION_SIDES) return 0;
        int iconSize = iconSizePx(c, p);
        int outerGap = Ui.dp(c, 3);
        int innerGap = sideInnerGapPx(c, p);
        int slotSlack = Ui.dp(c, 8);
        return (iconSize + outerGap + innerGap + slotSlack) * 2;
    }

    static void update(Context c, Prefs p, int panelWidth, int totalWidth) {
        if (c == null
                || p == null
                || TrackOverlayManager.yandexLikeView == null
                || TrackOverlayManager.yandexDislikeView == null
                || TrackOverlayManager.reactionTopRow == null
                || TrackOverlayManager.reactionBottomRow == null
                || TrackOverlayManager.reactionLeftSlot == null
                || TrackOverlayManager.reactionRightSlot == null) {
            return;
        }

        boolean enabled = shouldShow(p);
        boolean actionsAvailable = TrackOverlayManager.isTestModeActive()
                || MusicNotificationListenerService.hasYandexMusicReactionActions();
        boolean reserveSides = shouldReserveSides(p);
        int position = p.yandexReactionsPosition();
        int iconSize = iconSizePx(c, p);

        applyImageState(p, TrackOverlayManager.yandexLikeView, iconSize, false, enabled, actionsAvailable, MusicNotificationListenerService.isYandexMusicLikeSelected(TrackOverlayManager.lastTrackSnapshot));
        applyImageState(p, TrackOverlayManager.yandexDislikeView, iconSize, true, enabled, actionsAvailable, MusicNotificationListenerService.isYandexMusicDislikeSelected(TrackOverlayManager.lastTrackSnapshot));

        if (!enabled && !reserveSides) {
            detachAll();
            setRowHidden(TrackOverlayManager.reactionTopRow);
            setRowHidden(TrackOverlayManager.reactionBottomRow);
            setSideSlotHidden(TrackOverlayManager.reactionLeftSlot);
            setSideSlotHidden(TrackOverlayManager.reactionRightSlot);
            return;
        }

        if (position == Prefs.YANDEX_REACTIONS_POSITION_TOP) {
            attachToTopOrBottom(c, p, TrackOverlayManager.reactionTopRow, panelWidth, false);
            setRowHidden(TrackOverlayManager.reactionBottomRow);
            setSideSlotHidden(TrackOverlayManager.reactionLeftSlot);
            setSideSlotHidden(TrackOverlayManager.reactionRightSlot);
        } else if (position == Prefs.YANDEX_REACTIONS_POSITION_BOTTOM) {
            setRowHidden(TrackOverlayManager.reactionTopRow);
            attachToTopOrBottom(c, p, TrackOverlayManager.reactionBottomRow, panelWidth, true);
            setSideSlotHidden(TrackOverlayManager.reactionLeftSlot);
            setSideSlotHidden(TrackOverlayManager.reactionRightSlot);
        } else {
            setRowHidden(TrackOverlayManager.reactionTopRow);
            setRowHidden(TrackOverlayManager.reactionBottomRow);
            attachToSides(c, p, totalWidth, enabled);
        }
    }

    static void applyDimMirror(Context c, float alpha) {
        dimMirrorAlpha = Math.max(0f, Math.min(1f, alpha));
        applyCurrentReactionAlpha(c);
    }

    static void resetDimMirror() {
        dimMirrorAlpha = 1f;
    }

    private static boolean shouldShow(Prefs p) {
        return p.featureYandexReactions()
                && TrackOverlayManager.lastTrackSnapshot != null
                && YANDEX_MUSIC_PACKAGE.equals(TrackOverlayManager.clean(TrackOverlayManager.lastTrackSnapshot.sourcePackage));
    }

    private static boolean shouldReserveSides(Prefs p) {
        return p.featureYandexReactions()
                && p.yandexReactionsPosition() == Prefs.YANDEX_REACTIONS_POSITION_SIDES
                && TrackOverlayManager.lastTrackSnapshot != null
                && YANDEX_MUSIC_PACKAGE.equals(TrackOverlayManager.clean(TrackOverlayManager.lastTrackSnapshot.sourcePackage));
    }

    private static void attachToTopOrBottom(Context c, Prefs p, LinearLayout row, int panelWidth, boolean addTopMargin) {
        if (row == null) return;
        detachAll();
        row.removeAllViews();

        int iconSize = iconSizePx(c, p);
        int minGap = Ui.dp(c, 10);
        int baseInset = Ui.dp(c, 4);
        int available = Math.max(0, panelWidth - iconSize * 2);
        int maxInset = Math.max(baseInset, (available - minGap) / 2);
        int dynamicInset = baseInset + Math.round((maxInset - baseInset) * (p.yandexReactionsSpacing() / 100f));
        int gap = Math.max(minGap, panelWidth - dynamicInset * 2 - iconSize * 2);
        int offset = verticalOffsetPx(c, p);

        LinearLayout.LayoutParams rowLp = (LinearLayout.LayoutParams) row.getLayoutParams();
        if (rowLp == null) rowLp = new LinearLayout.LayoutParams(-2, -2);
        rowLp.width = Math.max(0, panelWidth);
        rowLp.height = -2;
        rowLp.topMargin = addTopMargin ? offset : 0;
        rowLp.bottomMargin = addTopMargin ? 0 : offset;
        row.setLayoutParams(rowLp);
        row.setPadding(dynamicInset, 0, dynamicInset, 0);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setVisibility(LinearLayout.VISIBLE);
        row.setAlpha(1f);

        row.addView(TrackOverlayManager.yandexLikeView, new LinearLayout.LayoutParams(iconSize, iconSize));
        View spacer = new View(c);
        row.addView(spacer, new LinearLayout.LayoutParams(gap, 1));
        row.addView(TrackOverlayManager.yandexDislikeView, new LinearLayout.LayoutParams(iconSize, iconSize));
    }

    private static void attachToSides(Context c, Prefs p, int totalWidth, boolean enabled) {
        detachAll();
        int iconSize = iconSizePx(c, p);
        int outerGap = Ui.dp(c, 3);
        int innerGap = sideInnerGapPx(c, p);
        int slotSlack = Ui.dp(c, 8);
        int slotWidth = iconSize + outerGap + innerGap + slotSlack;

        applySideSlot(TrackOverlayManager.reactionLeftSlot, slotWidth, outerGap, innerGap, slotSlack, true);
        applySideSlot(TrackOverlayManager.reactionRightSlot, slotWidth, outerGap, innerGap, slotSlack, false);

        if (enabled) {
            TrackOverlayManager.reactionLeftSlot.addView(TrackOverlayManager.yandexLikeView, new LinearLayout.LayoutParams(iconSize, iconSize));
            TrackOverlayManager.reactionRightSlot.addView(TrackOverlayManager.yandexDislikeView, new LinearLayout.LayoutParams(iconSize, iconSize));
        }

        if (TrackOverlayManager.reactionMiddleRow != null) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) TrackOverlayManager.reactionMiddleRow.getLayoutParams();
            if (lp == null) lp = new LinearLayout.LayoutParams(-2, -2);
            lp.width = Math.max(0, totalWidth);
            TrackOverlayManager.reactionMiddleRow.setLayoutParams(lp);
        }
    }

    private static void applySideSlot(LinearLayout slot, int width, int outerGap, int innerGap, int slotSlack, boolean left) {
        if (slot == null) return;
        slot.removeAllViews();
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) slot.getLayoutParams();
        if (lp == null) lp = new LinearLayout.LayoutParams(0, -2);
        lp.width = width;
        lp.height = -2;
        lp.weight = 0f;
        slot.setLayoutParams(lp);
        slot.setPadding(left ? (outerGap + slotSlack) : innerGap, 0, left ? innerGap : (outerGap + slotSlack), 0);
        slot.setGravity(Gravity.CENTER);
        slot.setVisibility(LinearLayout.VISIBLE);
        slot.setAlpha(1f);
    }

    private static void setRowHidden(LinearLayout row) {
        if (row == null) return;
        row.removeAllViews();
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) row.getLayoutParams();
        if (lp == null) lp = new LinearLayout.LayoutParams(0, 0);
        lp.width = 0;
        lp.height = 0;
        lp.topMargin = 0;
        row.setLayoutParams(lp);
        row.setPadding(0, 0, 0, 0);
        row.setAlpha(0f);
        row.setVisibility(LinearLayout.GONE);
    }

    private static void setSideSlotHidden(LinearLayout slot) {
        if (slot == null) return;
        slot.removeAllViews();
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) slot.getLayoutParams();
        if (lp == null) lp = new LinearLayout.LayoutParams(0, -2);
        lp.width = 0;
        lp.height = -2;
        lp.weight = 0f;
        slot.setLayoutParams(lp);
        slot.setPadding(0, 0, 0, 0);
        slot.setAlpha(0f);
        slot.setVisibility(LinearLayout.GONE);
    }

    private static void detachAll() {
        TrackOverlayManager.detachFromParent(TrackOverlayManager.yandexLikeView);
        TrackOverlayManager.detachFromParent(TrackOverlayManager.yandexDislikeView);
    }

    private static int iconSizePx(Context c, Prefs p) {
        return Ui.dp(c, p.yandexReactionsIconSize());
    }

    private static int verticalOffsetPx(Context c, Prefs p) {
        return Ui.dp(c, p.yandexReactionsOffset());
    }

    private static int sideInnerGapPx(Context c, Prefs p) {
        return Ui.dp(c, 4 + p.yandexReactionsOffset());
    }

    static void applySoftHiddenState() {
        if (TrackOverlayManager.reactionTopRow != null) TrackOverlayManager.reactionTopRow.setAlpha(0f);
        if (TrackOverlayManager.reactionBottomRow != null) TrackOverlayManager.reactionBottomRow.setAlpha(0f);
        if (TrackOverlayManager.reactionLeftSlot != null) TrackOverlayManager.reactionLeftSlot.setAlpha(0f);
        if (TrackOverlayManager.reactionRightSlot != null) TrackOverlayManager.reactionRightSlot.setAlpha(0f);
        if (TrackOverlayManager.yandexLikeView != null) TrackOverlayManager.yandexLikeView.setAlpha(0f);
        if (TrackOverlayManager.yandexDislikeView != null) TrackOverlayManager.yandexDislikeView.setAlpha(0f);
    }

    private static void applyImageState(Prefs p, ImageView view, int iconSize, boolean dislike, boolean enabled, boolean actionsAvailable, boolean selected) {
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) view.getLayoutParams();
        if (lp == null) lp = new LinearLayout.LayoutParams(iconSize, iconSize);
        lp.width = iconSize;
        lp.height = iconSize;
        view.setLayoutParams(lp);
        view.setVisibility(enabled ? ImageView.VISIBLE : ImageView.GONE);
        view.setEnabled(enabled && actionsAvailable);
        view.clearColorFilter();
        int baseColor = p.yandexReactionsColor();
        if (!dislike && selected && p.yandexReactionsLikeStyle() == Prefs.YANDEX_REACTIONS_LIKE_STYLE_FILLED) {
            view.setImageResource(R.drawable.ic_yandex_like_filled);
        } else if (!dislike) {
            view.setImageResource(R.drawable.ic_yandex_like);
        } else {
            view.setImageResource(R.drawable.ic_yandex_dislike);
        }
        view.setColorFilter(selected && !dislike ? 0xFFFF5A5F : baseColor, PorterDuff.Mode.SRC_IN);
        float baseAlpha = enabled ? (actionsAvailable ? (selected && !dislike ? 1f : 0.96f) : 0.35f) : 0f;
        view.setAlpha(baseAlpha * dimMirrorAlpha);
        view.setScaleX(selected && !dislike ? 1.1f : 1f);
        view.setScaleY(selected && !dislike ? 1.1f : 1f);
    }

    private static void applyCurrentReactionAlpha(Context c) {
        Context app = c != null ? c.getApplicationContext() : TrackOverlayManager.lastAppContext;
        if (app == null || TrackOverlayManager.yandexLikeView == null || TrackOverlayManager.yandexDislikeView == null) return;
        Prefs p = new Prefs(app);
        boolean enabled = shouldShow(p);
        boolean actionsAvailable = TrackOverlayManager.isTestModeActive()
                || MusicNotificationListenerService.hasYandexMusicReactionActions();
        int iconSize = iconSizePx(app, p);
        applyImageState(p, TrackOverlayManager.yandexLikeView, iconSize, false, enabled, actionsAvailable, MusicNotificationListenerService.isYandexMusicLikeSelected(TrackOverlayManager.lastTrackSnapshot));
        applyImageState(p, TrackOverlayManager.yandexDislikeView, iconSize, true, enabled, actionsAvailable, MusicNotificationListenerService.isYandexMusicDislikeSelected(TrackOverlayManager.lastTrackSnapshot));
    }
}
