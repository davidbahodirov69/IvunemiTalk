package org.telegram.ui;

import android.content.SharedPreferences;
import android.widget.LinearLayout;

import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.AlertDialog;

public class DGramSettingsActivity extends RosePage {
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
            input.setHint("#EC86B1");
            input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(7)});
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(DGramPalette.LABELS[i]).setView(input)
                    .setPositiveButton("Применить", (d, which) -> {
                        String value = input.getText().toString().trim();
                        if (!value.matches("#?[0-9a-fA-F]{6}")) {
                            android.widget.Toast.makeText(getParentActivity(), "Введи шесть цифр или букв от A до F", android.widget.Toast.LENGTH_SHORT).show();
                            return;
                        }
                        DGramPalette.save(i, value.startsWith("#") ? value : "#" + value);
                        applyRose();
                    }).setNegativeButton("Отмена", null).create());
        }).create());
    }

    public static boolean leftButtons() { return prefs().getBoolean("dgram.leftButtons", false); }

    private void applyRose() {
        org.telegram.ui.ActionBar.Theme.switchThemeWithReveal(org.telegram.ui.ActionBar.Theme.getTheme("DGram"), org.telegram.ui.ActionBar.Theme.isCurrentThemeNight(), -1, null);
    }

    private boolean fingerprintAvailable() {
        android.app.Activity activity = getParentActivity();
        if (activity == null) return false;
        try {
            return org.telegram.messenger.AndroidUtilities.isKeyguardSecure()
                && activity.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_FINGERPRINT)
                && androidx.biometric.BiometricManager.from(activity).canAuthenticate(
                    androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
                && org.telegram.messenger.support.fingerprint.FingerprintManagerCompat.from(activity).hasEnrolledFingerprints();
        } catch (RuntimeException unavailable) { return false; }
    }

    private void changeBiometrics() {
        if (SharedConfig.passcodeHash.isEmpty()) {
            presentFragment(PasscodeActivity.determineOpenFragment());
            return;
        }
        boolean enable = !SharedConfig.useFingerprintLock;
        PasscodeActivity gate = new PasscodeActivity(PasscodeActivity.TYPE_ENTER_CODE_TO_MANAGE_SETTINGS);
        gate.setOnEnteredCode(() -> {
            if (SharedConfig.passcodeHash.isEmpty() || (enable && !fingerprintAvailable())) return;
            SharedConfig.useFingerprintLock = enable;
            SharedConfig.saveConfig();
            if (enable) org.telegram.messenger.FingerprintController.checkKeyReady();
            if (body != null) populate();
        });
        presentFragment(gate);
    }

    @Override public void onResume() {
        super.onResume();
        if (body != null) populate();
    }
    @Override String title() { return "Настройки DGram"; }
    @Override void populate() {
        body.removeAllViews();
        brand(card(null), "Black Rose");
        LinearLayout design = card("Оформление");
        row(design, "Палитра DGram", "Фон, панели, акценты и текст", null, this::editPalette);
        row(design, "Темы, фон и скругления", null, null, () -> select(1));
        row(design, "Кнопки чатов слева", null, leftButtons(), () -> select(11));
        row(design, "Анимации переходов", null, SharedConfig.animationsEnabled(), () -> select(2));
        row(design, "Главный экран", "Вкладки, папки, аватарки и кнопки", null, () -> select(3));
        row(design, "Вернуть Black Rose", "Сбросить шесть цветов палитры", null, () ->
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Восстановить цвета Black Rose?")
            .setPositiveButton("Восстановить",(d,w)->{DGramPalette.reset(); applyRose();})
            .setNegativeButton("Отмена",null).create()));
        LinearLayout media = card("Качество медиа");
        row(media, "Фото без сжатия", "Как файл, когда это разрешено", originalPhotos(), () -> select(6));
        row(media, "Видеосообщения", "Разрешение, частота и битрейт", null, () -> select(4));
        row(media, "Голосовые", "Запись и шумоподавление", null, () -> select(5));
        row(media, "Сжатие видео", VIDEO[videoPreset()], null, () -> select(7));
        LinearLayout chats = card("Переписка");
        row(chats, "DGram Translate", "Языки и загруженные пакеты", null, () -> presentFragment(new DGramLanguages(currentAccount,0)));
        row(chats, "Локальный перевод", "Перевод на устройстве. Загрузка пакетов по Wi-Fi", localTranslation(), () -> select(8));
        row(chats, "Скрытые чаты", "Код приложения защищает список только на этом устройстве", null, () -> select(9));
        LinearLayout lock = card("Защита DGram");
        boolean hasCode = !SharedConfig.passcodeHash.isEmpty();
        row(lock, "Код приложения", hasCode ? "Изменить код или время автоблокировки" : "Создать PIN или пароль",
            null, () -> presentFragment(PasscodeActivity.determineOpenFragment()));
        if (!hasCode) {
            row(lock, "Отпечаток пальца", "Сначала создайте резервный код приложения", null, this::changeBiometrics);
        } else {
            if (fingerprintAvailable()) {
                row(lock, "Отпечаток пальца", "Локальная разблокировка через Android",
                    SharedConfig.useFingerprintLock, this::changeBiometrics);
            } else {
                row(lock, "Отпечаток недоступен", "Проверьте блокировку экрана и регистрацию отпечатка в Android", null, null);
            }
            if (getParentActivity() instanceof LaunchActivity) {
                row(lock, "Заблокировать сейчас", null, null, () -> {
                    if (!SharedConfig.passcodeHash.isEmpty() && getParentActivity() instanceof LaunchActivity) {
                        ((LaunchActivity)getParentActivity()).showPasscodeActivity(SharedConfig.useFingerprintLock, false, -1, -1, null, null);
                    }
                });
            }
        }
        LinearLayout info = card("Приложение");
        row(info, "Обновления DGram", "Версии и установка", null, () -> presentFragment(new DGramUpdates()));
        row(info, "О DGram", "Неофициальный клиент Telegram", null, () -> {
            try {
                android.app.Activity a=getParentActivity();
                android.content.pm.PackageInfo p=a.getPackageManager().getPackageInfo(a.getPackageName(),0);
                showDialog(new AlertDialog.Builder(a).setTitle("DGram").setMessage("Неофициальный клиент Telegram\nВерсия "+p.versionName+" ("+p.versionCode+")\nTelegram for Android · GNU GPL v2 или новее")
                    .setPositiveButton("Закрыть", null).create());
            } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
        });
    }

    private void select(int id) {
        switch (id) {
            case 11: prefs().edit().putBoolean("dgram.leftButtons", !leftButtons()).apply(); break;
            case 1: presentFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC)); break;
            case 2:
                boolean enabled = !SharedConfig.animationsEnabled();
                prefs().edit().putBoolean("view_animations", enabled).apply();
                SharedConfig.setAnimationsEnabled(enabled);
                break;
            case 3: presentFragment(new DGramNavigation()); break;
            case 4: presentFragment(new RoundVideoSettingsActivity()); break;
            case 5: presentFragment(new AudioRecorderSettingsActivity()); break;
            case 6: prefs().edit().putBoolean("dgram.originalPhotos", !originalPhotos()).apply(); break;
            case 7:
                showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Сжатие видео").setItems(VIDEO, (dialog, index) -> {
                    prefs().edit().putInt("dgram.video", index).apply();
                    populate();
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
        populate();
    }
}
