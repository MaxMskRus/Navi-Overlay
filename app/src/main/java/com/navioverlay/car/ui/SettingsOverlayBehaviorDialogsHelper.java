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

final class SettingsOverlayBehaviorDialogsHelper {
    private SettingsOverlayBehaviorDialogsHelper() {}

    static void showPositionDialog(MainActivity host) {
        Prefs prefs = host.prefs();
        final Dialog dialog = host.fullDialog();
        LinearLayout outer = host.dialogRoot();
        dialog.setContentView(outer);
        outer.addView(host.tv(host.tr("Положение окна", "Window position"), 24, MainActivity.TEXT, Typeface.BOLD, android.view.Gravity.CENTER), host.matchWrap());
        outer.addView(host.tv(host.tr("Выбери стандартное положение окна. Изменение применяется сразу.", "Choose a standard window position. Changes apply immediately."), 14, MainActivity.MUTED, Typeface.NORMAL, android.view.Gravity.CENTER), host.matchWrap());
        host.space(outer, 12);

        ScrollView sv = new ScrollView(host);
        UiStyleHelper.styleScrollView(sv);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(box, 0, 0, 0, 18);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        String[] labels = new String[]{
                host.tr("Верх слева", "Top left"),
                host.tr("Верх по центру", "Top center"),
                host.tr("Верх справа", "Top right"),
                host.tr("Между верхом и центром слева", "Upper middle left"),
                host.tr("Между верхом и центром по центру", "Upper middle center"),
                host.tr("Между верхом и центром справа", "Upper middle right"),
                host.tr("По центру слева", "Middle left"),
                host.tr("Центр", "Center"),
                host.tr("По центру справа", "Middle right"),
                host.tr("Между центром и низом слева", "Lower middle left"),
                host.tr("Между центром и низом по центру", "Lower middle center"),
                host.tr("Между центром и низом справа", "Lower middle right"),
                host.tr("Низ слева", "Bottom left"),
                host.tr("Низ по центру", "Bottom center"),
                host.tr("Низ справа", "Bottom right")
        };
        int[] positionValues = new int[]{0, 1, 2, 7, 8, 9, 10, 3, 11, 12, 13, 14, 4, 5, 6};
        ArrayList<RadioButton> radios = new ArrayList<>();
        int selected = prefs.selectedPosition();

        for (int i = 0; i < labels.length; i++) {
            final int positionIndex = positionValues[i];
            RadioButton rb = new RadioButton(host);
            rb.setText(labels[i]);
            rb.setTextColor(MainActivity.TEXT);
            rb.setTextSize(16);
            rb.setButtonTintList(android.content.res.ColorStateList.valueOf(prefs.accentColor()));
            rb.setChecked(positionIndex == selected);
            rb.setBackground(UiStyleHelper.choiceBg(host, 18, positionIndex == selected, prefs.accentColor()));
            Ui.pad(rb, 14, 12, 14, 12);
            rb.setOnClickListener(v -> {
                prefs.setPosition(positionIndex);
                TrackOverlayManager.refresh(host);
                for (int j = 0; j < radios.size(); j++) {
                    boolean isSelected = positionValues[j] == positionIndex;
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

    static void showReverseBehaviorDialog(MainActivity host) {
        Prefs prefs = host.prefs();
        final Dialog dialog = host.fullDialog();
        LinearLayout outer = host.dialogRoot();
        dialog.setContentView(outer);
        outer.addView(host.tv(host.tr("Поведение окна при заднем ходе", "Window behavior on reverse"), 24, MainActivity.TEXT, Typeface.BOLD, android.view.Gravity.CENTER), host.matchWrap());
        outer.addView(host.tv(host.tr("Выбери, как долго держать окно скрытым после срабатывания заднего хода.", "Choose how long the window should stay hidden after reverse camera is detected."), 14, MainActivity.MUTED, Typeface.NORMAL, android.view.Gravity.CENTER), host.matchWrap());
        host.space(outer, 12);

        ScrollView sv = new ScrollView(host);
        UiStyleHelper.styleScrollView(sv);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(box, 0, 0, 0, 18);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        String[] labels = new String[]{
                host.tr("Стандартная логика приложения", "Default app logic"),
                host.tr("Скрывать, пока навигатор снова не выйдет на экран", "Hide until navigation returns to the screen"),
                host.tr("Скрывать на 30 секунд", "Hide for 30 seconds"),
                host.tr("Скрывать, пока не появится навигатор или новый трек", "Hide until navigation or a new track appears"),
                host.tr("Скрывать, пока не появится обычный экран", "Hide until a regular screen appears"),
                host.tr("Делать окно невидимым до возврата обычного экрана", "Make the window invisible until a regular screen returns")
        };
        int[] values = new int[]{
                Prefs.REVERSE_BEHAVIOR_DEFAULT,
                Prefs.REVERSE_BEHAVIOR_UNTIL_NAVIGATOR,
                Prefs.REVERSE_BEHAVIOR_30S,
                Prefs.REVERSE_BEHAVIOR_UNTIL_NAVIGATOR_OR_TRACK,
                Prefs.REVERSE_BEHAVIOR_UNTIL_STABLE_SCREEN,
                Prefs.REVERSE_BEHAVIOR_INVISIBLE_UNTIL_EXIT
        };
        ArrayList<RadioButton> radios = new ArrayList<>();
        int selected = prefs.reverseBehavior();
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
                prefs.setReverseBehavior(value);
                for (int j = 0; j < radios.size(); j++) {
                    boolean isSelected = radios.get(j) == rb;
                    radios.get(j).setChecked(isSelected);
                    radios.get(j).setBackground(UiStyleHelper.choiceBg(host, 18, isSelected, prefs.accentColor()));
                }
            });
            radios.add(rb);
            box.addView(rb, host.smallGapLp());
        }
        outer.addView(host.secondaryButton(host.tr("Готово", "Done"), v -> dialog.dismiss()), host.btnLp());
        dialog.show();
        host.fitDialog(dialog, true);
    }

    static void showDesignPresetDialog(MainActivity host) {
        Prefs prefs = host.prefs();
        final Dialog dialog = host.fullDialog();
        LinearLayout outer = host.dialogRoot();
        dialog.setContentView(outer);
        outer.addView(host.tv(host.tr("Пресет дизайна", "Design preset"), 24, MainActivity.TEXT, Typeface.BOLD, android.view.Gravity.CENTER), host.matchWrap());
        outer.addView(host.tv(host.tr("Выбери готовый стиль формы и оформления overlay. Изменение применяется сразу.", "Choose a ready-made overlay shape and style. Changes apply immediately."), 14, MainActivity.MUTED, Typeface.NORMAL, android.view.Gravity.CENTER), host.matchWrap());
        host.space(outer, 12);

        ScrollView sv = new ScrollView(host);
        UiStyleHelper.styleScrollView(sv);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        Ui.pad(box, 0, 0, 0, 18);
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        String[] names = new String[]{
                host.tr("Classic — как сейчас", "Classic — current look"),
                host.tr("Glass — стеклянная карточка", "Glass — glass card"),
                host.tr("Minimal — тонкая тёмная плашка", "Minimal — slim dark plate"),
                host.tr("Car UI — авто-стиль", "Car UI — automotive style"),
                host.tr("Soft — мягкая карточка", "Soft — soft card"),
                host.tr("Contrast — контрастный стиль", "Contrast — contrast style"),
                host.tr("Capsule — капсульная форма", "Capsule — capsule shape"),
                host.tr("Premium — плотный тёмный стиль", "Premium — dense dark style"),
                host.tr("Orbit — круглый стиль", "Orbit — round style")
        };
        int[] values = new int[]{0, 2, 1, 3, 4, 5, 6, 7, 9};
        ArrayList<RadioButton> radios = new ArrayList<>();
        int selected = prefs.designPreset();

        for (int i = 0; i < names.length; i++) {
            final int presetIndex = values[i];
            RadioButton rb = new RadioButton(host);
            rb.setText(names[i]);
            rb.setTextColor(MainActivity.TEXT);
            rb.setTextSize(16);
            rb.setButtonTintList(android.content.res.ColorStateList.valueOf(prefs.accentColor()));
            rb.setChecked(presetIndex == selected);
            rb.setBackground(UiStyleHelper.choiceBg(host, 18, presetIndex == selected, prefs.accentColor()));
            Ui.pad(rb, 14, 12, 14, 12);
            rb.setOnClickListener(v -> {
                prefs.setDesignPreset(presetIndex);
                TrackOverlayManager.refresh(host);
                for (int j = 0; j < radios.size(); j++) {
                    boolean isSelected = values[j] == presetIndex;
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
