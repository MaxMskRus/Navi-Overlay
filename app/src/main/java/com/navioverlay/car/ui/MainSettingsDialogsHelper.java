package com.navioverlay.car.ui;

import android.app.Dialog;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Ui;
import com.navioverlay.car.overlay.TrackOverlayManager;

import java.util.ArrayList;

final class MainSettingsDialogsHelper {
    private MainSettingsDialogsHelper() {}

    interface BoolCb { void set(boolean b); }
    interface IntCb { void set(int v); }

    static void showTextSettingsDialog(MainActivity host) {
        Prefs prefs = host.prefs();
        final Dialog dialog = host.fullDialog();
        LinearLayout outer = host.dialogRoot();
        dialog.setContentView(outer);

        outer.addView(host.tv(host.tr("Настройки текста", "Text settings"), 24, MainActivity.TEXT, Typeface.BOLD, Gravity.CENTER), host.matchWrap());
        outer.addView(host.tv(host.tr("Настройки текста применяются сразу. Здесь можно изменить размер, стиль и контур текста.", "Text settings apply immediately. Change size, style and text outline here."), 14, MainActivity.MUTED, Typeface.NORMAL, Gravity.CENTER), host.matchWrap());
        host.space(outer, 12);

        ScrollView sv = new ScrollView(host);
        UiStyleHelper.styleScrollView(sv);
        sv.setFillViewport(false);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(box, 0, 0, 0, 18);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        addSeek(host, box, host.tr("Размер текста", "Text size"), 1, 100, prefs.textSize(), v -> { prefs.setTextSize(v); TrackOverlayManager.refresh(host); });
        switchRow(host, box, host.tr("Жирный шрифт", "Bold text"), prefs.textBold(), on -> { prefs.setTextBold(on); TrackOverlayManager.refresh(host); });
        switchRow(host, box, host.tr("Тень текста", "Text shadow"), prefs.textShadow(), on -> { prefs.setTextShadow(on); TrackOverlayManager.refresh(host); });
        switchRow(host, box, host.tr("Контур текста", "Text outline"), prefs.textOutlineEnabled(), on -> { prefs.setTextOutlineEnabled(on); TrackOverlayManager.refresh(host); });
        addSeek(host, box, host.tr("Толщина контура", "Outline thickness"), 1, 8, prefs.textOutlineWidth(), v -> { prefs.setTextOutlineWidth(v); TrackOverlayManager.refresh(host); });
        Switch marqueeDelaySwitch = switchRow(host, box, host.tr("Пауза перед началом бегущей строки", "Pause before marquee starts"), prefs.marqueeStartDelayEnabled(), on -> {
            prefs.setMarqueeStartDelayEnabled(on);
            TrackOverlayManager.refresh(host);
        });
        addSeek(host, box, host.tr("Пауза бегущей строки, сек.", "Marquee pause, sec."), 1, 6, Math.max(1, prefs.marqueeStartDelayMs() / 1000), v -> {
            prefs.setMarqueeStartDelayMs(v * 1000);
            TrackOverlayManager.refresh(host);
        });
        box.addView(host.menuButton(host.tr("Формат вывода текста", "Text output format"), host.tr("Что именно показывать в строке overlay", "What exactly to show in the overlay line"), v -> SettingsChoiceDialogsHelper.showTextOutputFormatDialog(host)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Скорость бегущей строки", "Marquee speed"), host.tr("Скорость прокрутки в фиксированном окне", "Scrolling speed in fixed-width mode"), v -> SettingsChoiceDialogsHelper.showMarqueeSpeedDialog(host)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Выравнивание текста", "Text alignment"), host.tr("Выбор: слева или по центру", "Choose: left or center"), v -> SettingsChoiceDialogsHelper.showTextAlignmentDialog(host)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Шрифт окна", "Window font"), host.tr("Выбор шрифта из набора образцов", "Pick a font from preview samples"), v -> SettingsChoiceDialogsHelper.showFontDialog(host)), host.smallGapLp());
        box.addView(host.previewButton(host.tr("Проверить окно", "Preview window"), v -> TrackOverlayManager.test(host)), host.btnLp());

        outer.addView(host.secondaryButton(host.tr("Готово", "Done"), v -> dialog.dismiss()), host.btnLp());
        dialog.show();
        host.fitDialog(dialog, true);
    }

    static void showWindowSettingsDialog(MainActivity host) {
        Prefs prefs = host.prefs();
        final Dialog dialog = host.fullDialog();
        LinearLayout outer = host.dialogRoot();
        dialog.setContentView(outer);

        outer.addView(host.tv(host.tr("Настройки окна", "Window settings"), 24, MainActivity.TEXT, Typeface.BOLD, Gravity.CENTER), host.matchWrap());
        outer.addView(host.tv(host.tr("Настройки окна применяются сразу. Здесь собраны форма, время и положение overlay.", "Window settings apply immediately. Shape, timing and position live here."), 14, MainActivity.MUTED, Typeface.NORMAL, Gravity.CENTER), host.matchWrap());
        host.space(outer, 12);

        ScrollView sv = new ScrollView(host);
        UiStyleHelper.styleScrollView(sv);
        sv.setFillViewport(false);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(box, 0, 0, 0, 18);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        addSeek(host, box, host.tr("Прозрачность окна", "Window transparency"), 15, 100, prefs.windowAlpha(), v -> { prefs.setWindowAlpha(v); TrackOverlayManager.refresh(host); });
        addSeek(host, box, host.tr("Скругление углов", "Corner radius"), 0, 40, prefs.corner(), v -> { prefs.setCorner(v); TrackOverlayManager.refresh(host); });
        addSeek(host, box, host.tr("Толщина рамки окна", "Window border thickness"), 0, 12, prefs.borderWidth(), v -> { prefs.setBorderWidth(v); TrackOverlayManager.refresh(host); });
        addSeek(host, box, host.tr("Горизонтальный отступ", "Horizontal offset"), 8, 48, prefs.paddingX(), v -> { prefs.setPaddingX(v); TrackOverlayManager.refresh(host); });
        addSeek(host, box, host.tr("Вертикальный отступ", "Vertical offset"), 0, 100, prefs.paddingY(), v -> { prefs.setPaddingY(v); TrackOverlayManager.refresh(host); });
        addSeek(host, box, host.tr("Время показа, сек.", "Display time, sec."), 1, 10, Math.max(1, prefs.displayMs() / 1000), v -> { prefs.setDisplayMs(v * 1000); TrackOverlayManager.refresh(host); });
        TextView displayHint = host.tv(
                host.tr("Чтобы окно не скрывалось само, включи функцию «Показывать окно постоянно».", "To keep the window visible, enable “Show window continuously”."),
                12, MainActivity.MUTED_2, Typeface.NORMAL, Gravity.START);
        LinearLayout.LayoutParams displayHintLp = host.matchWrap();
        displayHintLp.setMargins(Ui.dp(host, 8), Ui.dp(host, 2), Ui.dp(host, 8), 0);
        box.addView(displayHint, displayHintLp);
        box.addView(host.menuButton(host.tr("Положение окна", "Window position"), host.tr("Выбор одного из стандартных положений окна", "Choose one of the standard window positions"), v -> SettingsChoiceDialogsHelper.showPositionDialog(host)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Пресет дизайна", "Design preset"), host.tr("Готовые стили формы и оформления overlay", "Ready-made overlay shape and style presets"), v -> SettingsChoiceDialogsHelper.showDesignPresetDialog(host)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Настройка кнопок управления музыкой", "Music control buttons settings"), host.tr("Размер, форма и расстояние между кнопками", "Size, shape and spacing of control buttons"), v -> SettingsChoiceDialogsHelper.showControlButtonsDialog(host)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Поведение окна при паузе", "Window behavior on pause"), host.tr("Что делать с окном, если трек поставлен на паузу", "What the window should do when the track is paused"), v -> SettingsChoiceDialogsHelper.showPauseBehaviorDialog(host)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Поведение окна при заднем ходе", "Window behavior on reverse"), host.tr("Как долго скрывать окно после заднего хода", "How long to keep the window hidden after reverse camera"), v -> SettingsChoiceDialogsHelper.showReverseBehaviorDialog(host)), host.smallGapLp());
        box.addView(host.previewButton(host.tr("Проверить окно", "Preview window"), v -> TrackOverlayManager.test(host)), host.btnLp());

