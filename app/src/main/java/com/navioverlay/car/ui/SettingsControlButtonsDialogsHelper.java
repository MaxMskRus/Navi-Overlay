package com.navioverlay.car.ui;

import android.app.Dialog;
import android.graphics.Typeface;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.LinearLayout;

import com.navioverlay.car.core.Prefs;
import com.navioverlay.car.core.Ui;
import com.navioverlay.car.overlay.TrackOverlayManager;

import java.util.ArrayList;

final class SettingsControlButtonsDialogsHelper {
    private SettingsControlButtonsDialogsHelper() {}

    interface IntSetter { void set(int value); }

    static void showControlButtonsSizeDialog(MainActivity host) {
        Prefs prefs = host.prefs();
        showControlButtonsChoiceDialog(
                host,
                host.tr("Размер кнопок", "Button size"),
                host.tr("Выбери размер кнопок управления музыкой.", "Choose the size of media control buttons."),
                new String[]{host.tr("Маленькие", "Small"), host.tr("Средние", "Medium"), host.tr("Крупные", "Large")},
                new int[]{Prefs.CONTROLS_SIZE_SMALL, Prefs.CONTROLS_SIZE_MEDIUM, Prefs.CONTROLS_SIZE_LARGE},
                prefs.controlsSize(),
                prefs::setControlsSize);
    }

    static void showControlButtonsShapeDialog(MainActivity host) {
        Prefs prefs = host.prefs();
        showControlButtonsChoiceDialog(
                host,
                host.tr("Форма кнопок", "Button shape"),
                host.tr("Выбери форму и рамку кнопок управления.", "Choose the shape and border style of control buttons."),
                new String[]{host.tr("Круглые", "Round"), host.tr("Прямоугольные", "Rectangular"), host.tr("Квадратные", "Square"), host.tr("Без рамок", "Borderless")},
                new int[]{Prefs.CONTROLS_SHAPE_ROUND, Prefs.CONTROLS_SHAPE_RECT, Prefs.CONTROLS_SHAPE_SQUARE, Prefs.CONTROLS_SHAPE_BORDERLESS},
                prefs.controlsShape(),
                prefs::setControlsShape);
    }

    static void showControlButtonsSpacingDialog(MainActivity host) {
        Prefs prefs = host.prefs();
        showControlButtonsChoiceDialog(
                host,
                host.tr("Расстояние между кнопками", "Button spacing"),
                host.tr("Выбери, насколько кнопки должны быть разнесены друг от друга.", "Choose how far apart the buttons should be."),
                new String[]{host.tr("Компактно", "Compact"), host.tr("Обычно", "Normal"), host.tr("Шире", "Wide")},
                new int[]{Prefs.CONTROLS_SPACING_COMPACT, Prefs.CONTROLS_SPACING_NORMAL, Prefs.CONTROLS_SPACING_WIDE},
                prefs.controlsSpacing(),
                prefs::setControlsSpacing);
    }

    static void showControlButtonsChoiceDialog(MainActivity host, String title, String subtitle, String[] labels, int[] values, int selected, IntSetter setter) {
        Prefs prefs = host.prefs();
        final Dialog dialog = host.fullDialog();
        LinearLayout outer = host.dialogRoot();
        dialog.setContentView(outer);
        outer.addView(host.tv(title, 24, MainActivity.TEXT, Typeface.BOLD, android.view.Gravity.CENTER), host.matchWrap());
        outer.addView(host.tv(subtitle, 14, MainActivity.MUTED, Typeface.NORMAL, android.view.Gravity.CENTER), host.matchWrap());
        host.space(outer, 12);

        ScrollView sv = new ScrollView(host);
        UiStyleHelper.styleScrollView(sv);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(box, 0, 0, 0, 18);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        ArrayList<RadioButton> radios = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            final int value = values[i];
            RadioButton rb = new RadioButton(host);
            rb.setText(labels[i]);
            rb.setTextColor(MainActivity.TEXT);
            rb.setTextSize(16);
            rb.setButtonTintList(android.content.res.ColorStateList.valueOf(prefs.accentColor()));
            rb.setChecked(value == selected);
            rb.setBackground(UiStyleHelper.choiceBg(host, 18, value == selected, prefs.accentColor()));
            Ui.pad(rb, 14, 12, 14, 12);
            rb.setOnClickListener(v -> {
                setter.set(value);
                TrackOverlayManager.refresh(host);
                for (int j = 0; j < radios.size(); j++) {
                    boolean isSelected = radios.get(j) == rb;
                    radios.get(j).setChecked(isSelected);
                    radios.get(j).setBackground(UiStyleHelper.choiceBg(host, 18, isSelected, prefs.accentColor()));
                }
            });
            radios.add(rb);
            box.addView(rb, host.smallGapLp());
        }
        box.addView(host.previewButton(host.tr("Проверить окно", "Preview window"), v -> TrackOverlayManager.test(host)), host.btnLp());
        outer.addView(host.secondaryButton(host.tr("Готово", "Done"), v -> dialog.dismiss()), host.btnLp());
        dialog.show();
        host.fitDialog(dialog, true);
    }
}
