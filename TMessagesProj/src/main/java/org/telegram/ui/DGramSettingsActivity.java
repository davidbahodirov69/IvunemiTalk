package org.telegram.ui;

import android.content.SharedPreferences;
import android.view.View;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import java.util.ArrayList;

public class DGramSettingsActivity extends UniversalFragment {
    private static final String[] VIDEO = {"Автоматически", "Компактное", "Сбалансированное", "Максимальное"};
    private static SharedPreferences prefs() { return MessagesController.getGlobalMainSettings(); }
    public static boolean originalPhotos() { return prefs().getBoolean("dgram.originalPhotos", true); }
    public static boolean localTranslation() { return prefs().getBoolean("dgram.localTranslation", true); }
    public static int videoPreset() { return Math.max(0, Math.min(VIDEO.length - 1, prefs().getInt("dgram.video", 0))); }
    public static boolean canSendOriginal(MediaController.PhotoEntry photo) {
        return !photo.isVideo && !photo.isLivePhoto() && photo.ttl == 0 && !photo.hasSpoiler && photo.starsAmount == 0 && photo.path != null;
    }

    private void editPalette() {
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Палитра DGram").setItems(DGramPalette.LABELS, (dialog, i) -> {
            android.widget.EditText input = new android.widget.EditText(getParentActivity());
            input.setSingleLine(true);
            input.setText(DGramPalette.color(i));
            input.selectAll();
            input.setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogTextBlack));
            input.setHint("#FF85B3");
            input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(7)});
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(DGramPalette.LABELS[i]).setView(input)
                    .setPositiveButton("Применить", (d, which) -> {
                        String value = input.getText().toString().trim();
                        if (!value.matches("#?[0-9a-fA-F]{6}")) {
                            android.widget.Toast.makeText(getParentActivity(), "Введи шесть цифр или букв от A до F", android.widget.Toast.LENGTH_SHORT).show();
                            return;
                        }
                        DGramPalette.save(i, value.startsWith("#") ? value : "#" + value);
                        org.telegram.ui.ActionBar.Theme.switchThemeWithReveal(org.telegram.ui.ActionBar.Theme.getTheme("DGram"), org.telegram.ui.ActionBar.Theme.isCurrentThemeNight(), -1, null);
                    }).setNegativeButton("Отмена", null).create());
        }).create());
    }

    public static boolean leftButtons() { return prefs().getBoolean("dgram.leftButtons", false); }

    @Override protected CharSequence getTitle() { return "Настройки DGram"; }
    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader("Внешний вид"));
        items.add(UItem.asButton(10, "Палитра DGram"));
        items.add(UItem.asCheck(11, "Кнопки чатов слева").setChecked(leftButtons()));
        items.add(UItem.asButton(1, "Цвета, темы, фон и скругления"));
        items.add(UItem.asCheck(2, "Анимации переходов").setChecked(SharedConfig.animationsEnabled()));
        items.add(UItem.asButton(3, "Вкладки, порядок и папки"));
        items.add(UItem.asHeader("Медиа"));
        items.add(UItem.asButton(4, "Качество кружков"));
        items.add(UItem.asButton(5, "Голос и шумоподавление"));
        items.add(UItem.asCheck(6, "Фото как файл по умолчанию").setChecked(originalPhotos()));
        items.add(UItem.asButton(7, "Сжатие видео", VIDEO[videoPreset()]));
        items.add(UItem.asHeader("Переписка"));
        items.add(UItem.asCheck(8, "Перевод сообщений на устройстве").setChecked(localTranslation()));
        items.add(UItem.asShadow("Для первого перевода языковой пары понадобится интернет, чтобы скачать модель."));
        items.add(UItem.asButton(9, "Скрытые чаты под кодом"));
    }
    @Override protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case 10: editPalette(); break;
            case 11: prefs().edit().putBoolean("dgram.leftButtons", !leftButtons()).apply(); break;
            case 1: presentFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC)); break;
            case 2:
                boolean enabled = !SharedConfig.animationsEnabled();
                prefs().edit().putBoolean("view_animations", enabled).apply();
                SharedConfig.setAnimationsEnabled(enabled);
                break;
            case 3: presentFragment(new FiltersSetupActivity()); break;
            case 4: presentFragment(new RoundVideoSettingsActivity()); break;
            case 5: presentFragment(new AudioRecorderSettingsActivity()); break;
            case 6: prefs().edit().putBoolean("dgram.originalPhotos", !originalPhotos()).apply(); break;
            case 7:
                showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Сжатие видео").setItems(VIDEO, (dialog, index) -> {
                    prefs().edit().putInt("dgram.video", index).apply();
                    listView.adapter.update(false);
                }).create());
                break;
            case 8: prefs().edit().putBoolean("dgram.localTranslation", !localTranslation()).apply(); break;
            case 9:
                if (SharedConfig.passcodeHash.isEmpty()) {
                    presentFragment(PasscodeActivity.determineOpenFragment());
                } else {
                    PasscodeActivity gate = new PasscodeActivity(PasscodeActivity.TYPE_ENTER_CODE_TO_MANAGE_SETTINGS);
                    gate.setOnEnteredCode(() -> presentFragment(new DGramVaultActivity()));
                    presentFragment(gate);
                }
                break;
        }
        listView.adapter.update(false);
    }
    @Override protected boolean onLongClick(UItem item, View view, int position, float x, float y) { return false; }
}
