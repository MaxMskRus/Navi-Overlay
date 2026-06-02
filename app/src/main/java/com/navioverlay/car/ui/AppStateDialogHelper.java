package com.navioverlay.car.ui;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.navioverlay.car.core.OverlayFonts;
import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Ui;
import com.navioverlay.car.engine.AppStateDetector;
import com.navioverlay.car.engine.MusicStateDetector;
import com.navioverlay.car.engine.TrackSnapshot;
import com.navioverlay.car.overlay.TrackOverlayManager;
import com.navioverlay.car.services.ForegroundDetector;
import com.navioverlay.car.services.ForegroundState;
import com.navioverlay.car.services.NavigatorAccessibilityService;

final class AppStateDialogHelper {
    private AppStateDialogHelper() {}

    static void show(MainActivity activity) {
        final Dialog dialog = activity.fullDialog();
        LinearLayout outer = activity.dialogRoot();
        dialog.setContentView(outer);

        outer.addView(activity.tv(activity.tr("Состояние приложения", "Application status"), 24, MainActivity.TEXT, Typeface.BOLD, Gravity.CENTER), activity.matchWrap());
        outer.addView(activity.tv(activity.tr("Подробные статусы и текущие настройки приложения.", "Detailed runtime statuses and current app settings."), 14, MainActivity.MUTED, Typeface.NORMAL, Gravity.CENTER), activity.matchWrap());
        activity.space(outer, 12);

        ScrollView sv = new ScrollView(activity);
        UiStyleHelper.styleScrollView(sv);
        sv.setFillViewport(false);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(box, 0, 0, 0, 18);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        Prefs prefs = activity.prefs();
        TrackSnapshot track;
        try {
            track = new MusicStateDetector(activity).read();
        } catch (Throwable t) {
            track = TrackSnapshot.empty();
        }
        AppStateDetector.Result appState;
        try {
            appState = new AppStateDetector(activity).read(track);
        } catch (Throwable t) {
            appState = null;
        }

        String usageCurrent = ForegroundDetector.currentByUsage(activity);
        String accessibilityCurrent = ForegroundState.get();
        boolean musicPlaying = AppRuntimeStatusHelper.isMusicPlayingForStatus(prefs, track);
        boolean musicRunning = AppRuntimeStatusHelper.isMusicRunningForStatus(activity, prefs, track, accessibilityCurrent, usageCurrent);
        String lastNavPkg = AppRuntimeStatusHelper.lastSeenNavigatorPackage(prefs, appState);
        String lastPlayerPkg = AppRuntimeStatusHelper.lastSeenPlayerPackage(prefs, track, accessibilityCurrent, usageCurrent);

        box.addView(sectionHeader(activity, activity.tr("Текущие статусы", "Current statuses")), activity.matchWrap());
        box.addView(infoRow(activity, activity.tr("Окно поверх приложений", "Draw over apps"), TrackOverlayManager.canDraw(activity) ? activity.tr("Разрешено", "Allowed") : activity.tr("Не разрешено", "Not allowed"), TrackOverlayManager.canDraw(activity) ? MainActivity.GREEN : 0xFFFF4D4D), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Доступ к уведомлениям", "Notification access"), activity.notificationAccessEnabled(activity) ? activity.tr("Включен", "Enabled") : activity.tr("Выключен", "Disabled"), activity.notificationAccessEnabled(activity) ? MainActivity.GREEN : 0xFFFF4D4D), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Уведомления приложения", "App notifications"), activity.hasPostNotificationsPermission() ? activity.tr("Разрешены", "Allowed") : activity.tr("Не разрешены", "Not allowed"), activity.hasPostNotificationsPermission() ? MainActivity.GREEN : MainActivity.WARN), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Спец. возможности", "Accessibility"), ForegroundDetector.isAccessibilityEnabled(activity) ? activity.tr("Включены", "Enabled") : activity.tr("Выключены", "Disabled"), ForegroundDetector.isAccessibilityEnabled(activity) ? MainActivity.GREEN : 0xFFFF4D4D), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("История использования", "Usage access"), ForegroundDetector.hasUsageAccess(activity) ? activity.tr("Разрешена", "Allowed") : activity.tr("Не разрешена", "Not allowed"), ForegroundDetector.hasUsageAccess(activity) ? MainActivity.GREEN : MainActivity.WARN), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Служба спец. возможностей", "Accessibility service"), NavigatorAccessibilityService.isServiceConnected() ? activity.tr("Подключена", "Connected") : activity.tr("Нет связи", "No connection"), NavigatorAccessibilityService.isServiceConnected() ? MainActivity.GREEN : 0xFFFF4D4D), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Последний навигатор", "Last navigator"), appLabelOrFallback(activity, lastNavPkg, activity.tr("Нет данных", "No data")), lastNavPkg.isEmpty() ? 0xFFFF4D4D : MainActivity.TEXT), activity.smallGapLp());
        String persistedTrackPkg = prefs.lastSeenTrackPackage();
        if (lastPlayerPkg.isEmpty()) lastPlayerPkg = persistedTrackPkg;
        box.addView(infoRow(activity, activity.tr("Последний плеер", "Last player"), appLabelOrFallback(activity, lastPlayerPkg, activity.tr("Нет данных", "No data")), lastPlayerPkg.isEmpty() ? 0xFFFF4D4D : MainActivity.TEXT), activity.smallGapLp());
        String musicText = musicPlaying ? activity.tr("Да", "Yes") : (musicRunning ? activity.tr("Нет, но плеер открыт", "No, but player is open") : activity.tr("Нет", "No"));
        box.addView(infoRow(activity, activity.tr("Музыка сейчас играет", "Music playing now"), musicText, musicPlaying ? MainActivity.GREEN : (musicRunning ? MainActivity.WARN : 0xFFFF4D4D)), activity.smallGapLp());

        String lastTrackText;
        int lastTrackColor;
        if (track != null && track.hasText()) {
            lastTrackText = track.artist.isEmpty() ? track.title : track.artist + " - " + track.title;
            lastTrackColor = MainActivity.TEXT;
        } else if (!prefs.lastSeenTrackTitle().isEmpty() || !prefs.lastSeenTrackArtist().isEmpty()) {
            lastTrackText = prefs.lastSeenTrackArtist().isEmpty() ? prefs.lastSeenTrackTitle() : prefs.lastSeenTrackArtist() + " - " + prefs.lastSeenTrackTitle();
            lastTrackColor = MainActivity.TEXT;
        } else {
            lastTrackText = activity.tr("Нет данных", "No data");
            lastTrackColor = 0xFFFF4D4D;
        }
        box.addView(infoRow(activity, activity.tr("Последний трек", "Last track"), lastTrackText, lastTrackColor), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Последнее системное окно", "Last system window"), currentSystemWindowLabel(activity, appState, prefs), currentSystemWindowColor(appState, prefs)), activity.smallGapLp());
        long lastDataAgeMs = track != null && track.hasText() ? System.currentTimeMillis() - track.readAt : (prefs.lastSeenTrackAt() > 0L ? System.currentTimeMillis() - prefs.lastSeenTrackAt() : Long.MAX_VALUE);
        box.addView(infoRow(activity, activity.tr("Последнее обновление данных", "Last data update"), formatAgeStatus(activity, lastDataAgeMs, activity.tr("Нет данных", "No data")), ageColor(lastDataAgeMs, 5_000L, 20_000L)), activity.smallGapLp());

        box.addView(sectionHeader(activity, activity.tr("Текущие настройки", "Current settings")), activity.matchWrap());
        box.addView(infoRow(activity, activity.tr("Размер текста", "Text size"), String.valueOf(prefs.textSize()), MainActivity.TEXT), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Шрифт", "Font"), OverlayFonts.nameAt(prefs.textFont()), MainActivity.TEXT), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Выравнивание текста", "Text alignment"), prefs.textAlign() == Prefs.TEXT_ALIGN_LEFT ? activity.tr("Слева", "Left") : activity.tr("По центру", "Center"), MainActivity.TEXT), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Контур текста", "Text outline"), onOff(activity, prefs.textOutlineEnabled()), prefs.textOutlineEnabled() ? MainActivity.GREEN : MainActivity.MUTED_2), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Толщина контура", "Outline thickness"), String.valueOf(prefs.textOutlineWidth()), MainActivity.TEXT), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Прозрачность окна", "Window transparency"), prefs.windowAlpha() + "%", MainActivity.TEXT), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Время показа", "Display time"), prefs.displayWhilePlaying() ? activity.tr("Постоянно", "Continuous") : (prefs.displayMs() / 1000) + " " + activity.tr("сек", "sec"), MainActivity.TEXT), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Положение окна", "Window position"), positionName(activity, prefs.selectedPosition()), MainActivity.TEXT), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Пресет дизайна", "Design preset"), String.valueOf(prefs.designPreset()), MainActivity.TEXT), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Режим совместимости", "Compatibility mode"), activity.compatibilityModeLabel(), MainActivity.TEXT), activity.smallGapLp());
        box.addView(colorInfoRow(activity, activity.tr("Цвет окна", "Window color"), prefs.bgColor()), activity.smallGapLp());
        box.addView(colorInfoRow(activity, activity.tr("Цвет рамки окна", "Window border color"), prefs.borderColor()), activity.smallGapLp());
        box.addView(colorInfoRow(activity, activity.tr("Цвет рамок кнопок", "Control border color"), prefs.controlsBorderColor()), activity.smallGapLp());
        box.addView(colorInfoRow(activity, activity.tr("Цвет исполнителя", "Artist color"), prefs.artistColor()), activity.smallGapLp());
        box.addView(colorInfoRow(activity, activity.tr("Цвет названия песни", "Track title color"), prefs.titleColor()), activity.smallGapLp());
        box.addView(colorInfoRow(activity, activity.tr("Цвет контура текста", "Text outline color"), prefs.textOutlineColor()), activity.smallGapLp());
        box.addView(colorInfoRow(activity, activity.tr("Цвет полосы перемотки", "Seek bar color"), prefs.seekBarColor()), activity.smallGapLp());
        box.addView(colorInfoRow(activity, activity.tr("Цвет ползунка перемотки", "Seek thumb color"), prefs.seekThumbColor()), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Кнопки управления музыкой", "Music control buttons"), onOff(activity, prefs.featureControls()), prefs.featureControls() ? MainActivity.GREEN : MainActivity.MUTED_2), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Обложка", "Album art"), onOff(activity, prefs.featureAlbumArt()), prefs.featureAlbumArt() ? MainActivity.GREEN : MainActivity.MUTED_2), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Магнит окна", "Snap"), onOff(activity, prefs.featureSnap()), prefs.featureSnap() ? MainActivity.GREEN : MainActivity.MUTED_2), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Приглушение при громкости", "Volume dim"), onOff(activity, prefs.featureVolumeDim()), prefs.featureVolumeDim() ? MainActivity.GREEN : MainActivity.MUTED_2), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Приглушение при антирадаре", "Radar app dim"), onOff(activity, prefs.featureRadarDim()), prefs.featureRadarDim() ? MainActivity.GREEN : MainActivity.MUTED_2), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Показывать без навигатора", "Floating mode"), onOff(activity, prefs.featureFloating()), prefs.featureFloating() ? MainActivity.GREEN : MainActivity.MUTED_2), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Фиксированный размер окна", "Fixed window size"), onOff(activity, prefs.featureFixedWindow()), prefs.featureFixedWindow() ? MainActivity.GREEN : MainActivity.MUTED_2), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Мягкое восстановление", "Soft recovery"), onOff(activity, prefs.featureSoftRecoverySystemWindows()), prefs.featureSoftRecoverySystemWindows() ? MainActivity.GREEN : MainActivity.MUTED_2), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Полоса перемотки", "Seek bar"), onOff(activity, prefs.featureSeekBar()), prefs.featureSeekBar() ? MainActivity.GREEN : MainActivity.MUTED_2), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Поведение при паузе", "Pause behavior"), pauseBehaviorName(activity, prefs.pauseBehavior()), MainActivity.TEXT), activity.smallGapLp());
        box.addView(infoRow(activity, activity.tr("Поведение при заднем ходе", "Reverse camera behavior"), reverseBehaviorName(activity, prefs.reverseBehavior()), MainActivity.TEXT), activity.smallGapLp());

        outer.addView(activity.secondaryButton(activity.tr("Готово", "Done"), v -> dialog.dismiss()), activity.btnLp());
        dialog.show();
        activity.fitDialog(dialog, true);
    }

    static TextView sectionHeader(MainActivity activity, String text) {
        TextView t = activity.tv(text, 18, MainActivity.TEXT, Typeface.BOLD, Gravity.CENTER);
        LinearLayout.LayoutParams lp = activity.matchWrap();
        lp.setMargins(0, Ui.dp(activity, 8), 0, Ui.dp(activity, 4));
        t.setLayoutParams(lp);
        return t;
    }

    static View infoRow(MainActivity activity, String label, String value, int valueColor) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackground(UiStyleHelper.rowBg(activity, 16));
        Ui.pad(row, 14, 12, 14, 12);
        TextView l = activity.tv(label, 14, MainActivity.MUTED, Typeface.NORMAL, Gravity.CENTER);
        TextView v = activity.tv(value, 16, valueColor, Typeface.BOLD, Gravity.CENTER);
        v.setLineSpacing(Ui.dp(activity, 2), 1.0f);
        row.addView(l, activity.matchWrap());
        row.addView(v, activity.matchWrap());
        return row;
    }

    static View colorInfoRow(MainActivity activity, String label, int color) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackground(UiStyleHelper.rowBg(activity, 16));
        Ui.pad(row, 14, 12, 14, 12);
        TextView l = activity.tv(label, 14, MainActivity.MUTED, Typeface.NORMAL, Gravity.CENTER);
        row.addView(l, activity.matchWrap());
        View swatch = new View(activity);
        GradientDrawable drawable = Ui.stroke(color, 1, 0x55FFFFFF, 8, activity);
        swatch.setBackground(drawable);
        LinearLayout.LayoutParams swatchLp = new LinearLayout.LayoutParams(Ui.dp(activity, 96), Ui.dp(activity, 18));
        swatchLp.gravity = Gravity.CENTER_HORIZONTAL;
        swatchLp.topMargin = Ui.dp(activity, 6);
        row.addView(swatch, swatchLp);
        return row;
    }

    static String appLabelOrFallback(MainActivity activity, String pkg, String emptyText) {
        if (pkg == null || pkg.isEmpty()) return emptyText;
        try {
            android.content.pm.ApplicationInfo info = activity.getPackageManager().getApplicationInfo(pkg, 0);
            CharSequence label = activity.getPackageManager().getApplicationLabel(info);
            String text = label == null ? "" : label.toString().trim();
            return text.isEmpty() ? pkg : text;
        } catch (Throwable ignored) {
            return pkg;
        }
    }

    static String formatAgeStatus(MainActivity activity, long ageMs, String emptyText) {
        if (ageMs == Long.MAX_VALUE || ageMs < 0L) return emptyText;
        long sec = Math.max(0L, ageMs / 1000L);
        if (sec < 1L) return activity.tr("Только что", "Just now");
        if (sec < 60L) return sec + " " + activity.tr("сек назад", "sec ago");
        long minutes = sec / 60L;
        if (minutes < 60L) return minutes + " " + minuteWord(activity, minutes) + " " + activity.tr("назад", "ago");
        long hours = minutes / 60L;
        long remainMinutes = minutes % 60L;
        if (remainMinutes <= 0L) return hours + " " + hourWord(activity, hours) + " " + activity.tr("назад", "ago");
        return hours + " " + hourWord(activity, hours) + " " + remainMinutes + " " + minuteWord(activity, remainMinutes) + " " + activity.tr("назад", "ago");
    }

    static int ageColor(long ageMs, long freshMs, long warnMs) {
        if (ageMs == Long.MAX_VALUE || ageMs < 0L) return 0xFFFF4D4D;
        if (ageMs <= freshMs) return MainActivity.GREEN;
        if (ageMs <= warnMs) return MainActivity.WARN;
        return 0xFFFF4D4D;
    }

    static String onOff(MainActivity activity, boolean value) {
        return value ? activity.tr("Включено", "Enabled") : activity.tr("Выключено", "Disabled");
    }

    static String minuteWord(MainActivity activity, long value) {
        if (!activity.prefs().englishUi()) {
            long mod10 = value % 10L;
            long mod100 = value % 100L;
            if (mod10 == 1L && mod100 != 11L) return "минута";
            if (mod10 >= 2L && mod10 <= 4L && (mod100 < 12L || mod100 > 14L)) return "минуты";
            return "минут";
        }
        return value == 1L ? "minute" : "minutes";
    }

    static String hourWord(MainActivity activity, long value) {
        if (!activity.prefs().englishUi()) {
            long mod10 = value % 10L;
            long mod100 = value % 100L;
            if (mod10 == 1L && mod100 != 11L) return "час";
            if (mod10 >= 2L && mod10 <= 4L && (mod100 < 12L || mod100 > 14L)) return "часа";
            return "часов";
        }
        return value == 1L ? "hour" : "hours";
    }

    static String pauseBehaviorName(MainActivity activity, int value) {
        if (value == Prefs.PAUSE_BEHAVIOR_HIDE) return activity.tr("Скрывать окно", "Hide the window");
        if (value == Prefs.PAUSE_BEHAVIOR_SHORT) return activity.tr("Ненадолго оставить и скрыть", "Keep briefly, then hide");
        return activity.tr("Оставлять окно", "Keep the window");
    }

    static String reverseBehaviorName(MainActivity activity, int value) {
        if (value == Prefs.REVERSE_BEHAVIOR_UNTIL_NAVIGATOR) return activity.tr("До возврата навигатора", "Until navigation returns");
        if (value == Prefs.REVERSE_BEHAVIOR_30S) return activity.tr("Скрывать 30 секунд", "Hide for 30 seconds");
        if (value == Prefs.REVERSE_BEHAVIOR_UNTIL_NAVIGATOR_OR_TRACK) return activity.tr("До навигатора или нового трека", "Until navigation or a new track");
        if (value == Prefs.REVERSE_BEHAVIOR_UNTIL_STABLE_SCREEN) return activity.tr("До обычного экрана", "Until a regular screen appears");
        if (value == Prefs.REVERSE_BEHAVIOR_INVISIBLE_UNTIL_EXIT) return activity.tr("Делать окно невидимым", "Make the window invisible");
        return activity.tr("Стандартная логика", "Default logic");
    }

    static String positionName(MainActivity activity, int value) {
        switch (value) {
            case 0: return activity.tr("Верх слева", "Top left");
            case 1: return activity.tr("Верх по центру", "Top center");
            case 2: return activity.tr("Верх справа", "Top right");
            case 3: return activity.tr("Между верхом и центром слева", "Upper middle left");
            case 4: return activity.tr("Между верхом и центром по центру", "Upper middle center");
            case 5: return activity.tr("Между верхом и центром справа", "Upper middle right");
            case 6: return activity.tr("По центру слева", "Middle left");
            case 7: return activity.tr("Центр", "Center");
            case 8: return activity.tr("По центру справа", "Middle right");
            case 9: return activity.tr("Между центром и низом слева", "Lower middle left");
            case 10: return activity.tr("Между центром и низом по центру", "Lower middle center");
            case 11: return activity.tr("Между центром и низом справа", "Lower middle right");
            case 12: return activity.tr("Низ слева", "Bottom left");
            case 13: return activity.tr("Низ по центру", "Bottom center");
            case 14: return activity.tr("Низ справа", "Bottom right");
            default: return String.valueOf(value);
        }
    }

    static String currentSystemWindowLabel(MainActivity activity, AppStateDetector.Result appState, Prefs prefs) {
        if (appState != null && appState.reverseCameraActive) return activity.tr("Задний ход", "Reverse camera");
        if (appState != null && appState.volumeUiActive) return activity.tr("Окно громкости", "Volume window");
        if (appState != null && appState.radarUiActive) return activity.tr("Окно антирадара", "Radar app window");
        if (appState != null && appState.transientOverlay) return activity.tr("Временное внешнее окно", "Transient external window");
        String persisted = prefs.lastSystemWindowType();
        if ("reverse".equals(persisted)) return activity.tr("Задний ход", "Reverse camera");
        if ("volume".equals(persisted)) return activity.tr("Окно громкости", "Volume window");
        if ("radar".equals(persisted)) return activity.tr("Окно антирадара", "Radar app window");
        if ("conflict".equals(persisted)) return activity.tr("Приоритетное приложение", "Priority app");
        if ("persist_app".equals(persisted)) return activity.tr("Разрешённое внешнее приложение", "Allowed external app");
        if ("transient".equals(persisted)) return activity.tr("Временное внешнее окно", "Transient external window");
        return activity.tr("Нет", "None");
    }

    static int currentSystemWindowColor(AppStateDetector.Result appState, Prefs prefs) {
        if (appState != null && (appState.reverseCameraActive || appState.volumeUiActive || appState.radarUiActive || appState.transientOverlay)) return MainActivity.WARN;
        long at = prefs.lastSystemWindowAt();
        if (at <= 0L) return MainActivity.GREEN;
        long ageMs = System.currentTimeMillis() - at;
        return ageColor(ageMs, 15_000L, 120_000L);
    }
}
