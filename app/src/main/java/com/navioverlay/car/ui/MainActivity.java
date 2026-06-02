package com.navioverlay.car.ui;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Ui;
import com.navioverlay.car.engine.AppStateDetector;
import com.navioverlay.car.engine.MusicStateDetector;
import com.navioverlay.car.engine.TrackSnapshot;
import com.navioverlay.car.overlay.TrackOverlayManager;
import com.navioverlay.car.services.ForegroundDetector;
import com.navioverlay.car.services.ForegroundState;
import com.navioverlay.car.services.MonitorService;
import com.navioverlay.car.services.NavigatorAccessibilityService;

import java.util.Locale;

public class MainActivity extends Activity {
    static final int BG = 0xFF030712;
    static final int BG_2 = 0xFF071021;
    static final int CARD = 0xFF101827;
    static final int CARD_TOP = 0xFF18233A;
    static final int CARD_2 = 0xFF1A2538;
    static final int FIELD = 0xFF0B1220;
    static final int STROKE = 0x4460708A;
    static final int STROKE_SOFT = 0x223E4C61;
    static final int TEXT = 0xFFFFFFFF;
    static final int MUTED = 0xFFC4CBD7;
    static final int MUTED_2 = 0xFF8EA0B8;
    static final int GREEN = 0xFF22C55E;
    static final int WARN = 0xFFFFB020;