        outer.addView(host.secondaryButton(host.tr("Готово", "Done"), v -> dialog.dismiss()), host.btnLp());
        dialog.show();
        host.fitDialog(dialog, true);
    }

    static void showColorSettingsDialog(MainActivity host) {
        final Dialog dialog = host.fullDialog();
        LinearLayout outer = host.dialogRoot();
        dialog.setContentView(outer);

        outer.addView(host.tv(host.tr("Настройки цвета", "Color settings"), 24, MainActivity.TEXT, Typeface.BOLD, Gravity.CENTER), host.matchWrap());
        outer.addView(host.tv(host.tr("Цветовые настройки применяются сразу. Здесь собраны все цвета overlay.", "Color settings apply immediately. All overlay colors are collected here."), 14, MainActivity.MUTED, Typeface.NORMAL, Gravity.CENTER), host.matchWrap());
        host.space(outer, 12);

        ScrollView sv = new ScrollView(host);
        UiStyleHelper.styleScrollView(sv);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(box, 0, 0, 0, 18);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        box.addView(host.menuButton(host.tr("Выбор цвета окна", "Window color"), host.tr("Палитра фона окна", "Background palette"), v -> showColorDialog(host, 0)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Цвет рамки окна", "Window border color"), host.tr("Палитра для контура overlay", "Overlay border palette"), v -> SettingsChoiceDialogsHelper.showBorderColorDialog(host, false)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Цвет рамок кнопок", "Control border color"), host.tr("Палитра для кнопок ⏮ ⏯ ⏭", "Palette for ⏮ ⏯ ⏭ buttons"), v -> SettingsChoiceDialogsHelper.showBorderColorDialog(host, true)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Цвет полосы перемотки", "Seek bar color"), host.tr("Цвет самой линии перемотки трека", "Color of the track seek line"), v -> showColorDialog(host, 3)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Цвет ползунка перемотки", "Seek thumb color"), host.tr("Цвет кружка, за который тянут полосу", "Color of the draggable seek thumb"), v -> showColorDialog(host, 4)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Цвет исполнителя", "Artist color"), host.tr("Отдельный цвет для исполнителя", "Separate color for artist text"), v -> showColorDialog(host, 1)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Цвет названия песни", "Track title color"), host.tr("Отдельный цвет для названия песни", "Separate color for song title"), v -> showColorDialog(host, 2)), host.smallGapLp());
        box.addView(host.menuButton(host.tr("Цвет контура текста", "Text outline color"), host.tr("Цвет обводки вокруг букв", "Color of the outline around the letters"), v -> showColorDialog(host, 5)), host.smallGapLp());
        box.addView(host.previewButton(host.tr("Проверить окно", "Preview window"), v -> TrackOverlayManager.test(host)), host.btnLp());

        outer.addView(host.secondaryButton(host.tr("Готово", "Done"), v -> dialog.dismiss()), host.btnLp());
        dialog.show();
        host.fitDialog(dialog, true);
    }

    static void showAdditionalFeaturesDialog(MainActivity host) {
        Prefs prefs = host.prefs();
        final Dialog dialog = host.fullDialog();
        LinearLayout outer = host.dialogRoot();
        dialog.setContentView(outer);

        outer.addView(host.tv(host.tr("Дополнительные функции", "Extra features"), 24, MainActivity.TEXT, Typeface.BOLD, Gravity.CENTER), host.matchWrap());
        outer.addView(host.tv(host.tr("Включай только то, что реально нужно. Все функции применяются сразу.", "Enable only what you really need. Changes apply immediately."), 14, MainActivity.MUTED, Typeface.NORMAL, Gravity.CENTER), host.matchWrap());
        host.space(outer, 12);

        ScrollView sv = new ScrollView(host);
        UiStyleHelper.styleScrollView(sv);
        sv.setFillViewport(false);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(box, 0, 0, 0, 18);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        box.addView(host.menuButton(
                host.tr("Лайк/дизлайк Я.Музыка", "Yandex Music like/dislike"),
                host.tr("Включение, положение, размер и расстояние между кнопками", "Enable, position, icon size and spacing"),
                v -> showYandexReactionsDialog(host)), host.smallGapLp());
        switchRow(host, box, host.tr("Кнопки управления музыкой в overlay", "Media control buttons in overlay"), prefs.featureControls(), on -> { prefs.setFeatureControls(on); TrackOverlayManager.refresh(host); });
        switchRow(host, box, host.tr("Свайп по overlay: влево/вправо переключает треки", "Swipe on overlay: left/right switches tracks"), prefs.featureSwipeTracks(), prefs::setFeatureSwipeTracks);
        switchRow(host, box, host.tr("Snap: магнит к краям и центру после перетаскивания", "Snap: magnet to edges and center after dragging"), prefs.featureSnap(), prefs::setFeatureSnap);
        switchRow(host, box, host.tr("При изменении громкости временно приглушать окно", "Temporarily dim the window on volume change"), prefs.featureVolumeDim(), prefs::setFeatureVolumeDim);
        switchRow(host, box, host.tr("При антирадаре временно приглушать окно", "Temporarily dim the window on radar app"), prefs.featureRadarDim(), prefs::setFeatureRadarDim);
        switchRow(host, box, host.tr("Floating режим: показывать трек даже без навигатора", "Floating mode: show the track even without navigation"), prefs.featureFloating(), prefs::setFeatureFloating);
        switchRow(host, box, host.tr("Показывать обложку в окне", "Show album art in the window"), prefs.featureAlbumArt(), on -> { prefs.setFeatureAlbumArt(on); TrackOverlayManager.refresh(host); });
        switchRow(host, box, host.tr("Сворачивать окно вместе с навигацией", "Hide the window together with navigation"), prefs.featureHideWithNavigation(), prefs::setFeatureHideWithNavigation);
        Switch alwaysOnSwitch = switchRow(host, box, host.tr("Показывать окно постоянно", "Show window continuously"), prefs.displayWhilePlaying(), on -> {});

        LinearLayout seekRow = new LinearLayout(host);
        seekRow.setOrientation(LinearLayout.HORIZONTAL);
        seekRow.setGravity(Gravity.CENTER_VERTICAL);
        seekRow.setBackground(host.glassRowBg());
        Ui.pad(seekRow, 14, 12, 12, 12);
        TextView seekName = host.tv(host.tr("Полоса перемотки трека", "Track seek bar"), 16, MainActivity.TEXT, Typeface.BOLD, Gravity.START);
        seekRow.addView(seekName, new LinearLayout.LayoutParams(0, -2, 1));
        Switch seekSwitch = new Switch(host);
        seekSwitch.setChecked(prefs.featureSeekBar());
        seekSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.setFeatureSeekBar(isChecked);
            TrackOverlayManager.refresh(host);
        });
        seekRow.addView(seekSwitch, new LinearLayout.LayoutParams(Ui.dp(host, 56), -2));
        box.addView(seekRow, host.smallGapLp());

        TextView seekHint = host.tv(host.tr("Работает только вместе с функцией «Показывать окно постоянно». Полоса появляется под текстом и позволяет тянуть позицию трека пальцем.", "Works only with “Show window continuously”. The bar appears under the text and lets you drag the track position with your finger."), 12, MainActivity.MUTED_2, Typeface.NORMAL, Gravity.START);
        LinearLayout.LayoutParams seekHintLp = host.matchWrap();
        seekHintLp.setMargins(Ui.dp(host, 8), Ui.dp(host, 2), Ui.dp(host, 8), 0);
        box.addView(seekHint, seekHintLp);
        Runnable syncSeekRow = () -> {
            boolean enabled = alwaysOnSwitch.isChecked();
            seekRow.setAlpha(enabled ? 1f : 0.5f);
            seekHint.setAlpha(enabled ? 1f : 0.65f);
            seekSwitch.setEnabled(enabled);
            if (!enabled && seekSwitch.isChecked()) seekSwitch.setChecked(false);
        };
        alwaysOnSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.setDisplayWhilePlaying(isChecked);
            if (!isChecked && prefs.featureSeekBar()) prefs.setFeatureSeekBar(false);
            syncSeekRow.run();
            TrackOverlayManager.refresh(host);
        });
        syncSeekRow.run();

        switchRow(host, box, host.tr("Фиксированный размер окна", "Fixed window size"), prefs.featureFixedWindow(), on -> {
            prefs.setFeatureFixedWindow(on);
            TrackOverlayManager.refresh(host);
        });
        TextView fixedHint = host.tv(host.tr("Ширину окна можно зафиксировать и потом менять двумя пальцами, как при увеличении или уменьшении изображения.", "You can lock the window width and then resize it with two fingers, like zooming an image."), 12, MainActivity.MUTED_2, Typeface.NORMAL, Gravity.START);
        LinearLayout.LayoutParams fixedHintLp = host.matchWrap();
        fixedHintLp.setMargins(Ui.dp(host, 8), Ui.dp(host, 2), Ui.dp(host, 8), 0);
        box.addView(fixedHint, fixedHintLp);
        switchRow(host, box, host.tr("Мягкое восстановление после системных окон", "Soft recovery after system windows"), prefs.featureSoftRecoverySystemWindows(), prefs::setFeatureSoftRecoverySystemWindows);
        TextView recoveryHint = host.tv(
                host.tr("Для проблемных магнитол. После громкости или чужих системных окон приложение не пытается сразу вернуть overlay, а ждёт короткую паузу и восстанавливает его мягко.",
                        "For problematic head units. After volume or other system windows, the app waits for a short quiet period and restores the overlay softly instead of forcing it immediately."),
                12, MainActivity.MUTED_2, Typeface.NORMAL, Gravity.START);
        LinearLayout.LayoutParams recoveryHintLp = host.matchWrap();
        recoveryHintLp.setMargins(Ui.dp(host, 8), Ui.dp(host, 2), Ui.dp(host, 8), 0);
        box.addView(recoveryHint, recoveryHintLp);
        box.addView(host.previewButton(host.tr("Проверить окно", "Preview window"), v -> TrackOverlayManager.test(host)), host.btnLp());

        outer.addView(host.secondaryButton(host.tr("Готово", "Done"), v -> dialog.dismiss()), host.btnLp());
        dialog.show();
        host.fitDialog(dialog, true);
    }

    static void showYandexReactionsDialog(MainActivity host) {
        Prefs prefs = host.prefs();
        final Dialog dialog = host.fullDialog();
        LinearLayout outer = host.dialogRoot();
        dialog.setContentView(outer);

        outer.addView(host.tv(host.tr("Лайк/дизлайк Я.Музыка", "Yandex Music like/dislike"), 24, MainActivity.TEXT, Typeface.BOLD, Gravity.CENTER), host.matchWrap());
        outer.addView(host.tv(host.tr("Отдельная настройка кнопок лайка и дизлайка для Яндекс Музыки.", "Separate settings for Yandex Music like and dislike buttons."), 14, MainActivity.MUTED, Typeface.NORMAL, Gravity.CENTER), host.matchWrap());
        host.space(outer, 12);

        ScrollView sv = new ScrollView(host);
        UiStyleHelper.styleScrollView(sv);
        sv.setFillViewport(false);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(box, 0, 0, 0, 18);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        switchRow(host, box, host.tr("Включить Лайк/дизлайк Я.Музыка", "Enable Yandex Music like/dislike"), prefs.featureYandexReactions(), on -> {
            prefs.setFeatureYandexReactions(on);
            TrackOverlayManager.refresh(host);
        });

        box.addView(host.menuButton(
                host.tr("Цвет значков лайк/дизлайк", "Like/dislike icon color"),
                host.tr("Цвет обычных значков. Активный лайк всё равно остаётся красным.", "Color of normal icons. Active like still stays red."),
                v -> showColorDialog(host, 6)), host.smallGapLp());

        TextView likeStyleHeader = host.tv(host.tr("Вид активного лайка", "Active like style"), 15, MainActivity.MUTED_2, Typeface.BOLD, Gravity.START);
        box.addView(likeStyleHeader, host.smallGapLp());

        final View[] likeStyleRows = new View[2];
        Runnable refreshLikeStyleRows = () -> {
            if (likeStyleRows[0] != null) likeStyleRows[0].requestLayout();
            if (likeStyleRows[1] != null) likeStyleRows[1].requestLayout();
            TrackOverlayManager.refresh(host);
        };

        likeStyleRows[0] = selectionRow(
                host,
                host.tr("Окрашивать по контуру", "Color outline only"),
                host.tr("Активный лайк остаётся таким, как сейчас.", "Keep the active like as it works now."),
                () -> prefs.yandexReactionsLikeStyle() == Prefs.YANDEX_REACTIONS_LIKE_STYLE_OUTLINE,
                () -> {
                    prefs.setYandexReactionsLikeStyle(Prefs.YANDEX_REACTIONS_LIKE_STYLE_OUTLINE);
                    refreshLikeStyleRows.run();
                });
        box.addView(likeStyleRows[0], host.smallGapLp());

        likeStyleRows[1] = selectionRow(
                host,
                host.tr("Окрашивать полностью", "Fill completely"),
                host.tr("Активный лайк заливается целиком тем же красным цветом.", "The active like is filled completely with the same red color."),
                () -> prefs.yandexReactionsLikeStyle() == Prefs.YANDEX_REACTIONS_LIKE_STYLE_FILLED,
                () -> {
                    prefs.setYandexReactionsLikeStyle(Prefs.YANDEX_REACTIONS_LIKE_STYLE_FILLED);
                    refreshLikeStyleRows.run();
                });
        box.addView(likeStyleRows[1], host.smallGapLp());

        TextView positionHeader = host.tv(host.tr("Положение кнопок", "Button position"), 15, MainActivity.MUTED_2, Typeface.BOLD, Gravity.START);
        box.addView(positionHeader, host.smallGapLp());

        final SeekRow[] spacingRowRef = new SeekRow[1];
        final Runnable[] refreshPositionRows = new Runnable[1];
        refreshPositionRows[0] = () -> {
            if (spacingRowRef[0] != null) {
                updateYandexSpacingRowState(host, spacingRowRef[0], prefs.yandexReactionsPosition());
            }
            TrackOverlayManager.refresh(host);
            if (dialog.isShowing()) dialog.getWindow().getDecorView().requestLayout();
        };

        box.addView(selectionRow(
                host,
                host.tr("Снизу под окном", "Below the window"),
                host.tr("Отдельной строкой под overlay", "As a separate row under the overlay"),
                () -> prefs.yandexReactionsPosition() == Prefs.YANDEX_REACTIONS_POSITION_BOTTOM,
                () -> {
                    prefs.setYandexReactionsPosition(Prefs.YANDEX_REACTIONS_POSITION_BOTTOM);
                    refreshPositionRows[0].run();
                }), host.smallGapLp());
        box.addView(selectionRow(
                host,
                host.tr("Сверху над окном", "Above the window"),
                host.tr("Отдельной строкой над overlay", "As a separate row above the overlay"),
                () -> prefs.yandexReactionsPosition() == Prefs.YANDEX_REACTIONS_POSITION_TOP,
                () -> {
                    prefs.setYandexReactionsPosition(Prefs.YANDEX_REACTIONS_POSITION_TOP);
                    refreshPositionRows[0].run();
                }), host.smallGapLp());
        box.addView(selectionRow(
                host,
                host.tr("По бокам от окна", "On the sides of the window"),
                host.tr("С резервом ширины, чтобы не ломать текст и перенос строк", "With reserved width so text and line wrapping stay correct"),
                () -> prefs.yandexReactionsPosition() == Prefs.YANDEX_REACTIONS_POSITION_SIDES,
                () -> {
                    prefs.setYandexReactionsPosition(Prefs.YANDEX_REACTIONS_POSITION_SIDES);
                    refreshPositionRows[0].run();
                }), host.smallGapLp());

        addSeek(host, box, host.tr("Размер иконок", "Icon size"), 18, 100, prefs.yandexReactionsIconSize(), v -> {
            prefs.setYandexReactionsIconSize(v);
            TrackOverlayManager.refresh(host);
        });
        addSeek(host, box, host.tr("Отступ от окна", "Distance from window"), 0, 32, prefs.yandexReactionsOffset(), v -> {
            prefs.setYandexReactionsOffset(v);
            TrackOverlayManager.refresh(host);
        });
        SeekRow spacingRow = addSeekRow(host, box, host.tr("Расстояние между кнопками", "Distance between buttons"), 0, 100, prefs.yandexReactionsSpacing(), v -> {
            prefs.setYandexReactionsSpacing(v);
            TrackOverlayManager.refresh(host);
        });
        spacingRowRef[0] = spacingRow;
        updateYandexSpacingRowState(host, spacingRow, prefs.yandexReactionsPosition());

        box.addView(host.previewButton(host.tr("Проверить окно", "Preview window"), v -> TrackOverlayManager.test(host)), host.btnLp());
        outer.addView(host.secondaryButton(host.tr("Готово", "Done"), v -> dialog.dismiss()), host.btnLp());
        dialog.show();
        host.fitDialog(dialog, true);
    }

    private static void updateYandexSpacingRowState(MainActivity host, SeekRow row, int position) {
        boolean enabled = position != Prefs.YANDEX_REACTIONS_POSITION_SIDES;
        row.wrap.setAlpha(enabled ? 1f : 0.45f);
        row.seekBar.setEnabled(enabled);
        row.label.setTextColor(enabled ? MainActivity.TEXT : MainActivity.MUTED_2);
        if (!enabled) {
            row.hint.setText(host.tr("Для режима «по бокам» расстояние считается автоматически.", "For side mode, spacing is calculated automatically."));
            row.hint.setTextColor(MainActivity.MUTED_2);
        } else {
            row.hint.setText(host.tr("От самых краёв до почти вплотную друг к другу.", "From near the edges to almost close together."));
            row.hint.setTextColor(MainActivity.MUTED_2);
        }
    }

    private interface SelectedCb { boolean get(); }
    private interface ActionCb { void run(); }

    private static View selectionRow(MainActivity host, String title, String desc, SelectedCb selected, ActionCb action) {
        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(host.glassRowBg());
        Ui.pad(row, 14, 12, 12, 12);
        row.setClickable(true);
        row.setFocusable(true);

        LinearLayout texts = new LinearLayout(host);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setGravity(Gravity.CENTER_VERTICAL);
        texts.setClickable(false);
        texts.setFocusable(false);

        TextView titleView = host.tv(title, 16, MainActivity.TEXT, Typeface.BOLD, Gravity.START);
        texts.addView(titleView, host.matchWrap());
        TextView descView = host.tv(desc, 13, MainActivity.MUTED_2, Typeface.NORMAL, Gravity.START);
        texts.addView(descView, host.matchWrap());
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView mark = host.tv(selected.get() ? "●" : "○", 22, host.prefs().accentColor(), Typeface.BOLD, Gravity.CENTER);
        row.addView(mark, new LinearLayout.LayoutParams(Ui.dp(host, 28), -2));

        row.setOnClickListener(v -> {
            action.run();
            mark.setText(selected.get() ? "●" : "○");
        });
        row.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> mark.setText(selected.get() ? "●" : "○"));
        return row;
    }

    private static SeekRow addSeekRow(MainActivity host, LinearLayout box, String label, int min, int max, int value, IntCb cb) {
        LinearLayout wrap = new LinearLayout(host);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackground(UiStyleHelper.rowBg(host, 16));
        Ui.pad(wrap, 14, 10, 14, 10);
        TextView title = host.tv(label + ": " + value, 15, MainActivity.TEXT, Typeface.BOLD, Gravity.START);
        SeekBar sb = new SeekBar(host);
        sb.setMax(max - min);
        sb.setProgress(value - min);
        TextView hint = host.tv("", 12, MainActivity.MUTED_2, Typeface.NORMAL, Gravity.START);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int actual = min + progress;
                title.setText(label + ": " + actual);
                cb.set(actual);
            }
            public void onStartTrackingTouch(SeekBar seekBar) {}
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        wrap.addView(title, host.matchWrap());
        wrap.addView(sb, host.matchWrap());
        wrap.addView(hint, host.matchWrap());
        box.addView(wrap, host.smallGapLp());
        return new SeekRow(wrap, title, sb, hint);
    }

    private static final class SeekRow {
        final LinearLayout wrap;
        final TextView label;
        final SeekBar seekBar;
        final TextView hint;

        SeekRow(LinearLayout wrap, TextView label, SeekBar seekBar, TextView hint) {
            this.wrap = wrap;
            this.label = label;
            this.seekBar = seekBar;
            this.hint = hint;
        }
    }

    private static Switch switchRow(MainActivity host, LinearLayout parent, String label, boolean checked, BoolCb cb) {
        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(host.glassRowBg());
        Ui.pad(row, 14, 12, 12, 12);

        TextView name = host.tv(label, 16, MainActivity.TEXT, Typeface.BOLD, Gravity.START);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));

        Switch sw = new Switch(host);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> cb.set(isChecked));
        row.addView(sw, new LinearLayout.LayoutParams(Ui.dp(host, 56), -2));
        parent.addView(row, host.smallGapLp());
        return sw;
    }

    private static void addSeek(MainActivity host, LinearLayout box, String label, int min, int max, int value, IntCb cb) {
        LinearLayout wrap = new LinearLayout(host);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackground(UiStyleHelper.rowBg(host, 16));
        Ui.pad(wrap, 14, 10, 14, 10);
        TextView t = host.tv(label + ": " + value, 15, MainActivity.TEXT, Typeface.BOLD, Gravity.START);
        SeekBar sb = new SeekBar(host);
        sb.setMax(max - min);
        sb.setProgress(value - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int v = min + progress;
                t.setText(label + ": " + v);
                cb.set(v);
            }
            public void onStartTrackingTouch(SeekBar seekBar) {}
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        wrap.addView(t, host.matchWrap());
        wrap.addView(sb, host.matchWrap());
        box.addView(wrap, host.smallGapLp());
    }

    private static void showColorDialog(MainActivity host, int target) {
        Prefs prefs = host.prefs();
        final Dialog dialog = host.fullDialog();
        LinearLayout outer = host.dialogRoot();
        dialog.setContentView(outer);
        outer.addView(host.tv(colorTargetTitle(host, target), 24, MainActivity.TEXT, Typeface.BOLD, Gravity.CENTER), host.matchWrap());
        outer.addView(host.tv(host.tr("Нажми на цвет — тестовое окно обновится сразу.", "Tap a color — the test window updates immediately."), 14, MainActivity.MUTED, Typeface.NORMAL, Gravity.CENTER), host.matchWrap());
        host.space(outer, 12);

        ScrollView sv = new ScrollView(host);
        UiStyleHelper.styleScrollView(sv);
        sv.setFillViewport(false);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(box, 0, 0, 0, 18);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        box.addView(host.sectionHeader(host.tr("Текущий цвет", "Current color")), host.matchWrap());
        View currentSwatch = new View(host);
        currentSwatch.setBackground(Ui.stroke(currentColorForTarget(prefs, target), 1, 0x88FFFFFF, 8, host));
        LinearLayout.LayoutParams currentLp = new LinearLayout.LayoutParams(Ui.dp(host, 120), Ui.dp(host, 22));
        currentLp.gravity = Gravity.CENTER_HORIZONTAL;
        currentLp.bottomMargin = Ui.dp(host, 10);
        box.addView(currentSwatch, currentLp);

        GridLayout grid = new GridLayout(host);
        grid.setColumnCount(4);
        int[] colors = target == 0 ? windowPalette() : (target == 6 ? reactionPalette() : textPalette());
        ArrayList<LinearLayout> cells = new ArrayList<>();
        ArrayList<Integer> values = new ArrayList<>();
        for (int col : colors) {
            LinearLayout cell = new LinearLayout(host);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setBackground(UiStyleHelper.choiceBg(host, 18, col == currentColorForTarget(prefs, target), prefs.accentColor()));
            Ui.pad(cell, 6, 6, 6, 6);
            TextView swatch = new TextView(host);
            swatch.setText(" ");
            swatch.setBackground(Ui.stroke(col, 2, 0x88FFFFFF, 16, host));
            LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(Ui.dp(host, 54), Ui.dp(host, 54));
            cell.addView(swatch, swLp);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = -2;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(Ui.dp(host, 5), Ui.dp(host, 6), Ui.dp(host, 5), Ui.dp(host, 6));
            grid.addView(cell, lp);
            cells.add(cell);
            values.add(col);
            cell.setOnClickListener(v -> {
                applyColorChoice(prefs, target, col);
                currentSwatch.setBackground(Ui.stroke(col, 1, 0x88FFFFFF, 8, host));
                int selectedColor = currentColorForTarget(prefs, target);
                for (int i = 0; i < cells.size(); i++) {
                    boolean selected = values.get(i) == selectedColor;
                    cells.get(i).setBackground(UiStyleHelper.choiceBg(host, 18, selected, prefs.accentColor()));
                }
                TrackOverlayManager.test(host);
            });
        }
        box.addView(grid, host.matchWrap());
        outer.addView(host.primaryButton(host.tr("Готово", "Done"), v -> dialog.dismiss()), host.btnLp());
        dialog.show();
        host.fitDialog(dialog, true);
    }

    private static void applyColorChoice(Prefs prefs, int target, int col) {
        if (target == 0) prefs.setBgColor(col);
        else if (target == 1) prefs.setArtistColor(col);
        else if (target == 2) prefs.setTitleColor(col);
        else if (target == 3) prefs.setSeekBarColor(col);
        else if (target == 4) prefs.setSeekThumbColor(col);
        else if (target == 6) prefs.setYandexReactionsColor(col);
        else prefs.setTextOutlineColor(col);
    }

    private static String colorTargetTitle(MainActivity host, int target) {
        if (target == 1) return host.tr("Цвет исполнителя", "Artist color");
        if (target == 2) return host.tr("Цвет названия песни", "Track title color");
        if (target == 3) return host.tr("Цвет полосы перемотки", "Seek bar color");
        if (target == 4) return host.tr("Цвет ползунка перемотки", "Seek thumb color");
        if (target == 5) return host.tr("Цвет контура текста", "Text outline color");
        if (target == 6) return host.tr("Цвет значков лайк/дизлайк", "Like/dislike icon color");
        return host.tr("Выбор цвета окна", "Window color");
    }

    private static int currentColorForTarget(Prefs prefs, int target) {
        if (target == 1) return prefs.artistColor();
        if (target == 2) return prefs.titleColor();
        if (target == 3) return prefs.seekBarColor();
        if (target == 4) return prefs.seekThumbColor();
        if (target == 5) return prefs.textOutlineColor();
        if (target == 6) return prefs.yandexReactionsColor();
        return prefs.bgColor();
    }

    private static int[] reactionPalette() {
        return new int[]{0xE6FFFFFF, 0xFFE5E7EB, 0xFFCBD5E1, 0xFF94A3B8,
                0xFF00D5FF, 0xFF38BDF8, 0xFF60A5FA, 0xFF818CF8,
                0xFF22C55E, 0xFF84CC16, 0xFFFFD166, 0xFFFFA94D,
                0xFF2DD4BF, 0xFFC084FC, 0xFFE9D5FF, 0xFFBAE6FD,
                0xFF7DD3FC, 0xFF2563EB, 0xFFA3E635, 0xFFFBBF24,
                0xFFFF8A65, 0xFFD6D3D1, 0xFFB6E3FF, 0xFFB8F5D2};
    }

    private static int[] textPalette() {
        return new int[]{0xFFFFFFFF, 0xFFE5E7EB, 0xFFCBD5E1, 0xFF94A3B8,
                0xFF00D5FF, 0xFF38BDF8, 0xFF60A5FA, 0xFF818CF8,
                0xFF22C55E, 0xFF84CC16, 0xFFFFD166, 0xFFFFA94D,
                0xFFFF6B6B, 0xFFFF4D9D, 0xFFC084FC, 0xFF2DD4BF,
                0xFFF8FAFC, 0xFFBAE6FD, 0xFF7DD3FC, 0xFF2563EB,
                0xFFA3E635, 0xFFFBBF24, 0xFFFF8A65, 0xFFE9D5FF};
    }

    private static int[] windowPalette() {
        return new int[]{0xFF020617, 0xFF0B1220, 0xFF111827, 0xFF1F2937,
                0xFF0F172A, 0xFF172554, 0xFF082F49, 0xFF042F2E,
                0xFF052E16, 0xFF3F2A05, 0xFF431407, 0xFF450A0A,
                0xFF312E81, 0xFF4A044E, 0xFF1E1B4B, 0xFF18181B,
                0xFF0F1C2E, 0xFF132A3A, 0xFF1B3A2F, 0xFF2A2116,
                0xFF3B1F2B, 0xFF2D3748, 0xFF3A2F5D, 0xFF243447};
    }
}