    private Prefs prefs;
    private LinearLayout root;
    private TextView statusView;
    private Switch enableSwitch;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        requestPostNotificationsRuntimeOnly();
        buildUi();
        refreshStatus();
        if (prefs.enabled()) MonitorService.start(this);
    }

    @Override protected void onResume() {
        super.onResume();
        if (prefs.enabled()) MonitorService.poke(this);
        refreshStatus();
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (root != null) root.requestLayout();
        refreshStatus();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        UiStyleHelper.styleScrollView(scroll);
        scroll.setFillViewport(false);
        scroll.setBackground(appBackground());

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(root, 20, 24, 20, 30);
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        setContentView(scroll);

        TextView title = tv("Navi Overlay", 36, TEXT, Typeface.BOLD, Gravity.CENTER);
        title.setLetterSpacing(0.01f);
        root.addView(title, matchWrap());
        TextView subtitle = tv(tr("Музыка поверх навигатора — аккуратно и без отвлечения", "Music over navigation — clean and distraction-free"), 15, MUTED, Typeface.NORMAL, Gravity.CENTER);
        subtitle.setLineSpacing(Ui.dp(this, 2), 1.0f);
        root.addView(subtitle, matchWrap());
        space(root, 18);

        addStatusCard();
        addAppsCard();
        addSettingsCard();
        addPermissionsCard();
        addDiagnosticsCard();
        addSupportCard();
    }

    private void addStatusCard() {
        LinearLayout c = card(tr("Состояние", "Status"), tr("Короткая сводка по движку, разрешениям и активным приложениям.", "A short summary of the engine, permissions and active apps."));
        statusView = tv("", 16, TEXT, Typeface.BOLD, Gravity.START);
        statusView.setGravity(Gravity.CENTER);
        statusView.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        statusView.setLineSpacing(Ui.dp(this, 4), 1.0f);
        statusView.setBackground(UiStyleHelper.insetStatusBg(this, 20));
        Ui.pad(statusView, 16, 24, 16, 24);
        statusView.setMinHeight(Ui.dp(this, 132));
        c.addView(statusView, smallGapLp());
        enableSwitch = switchRow(c, tr("Включить приложение", "Enable app"), prefs.enabled(), on -> {
            prefs.setEnabled(on);
            if (on) MonitorService.start(this); else { MonitorService.stop(this); TrackOverlayManager.hideNowForce(); }
            refreshStatus();
        });
        Button appStateButton = previewButton(tr("Подробнее", "Details"), v -> showAppStateDialog());
        appStateButton.setTextSize(14);
        appStateButton.setMinHeight(0);
        appStateButton.setMinimumHeight(0);
        LinearLayout.LayoutParams appStateLp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 44));
        appStateLp.setMargins(0, Ui.dp(this, 10), 0, 0);
        c.addView(appStateButton, appStateLp);
    }

    private void addAppsCard() {
        LinearLayout c = card(tr("Приложения", "Apps"), tr("Выбор навигаторов и плееров вынесен в отдельные аккуратные списки.", "Choose navigation apps and music players in separate lists."));
        c.addView(menuButton(tr("Приложения навигации", "Navigation apps"), tr("Где показывать окно", "Where the window may appear"), v -> AppSelectionDialogHelper.show(this, prefs, AppSelectionDialogHelper.MODE_TRIGGERS)), smallGapLp());
        c.addView(menuButton(tr("Аудио приложения", "Audio apps"), tr("Откуда брать название трека", "Where track data comes from"), v -> AppSelectionDialogHelper.show(this, prefs, AppSelectionDialogHelper.MODE_PLAYERS)), smallGapLp());
        c.addView(menuButton(
                tr("Приложения с приоритетным окном", "Priority overlay apps"),
                tr("Антирадар и другие приложения, чьи собственные окна должны временно иметь приоритет", "Radar and similar apps whose own windows should temporarily take priority"),
                v -> AppSelectionDialogHelper.show(this, prefs, AppSelectionDialogHelper.MODE_CONFLICTS)), smallGapLp());
        c.addView(menuButton(
                tr("Приложения, при которых окно не скрывается", "Apps that do not hide the overlay"),
                tr("Если у этих приложений появляется своё окно, overlay удерживается и не скрывается", "If these apps show their own window, the overlay is kept visible instead of hiding"),
                v -> AppSelectionDialogHelper.show(this, prefs, AppSelectionDialogHelper.MODE_PERSIST_OVERLAY)), smallGapLp());
    }

    private void addSettingsCard() {
        LinearLayout c = card(tr("Настройки", "Settings"), tr("Все настройки окна, текста, цветов и дополнительных функций собраны в одном месте.", "All window, text, color and extra feature settings are collected in one place."));
        c.addView(menuButton(tr("Настройки текста", "Text settings"), tr("Размер текста, шрифт и жирный шрифт", "Text size, font and bold text"), v -> MainSettingsDialogsHelper.showTextSettingsDialog(this)), smallGapLp());
        c.addView(menuButton(tr("Настройки окна", "Window settings"), tr("Прозрачность, форма, отступы, время и положение", "Transparency, shape, offsets, time and position"), v -> MainSettingsDialogsHelper.showWindowSettingsDialog(this)), smallGapLp());
        c.addView(menuButton(tr("Настройки цвета", "Color settings"), tr("Цвет окна, рамки, кнопок и текста", "Window, border, control and text colors"), v -> MainSettingsDialogsHelper.showColorSettingsDialog(this)), smallGapLp());
        c.addView(menuButton(tr("Дополнительные функции", "Extra features"), tr("Управление музыкой, обложка, fixed mode и прочее", "Music controls, album art, fixed mode and more"), v -> MainSettingsDialogsHelper.showAdditionalFeaturesDialog(this)), smallGapLp());
        c.addView(menuButton(tr("Режим совместимости", "Compatibility mode"), tr("Авто, стандартный Android, Topway или Xiaomi / MIUI", "Auto, standard Android, Topway or Xiaomi / MIUI"), v -> SettingsChoiceDialogsHelper.showCompatibilityModeDialog(this)), smallGapLp());
    }

    private void addPermissionsCard() {
        LinearLayout c = card(tr("Разрешения", "Permissions"), tr("Выдай все разрешения один раз, чтобы движок работал стабильно.", "Grant permissions once so the engine works reliably."));
        c.addView(menuButton(tr("Поверх окон", "Draw over apps"), tr("Разрешить показ окна над навигатором", "Allow the window above navigation apps"), v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())))), smallGapLp());
        c.addView(menuButton(tr("Доступ к уведомлениям", "Notification access"), tr("Нужен для MediaSession и уведомлений плееров", "Needed for MediaSession and player notifications"), v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))), smallGapLp());
        c.addView(menuButton(tr("Уведомления приложения", "App notifications"), tr("Нужно только на Android 13+", "Needed only on Android 13+"), v -> openPostNotificationsFlow()), smallGapLp());
        c.addView(menuButton(tr("Специальные возможности", "Accessibility"), tr("Определяет, открыт ли навигатор на экране", "Detects whether navigation is on screen"), v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))), smallGapLp());
        c.addView(menuButton(tr("История использования", "Usage access"), tr("Запасной способ определения активного приложения", "Fallback way to detect the active app"), v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))), smallGapLp());
    }

    private void addDiagnosticsCard() {
        LinearLayout c = card(tr("Диагностика", "Diagnostics"), tr("Короткая проверка, если окно не появляется.", "Quick checks if the window does not appear."));
        c.addView(menuButton(tr("Проверить активное приложение", "Check active app"), tr("Показать текущий пакет Android", "Show the current Android package"), v -> {
            refreshStatus();
            Toast.makeText(this, ForegroundDetector.debugCurrent(this), Toast.LENGTH_LONG).show();
        }), smallGapLp());
        c.addView(menuButton(tr("Проверить и восстановить", "Check and recover"), tr("Откроет нужные настройки только если правда есть проблема", "Opens the needed settings only if there is a real problem"), v -> checkAndRecover()), smallGapLp());
        c.addView(menuButton(tr("Запись системных окон", "System window recording"), tr("Запуск, остановка и сохранение лога системных окон в Загрузки", "Start, stop and save a system window log to Downloads"), v -> InfoDialogsHelper.showSystemWindowRecorderDialog(this, prefs)), smallGapLp());
        c.addView(menuButton(tr("Скопировать отчёт", "Copy report"), tr("Собрать статусы разрешений, навигатора и музыки", "Collect permission, navigator and music status"), v -> copyDiagnosticsReport()), smallGapLp());
        c.addView(menuButton(tr("История последних треков", "Recent track history"), tr("Открыть список последних 30 треков и быстро копировать названия", "Open the latest 30 tracks and quickly copy song names"), v -> InfoDialogsHelper.showRecentTrackHistoryDialog(this, prefs)), smallGapLp());
        c.addView(menuButton(tr("Описание функций", "Feature descriptions"), tr("Коротко о том, что делает каждая функция приложения", "Short guide explaining what each app function does"), v -> InfoDialogsHelper.showInstructionsDialog(this, prefs)), smallGapLp());
        c.addView(menuButton(
                tr("Инструкция по настройкам", "Setup instructions"),
                tr("Что нужно включить для корректной и стабильной работы приложения", "What to enable for correct and stable app operation"),
                v -> InfoDialogsHelper.showSetupInstructionsDialog(this, prefs)), smallGapLp());
    }

    private void addSupportCard() {
        LinearLayout c = card(
                tr("Поддержка автора", "Support the author"),
                tr("Если приложение оказалось полезным, то Вы можете поддержать его развитие и автора проекта.", "If the app turned out to be useful, you can support its development and the author of the project."));
        c.addView(previewButton(tr("Выразить благодарность", "Show appreciation"), v -> {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://yoomoney.ru/to/4100119532290079"));
                startActivity(intent);
            } catch (Throwable t) {
                Toast.makeText(this, tr("Не удалось открыть ссылку", "Failed to open the link"), Toast.LENGTH_SHORT).show();
            }
        }), btnLp());
    }

    private interface BoolCb { void set(boolean b); }
    private Switch switchRow(LinearLayout parent, String label, boolean checked, BoolCb cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(glassRowBg());
        Ui.pad(row, 14, 12, 12, 12);

        TextView name = tv(label, 16, TEXT, Typeface.BOLD, Gravity.START);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));

        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> cb.set(isChecked));
        row.addView(sw, new LinearLayout.LayoutParams(Ui.dp(this, 56), -2));
        parent.addView(row, smallGapLp());
        return sw;
    }

    private void copyDiagnosticsReport() {
        TrackSnapshot track = null;
        String musicStateError = "";
        try { track = new MusicStateDetector(this).read(); } catch (Throwable t) { musicStateError = t.getClass().getSimpleName(); }
        AppStateDetector.Result appState = null;
        String appStateError = "";
        try { appState = new AppStateDetector(this).read(track); } catch (Throwable t) { appStateError = t.getClass().getSimpleName(); }
        String report = DiagnosticsReportBuilder.build(
                prefs,
                TrackOverlayManager.canDraw(this),
                notificationAccessEnabled(this),
                com.navioverlay.car.services.MusicNotificationListenerService.hasFreshNotifications(),
                com.navioverlay.car.services.MusicNotificationListenerService.hasUsableNotifications(),
                com.navioverlay.car.services.MusicNotificationListenerService.latestNotificationsCount(),
                AppRuntimeStatusHelper.ageMsToSeconds(com.navioverlay.car.services.MusicNotificationListenerService.latestNotificationsAgeMs()),
                AppRuntimeStatusHelper.ageMsToSeconds(com.navioverlay.car.services.MusicNotificationListenerService.staleThresholdMs()),
                AppRuntimeStatusHelper.ageMsToSeconds(com.navioverlay.car.services.MusicNotificationListenerService.fallbackStaleThresholdMs()),
                hasPostNotificationsPermission(),
                AppRuntimeStatusHelper.canScheduleExactAlarmsCompat(this),
                ForegroundDetector.isAccessibilityEnabled(this),
                NavigatorAccessibilityService.isServiceConnected(),
                AppRuntimeStatusHelper.ageSecondsFromTimestamp(NavigatorAccessibilityService.connectedAt()),
                AppRuntimeStatusHelper.ageSecondsFromTimestamp(NavigatorAccessibilityService.lastEventAt()),
                AppRuntimeStatusHelper.ageSecondsFromTimestamp(NavigatorAccessibilityService.lastRootReadAt()),
                ForegroundDetector.hasUsageAccess(this),
                AppRuntimeStatusHelper.ageMsToSeconds(ForegroundState.ageMs()),
                ForegroundState.lastTrigger(),
                AppRuntimeStatusHelper.ageMsToSeconds(ForegroundState.lastTriggerAgeMs()),
                ForegroundState.isTransientSystemWindow(),
                ForegroundState.hasRecentTransientUi(),
                AppRuntimeStatusHelper.ageMsToSeconds(ForegroundState.reverseCameraAgeMs()),
                AppRuntimeStatusHelper.ageMsToSeconds(ForegroundState.volumeUiAgeMs()),
                ForegroundState.get(),
                ForegroundState.currentClass(),
                ForegroundState.currentWindowHint(),
                ForegroundDetector.debugCurrent(this),
                appState,
                AppRuntimeStatusHelper.isNavigatorRunningForStatus(this, prefs, appState),
                appStateError,
                track,
                AppRuntimeStatusHelper.isMusicRunningForStatus(this, prefs, track, ForegroundState.get(), ForegroundDetector.currentByUsage(this)),
                musicStateError,
                TrackOverlayManager.lastSeekDebugReason(),
                TrackOverlayManager.seekSessionHasRange(),
                AppRuntimeStatusHelper.ageMsToSeconds(TrackOverlayManager.seekSessionDurationMs()),
                AppRuntimeStatusHelper.ageMsToSeconds(TrackOverlayManager.seekSessionEstimatedPositionMs()),
                TrackOverlayManager.albumArtWaitingForReal(),
                TrackOverlayManager.albumArtRetryCount()
        );
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Navi Overlay diagnostics", report));
        Toast.makeText(this, tr("Диагностика скопирована", "Diagnostics copied"), Toast.LENGTH_SHORT).show();
    }

    private void refreshStatus() {
        if (statusView == null) return;
        boolean overlay = TrackOverlayManager.canDraw(this);
        boolean usage = ForegroundDetector.hasUsageAccess(this);
        boolean acc = ForegroundDetector.isAccessibilityEnabled(this);
        boolean accConnected = NavigatorAccessibilityService.isServiceConnected();
        boolean notif = notificationAccessEnabled(this);
        // "Уведомления приложения" не должны ломать общий статус разрешений:
        // для Android 12 и ниже их физически нет, а для Android 13+ это отдельная
        // дополнительная опция, не критичная для базовой работы overlay-движка.
        boolean allPerms = overlay && notif && (acc || usage);

        TrackSnapshot track;
        try { track = new MusicStateDetector(this).read(); } catch (Throwable t) { track = TrackSnapshot.empty(); }
        AppStateDetector.Result appState;
        try { appState = new AppStateDetector(this).read(track); } catch (Throwable t) { appState = null; }

        boolean enabled = prefs.enabled();
        SpannableStringBuilder sb = new SpannableStringBuilder();
        appendStatusLine(sb, tr("Статус: ", "Status: "), enabled ? tr("Включено", "Enabled") : tr("Выключено", "Disabled"), enabled ? GREEN : 0xFFFF4D4D);
        appendStatusLine(sb, tr("Разрешения: ", "Permissions: "), allPerms ? tr("Выданы", "Granted") : tr("Выданы не все", "Not all granted"), allPerms ? GREEN : WARN);
        appendStatusLine(sb, tr("Совместимость: ", "Compatibility: "), compatibilityModeLabel(), prefs.effectiveCompatibilityMode() == Prefs.COMPATIBILITY_STANDARD ? TEXT : WARN);
        if (enabled && acc && !accConnected) {
            appendStatusLine(sb, tr("Сервис спец. возможностей: ", "Accessibility service: "), tr("Нет связи", "No connection"), 0xFFFF4D4D);
        }
        statusView.setText(sb);
        statusView.setTextColor(TEXT);
        if (enableSwitch != null && enableSwitch.isChecked() != prefs.enabled()) enableSwitch.setChecked(prefs.enabled());
    }

    void refreshUiState() {
        refreshStatus();
    }

    private void showAppStateDialog() {
        AppStateDialogHelper.show(this);
    }

    TextView sectionHeader(String text) {
        return AppStateDialogHelper.sectionHeader(this, text);
    }

    private void checkAndRecover() {
        if (!prefs.enabled()) {
            Toast.makeText(this, tr("Сначала включи приложение", "Enable the app first"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (!TrackOverlayManager.canDraw(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            return;
        }
        if (!notificationAccessEnabled(this)) {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            return;
        }
        if (!ForegroundDetector.isAccessibilityEnabled(this)) {
            Toast.makeText(this, tr("Спец. возможности выключены. Открой и снова включи Navi Overlay.", "Accessibility is off. Open settings and enable Navi Overlay again."), Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        if (prefs.showOnlyWithTrigger() && !ForegroundDetector.hasUsageAccess(this)) {
            Toast.makeText(this, tr("Нужен доступ к истории использования.", "Usage access is required."), Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            return;
        }
        if (!NavigatorAccessibilityService.isServiceConnected()) {
            Toast.makeText(this, tr("Служба спец. возможностей включена, но не отвечает. Открой этот экран и переподключи Navi Overlay.", "Accessibility is enabled but not responding. Open the screen and reconnect Navi Overlay."), Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        MonitorService.poke(this);
        refreshStatus();
        Toast.makeText(this, tr("Движок перепроверен. Критичных проблем не найдено.", "Engine rechecked. No critical problems found."), Toast.LENGTH_SHORT).show();
    }

    private void appendStatusLine(SpannableStringBuilder sb, String label, String value, int valueColor) {
        int start = sb.length();
        sb.append(label).append(value).append("\n");
        int valueStart = start + label.length();
        int valueEnd = valueStart + value.length();
        sb.setSpan(new ForegroundColorSpan(valueColor), valueStart, valueEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    String compatibilityModeLabel() {
        int stored = prefs.compatibilityMode();
        int effective = prefs.effectiveCompatibilityMode();
        String effectiveLabel = compatibilityModeEffectiveLabel(effective);
        if (stored == Prefs.COMPATIBILITY_AUTO) {
            return tr("Авто", "Auto") + " (" + effectiveLabel + ")";
        }
        return effectiveLabel;
    }

    String compatibilityModeEffectiveLabel(int mode) {
        switch (mode) {
            case Prefs.COMPATIBILITY_TOPWAY_TS10S:
                return "Topway";
            case Prefs.COMPATIBILITY_XIAOMI_MIUI:
                return "Xiaomi / MIUI";
            case Prefs.COMPATIBILITY_STANDARD:
            default:
                return tr("Стандартный Android", "Standard Android");
        }
    }

    private void requestPostNotificationsRuntimeOnly() {
        try {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 3301);
            }
        } catch (Throwable ignored) {}
    }

    private void openPostNotificationsFlow() {
        try {
            if (Build.VERSION.SDK_INT < 33) {
                Toast.makeText(this, tr("На Android 12 и ниже отдельное разрешение уведомлений не требуется", "On Android 12 and below a separate notification permission is not required"), Toast.LENGTH_LONG).show();
                return;
            }
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 3301);
                return;
            }
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(i);
        } catch (Throwable t) {
            try {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Throwable ignored) {
                Toast.makeText(this, tr("Не удалось открыть настройки уведомлений", "Failed to open notification settings"), Toast.LENGTH_SHORT).show();
            }
        }
    }

    boolean hasPostNotificationsPermission() {
        return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    boolean notificationAccessEnabled(Context c) {
        try {
            String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
            return s != null && s.toLowerCase(Locale.ROOT).contains(c.getPackageName().toLowerCase(Locale.ROOT));
        } catch (Throwable t) { return false; }
    }

    private LinearLayout card(String title, String desc) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(cardBg(24));
        Ui.pad(c, 18, 17, 18, 18);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, Ui.dp(this, 15));
        root.addView(c, lp);

        TextView h = tv(title, 22, TEXT, Typeface.BOLD, Gravity.CENTER);
        h.setLetterSpacing(0.01f);
        c.addView(h, matchWrap());
        if (!TextUtils.isEmpty(desc)) {
            TextView d = tv(desc, 14, MUTED, Typeface.NORMAL, Gravity.CENTER);
            d.setLineSpacing(Ui.dp(this, 2), 1.0f);
            LinearLayout.LayoutParams dlp = matchWrap();
            dlp.setMargins(0, Ui.dp(this, 7), 0, Ui.dp(this, 6));
            c.addView(d, dlp);
        }
        return c;
    }

    View menuButton(String title, String desc, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(menuBg());
        Ui.pad(row, 14, 12, 12, 12);

        TextView accent = new TextView(this);
        accent.setBackground(Ui.round(prefs.accentColor(), 6, this));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Ui.dp(this, 4), Ui.dp(this, 38));
        alp.setMargins(0, 0, Ui.dp(this, 12), 0);
        row.addView(accent, alp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView titleView = tv(title, 16, TEXT, Typeface.BOLD, Gravity.START);
        titleView.setSingleLine(false);
        texts.addView(titleView, matchWrap());
        if (!TextUtils.isEmpty(desc)) {
            TextView descView = tv(desc, 13, MUTED_2, Typeface.NORMAL, Gravity.START);
            descView.setLineSpacing(Ui.dp(this, 1), 1.0f);
            texts.addView(descView, matchWrap());
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        TextView arrow = tv("›", 32, prefs.accentColor(), Typeface.BOLD, Gravity.CENTER);
        row.addView(arrow, new LinearLayout.LayoutParams(Ui.dp(this, 30), -2));
        row.setOnClickListener(listener);
        return row;
    }

    Button primaryButton(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setBackground(glassAccentButtonBg(prefs.accentColor(), lighten(prefs.accentColor(), 26), 18));
        if (l != null) b.setOnClickListener(l);
        return b;
    }

    Button previewButton(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setBackground(glassAccentButtonBg(0xFF27D7F6, 0xFF8B62FF, 18));
        if (l != null) b.setOnClickListener(l);
        return b;
    }

    Button secondaryButton(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(TEXT);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setIncludeFontPadding(false);
        b.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        b.setBackground(glassButtonBg(16));
        if (l != null) b.setOnClickListener(l);
        return b;
    }

    TextView tv(String s, int sp, int color, int style, int gravity) {
        TextView t = Ui.tv(this, s, sp, color, style);
        t.setGravity(gravity);
        return t;
    }

    GradientDrawable gradient(int top, int bottom, int radius) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        g.setCornerRadius(Ui.dp(this, radius));
        return g;
    }

    LayerDrawable appBackground() { return UiStyleHelper.appBackground(this); }

    GradientDrawable gradientButton(int left, int right, int radius) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{left, right});
        g.setCornerRadius(Ui.dp(this, radius));
        return g;
    }

    LayerDrawable cardBg(int radius) { return UiStyleHelper.cardBg(this, radius); }
    LayerDrawable menuBg() { return UiStyleHelper.menuBg(this, 18); }
    LayerDrawable glassRowBg() { return UiStyleHelper.rowBg(this, 18); }
    LayerDrawable glassButtonBg(int radius) { return UiStyleHelper.buttonBg(this, radius); }
    LayerDrawable glassAccentButtonBg(int left, int right, int radius) { return UiStyleHelper.accentButtonBg(this, left, right, radius); }

    int lighten(int color, int amount) { return UiStyleHelper.lighten(color, amount); }

    Dialog fullDialog() {
        Dialog d = new Dialog(this);
        Window w = d.getWindow();
        if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        return d;
    }

    LinearLayout dialogRoot() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(appBackground());
        Ui.pad(box, 18, 20, 18, 16);
        return box;
    }

    void fitDialog(Dialog d, boolean fullHeight) {
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(-1, fullHeight ? -1 : -2);
        }
    }

    LinearLayout.LayoutParams matchWrap() { return new LinearLayout.LayoutParams(-1, -2); }
    LinearLayout.LayoutParams btnLp() { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 52)); lp.setMargins(0, Ui.dp(this, 12), 0, 0); return lp; }
    LinearLayout.LayoutParams smallGapLp() { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.setMargins(0, Ui.dp(this, 9), 0, 0); return lp; }
    LinearLayout.LayoutParams weightLp(float weight) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 58), weight); lp.setMargins(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), 0); return lp; }
    LinearLayout.LayoutParams quickButtonLp(float weight) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 64), weight); lp.setMargins(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 10)); return lp; }
    void space(LinearLayout parent, int dp) { Space s = new Space(this); parent.addView(s, new LinearLayout.LayoutParams(1, Ui.dp(this, dp))); }

    String tr(String ru, String en) {
        return prefs != null && prefs.englishUi() ? en : ru;
    }

    Prefs prefs() { return prefs; }
}
