package org.telegram.ui;

import android.content.SharedPreferences;
import android.widget.LinearLayout;
import org.telegram.tgnet.ConnectionsManager;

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
    private String query="";
    private final java.util.LinkedHashMap<LinearLayout,android.view.View> sections=new java.util.LinkedHashMap<>();
    private LinearLayout section(String title){
        LinearLayout result=card(title);
        sections.put(result,body.getChildAt(body.getChildCount()-2));
        return result;
    }
    private static String normalize(String s){
        return s.toLowerCase(java.util.Locale.ROOT).replace('ё','е').trim();
    }
    private void filterSettings(){
        int visible=0;
        for(LinearLayout group:sections.keySet()){
            android.widget.TextView heading=(android.widget.TextView)sections.get(group);
            String prefix=normalize(heading.getText().toString());
            int count=0;
            android.view.View divider=null;
            for(int i=0;i<group.getChildCount();i++){
                android.view.View item=group.getChildAt(i);
                if(!(item instanceof LinearLayout)){divider=item;divider.setVisibility(android.view.View.GONE);continue;}
                LinearLayout labels=(LinearLayout)((LinearLayout)item).getChildAt(0);
                StringBuilder entry=new StringBuilder(prefix);
                for(int n=0;n<labels.getChildCount();n++)entry.append(' ').append(((android.widget.TextView)labels.getChildAt(n)).getText());
                if(item.getTag() instanceof String)entry.append(' ').append(item.getTag());
                String haystack=normalize(entry.toString());
                boolean match=true;
                for(String token:normalize(query).split("\\s+"))if(!haystack.contains(token)){match=false;break;}
                item.setVisibility(match?android.view.View.VISIBLE:android.view.View.GONE);
                if(match){
                    if(count++>0 && divider!=null)divider.setVisibility(android.view.View.VISIBLE);
                    visible++;
                }
                divider=null;
            }
            group.setVisibility(count>0?android.view.View.VISIBLE:android.view.View.GONE);
            heading.setVisibility(group.getVisibility());
        }
        empty.setVisibility(visible==0?android.view.View.VISIBLE:android.view.View.GONE);
    }
    private android.widget.TextView empty;
    public static boolean compactBotMenu(){return flag("compactBot",true);}
    static int counterMode(){
        int mode=prefs().getInt("dgram.counterMode",flag("hideChatCounter",false)?2:0);
        return mode>=0 && mode<3?mode:0;
    }
    public static boolean flag(String name,boolean fallback){return prefs().getBoolean("dgram."+name,fallback);}
    public static String editedLabel(String normal){
        if(flag("editPen",false))return "✎";
        String value=prefs().getString("dgram.editLabel","");
        return value.isEmpty()?normal:value;
    }
    private void chooseEditLabel(){
        android.widget.EditText input=new android.widget.EditText(body.getContext());
        input.setSingleLine();
        input.setTextColor(ink);input.setHintTextColor(muted);
        input.setHint("До 10 знаков");
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(10)});
        input.setText(prefs().getString("dgram.editLabel",""));
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Подпись правки").setView(input)
            .setNegativeButton("Отмена",null)
            .setNeutralButton("Сбросить",(d,i)->{
                prefs().edit().remove("dgram.editLabel").remove("dgram.editPen").apply();populate();
            }).setPositiveButton("Применить",(d,i)->{
                String label=input.getText().toString().replaceAll("[\\p{Cc}\\p{Cf}]","").trim();
                prefs().edit().putString("dgram.editLabel",label).putBoolean("dgram.editPen",false).apply();
                populate();
            }).create());
    }
    public static int decoration(){return Math.max(0,Math.min(3,prefs().getInt("dgram.decoration",0)));}
    static final String[] DOUBLE_ACTIONS={"Выключено","Быстрая реакция","Ответить"};
    static int doubleAction(String name){
        int n=prefs().getInt("dgram."+name+".action",flag(name,true)?1:0);
        return n>=0 && n<DOUBLE_ACTIONS.length?n:1;
    }
    private void doubleChoice(LinearLayout group,String label,String name){
        row(group,label,DOUBLE_ACTIONS[doubleAction(name)],null,()->showDialog(new AlertDialog.Builder(getParentActivity())
            .setTitle(label).setItems(DOUBLE_ACTIONS,(d,i)->{
                prefs().edit().putInt("dgram."+name+".action",i).putBoolean("dgram."+name,i!=0).apply();
                populate();
            }).create()));
    }
    private void toggle(LinearLayout group,String label,String hint,String key,boolean fallback){
        boolean checked=flag(key,fallback);
        row(group,label,hint,checked,()->{prefs().edit().putBoolean("dgram."+key,!checked).apply();populate();});
    }
    @Override void populate() {
        body.removeAllViews();
        sections.clear();
        android.widget.EditText search=new android.widget.EditText(body.getContext());
        search.setHint("Поиск по настройкам DGram");
        search.setSingleLine();
        search.setTextColor(ink);
        search.setHintTextColor(muted);
        search.setText(query);
        search.setSelection(query.length());
        search.setSaveEnabled(false);
        search.setPadding(org.telegram.messenger.AndroidUtilities.dp(16),org.telegram.messenger.AndroidUtilities.dp(12),org.telegram.messenger.AndroidUtilities.dp(16),org.telegram.messenger.AndroidUtilities.dp(12));
        card(null).addView(search,-1,-2);
        empty=label("Настройки не найдены",15,muted,false);
        body.addView(empty);
        LinearLayout design=section("Внешний вид");
        toggle(design,"Системный жирный шрифт","Вместо среднего начертания в настройках DGram","systemBold",false);
        String[] events={"По календарю","Снег","Фейерверк","Без украшений"};
        int event=decoration();
        row(design,"Праздничное оформление",events[event],null,()->showDialog(new AlertDialog.Builder(getParentActivity())
            .setTitle("Эффект над списком чатов").setItems(events,(d,i)->{
                prefs().edit().putInt("dgram.decoration",i).apply();populate();
            }).create()));
        toggle(design,"Заголовок «Чаты»","Вместо DGram после открытия главного экрана","chatsTitle",false);
        row(design,"Одна колонка на планшете","Для планшетного режима после перезапуска",SharedConfig.forceDisableTabletMode,()->{
            SharedConfig.toggleForceDisableTabletMode();populate();
        });
        toggle(design,"Только значки вкладок","Скрывает подписи нижней панели","iconsOnly",false);
        toggle(design,"Разделители DGram","Линии между строками настроек DGram","dividers",true);
        toggle(design,"Скрыть статус в заголовке","Эмодзи или звезда над списком чатов","hideTitleStatus",false);
        LinearLayout lock=section("Конфиденциальность");
        final long owner=getUserConfig().getClientUserId();
        boolean direct=ConnectionsManager.temporaryDirect(currentAccount);
        if(direct || ConnectionsManager.canExcludeProxy()){
            row(lock,"Исключение прокси для этого аккаунта","Прямое соединение Telegram до смены прокси, выхода или перезапуска процесса",direct,()->{
                if(direct){
                    ConnectionsManager.changeTemporaryDirect(currentAccount,owner,false,0L);
                    populate();
                    return;
                }
                final long revisionAtPrompt=ConnectionsManager.proxyRevision();
                showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Подключаться без прокси?")
                    .setMessage("Telegram увидит IP прямого соединения этого аккаунта. Остальные аккаунты сохранят свой маршрут. Исключение касается соединений MTProto.")
                    .setNegativeButton("Отмена",null).setPositiveButton("Подключиться напрямую",(d,i)->{
                        if(isPaused() || SharedConfig.appLocked || SharedConfig.isWaitingForPasscodeEnter)return;
                        if(!ConnectionsManager.changeTemporaryDirect(currentAccount,owner,true,revisionAtPrompt))
                            android.widget.Toast.makeText(body.getContext(),"Настройки изменились",android.widget.Toast.LENGTH_SHORT).show();
                        populate();
                    }).create());
            });
        }
        row(lock,"Прокси Telegram","Список серверов и параметры подключения",null,()->presentFragment(new ProxyListActivity()));
        toggle(lock,"ID и дата-центр фото","Добавляет в меню профиля сведения из локального кэша","showIdAndDc",false);
        toggle(lock,"Скрывать мой номер","В шапке настроек и строке телефона своего профиля. Не меняет видимость в Telegram.","hidePhoneNumber",false);
        LinearLayout dialogs=section("Чаты");
        toggle(dialogs,"Плавающая кнопка нового чата","Вместо кнопки в заголовке главного экрана","floatingCompose",false);
        toggle(dialogs,"Поиск в меню","Переносит кнопку поиска с главного экрана в меню ⋮","menuSearch",false);
        toggle(dialogs,"Широкие публикации каналов","Штатная компактная разметка входящих публикаций после открытия канала","wideChannel",false);
        toggle(dialogs,"Боковая панель тем","В форумах с вкладками вместо полосы вкладок при открытии","topicPanel",false);
        toggle(dialogs,"Ограничить повторные диакритические знаки","В превью списка чатов, после четырёх знаков подряд","filterZalgo",false);
        row(dialogs,"Подпись правки",editedLabel("По умолчанию"),null,this::chooseEditLabel);
        toggle(dialogs,"Карандаш вместо «изменено»","В подписи времени сообщения","editPen",false);
        toggle(dialogs,"Скрыть стрелку пересылки","Рядом с сообщением","noShare",false);
        toggle(dialogs,"Компактные стикеры","75 % обычного размера, кроме эмодзи и кубиков","smallSticker",false);
        toggle(dialogs,"Скрыть реакции в каналах","Для записей в ленте канала","hideChannel",false);
        toggle(dialogs,"Скрыть реакции в группах","Включая супергруппы","hideGroup",false);
        toggle(dialogs,"Скрыть реакции в личных чатах","Метки в Избранном сохраняются","hidePrivate",false);
        toggle(dialogs,"Запятая после упоминания","При выборе собеседника в начале сообщения","commaMention",false);
        toggle(dialogs,"Приветственный стикер","В пустой переписке при открытии чата","greetings",true);
        LinearLayout vault=section("Скрытые папки");
        LinearLayout chats=section("Переводчик");
        LinearLayout media=section("Медиа");
        toggle(media,"Анимация обложки","Плавное изменение масштаба при воспроизведении музыки","musicMotion",false);
        row(media,"Текст песни LRC","Удерживайте имя исполнителя в плеере и вставьте текст с отметками времени. Хранится до смены трека или закрытия плеера.",null,null);
        toggle(media,"Частицы вдоль шкалы","Движутся при воспроизведении музыки. Отключаются при экономии DGram","musicDots",false);
        toggle(media,"Цвет шкалы из обложки","В музыкальном плеере при загрузке изображения","artColor",false);
        toggle(media,"Скруглённые обложки","В музыкальном плеере с широкой шкалой","roundArtwork",false);
        LinearLayout gestures=section("Жесты");
        String[] swipeActions={"Закрепить","Прочитать","Архив","Отключить звук","Удалить","Папки"};
        int swipeIndex=SharedConfig.getChatSwipeAction(currentAccount);
        row(gestures,"Свайп по строке чата",swipeIndex>=0 && swipeIndex<swipeActions.length?swipeActions[swipeIndex]:"По умолчанию",null,()->{
            String[] choices=getMessagesController().getDialogFilters().isEmpty()?java.util.Arrays.copyOf(swipeActions,5):swipeActions;
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Действие при свайпе").setItems(choices,(d,i)->{
                SharedConfig.updateChatListSwipeSetting(i);
                populate();
            }).create());
        });
        toggle(gestures,"Отключить свайп в архиве","Для возврата используйте меню выделения","lockArchiveSwipe",false);
        toggle(gestures,"Переход к следующей теме","Потянуть вверх в конце темы","nextTopic",true);
        toggle(gestures,"Переход к следующему каналу","Потянуть вверх в конце канала","nextChannel",true);
        LinearLayout animation=section("Анимации");
        LinearLayout performance=section("Производительность");
        SharedPreferences push=MessagesController.getGlobalNotificationsSettings();
        boolean keep=push.getBoolean("pushService",MessagesController.getMainSettings(org.telegram.messenger.UserConfig.selectedAccount)
            .getBoolean("keepAliveService",false));
        row(performance,"Фоновая служба уведомлений","Общая настройка Telegram. Android может ограничивать работу в фоне.",keep,()->{
            push.edit().putBoolean("pushService",!keep).apply();
            org.telegram.messenger.ApplicationLoader.startPushService();
            populate();
        });
        row(performance,"Закрыть окно DGram","Убрать из недавних приложений. Фоновые службы продолжат работу.",null,()->{
            if(getParentActivity()==null)return;
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Закрыть окно DGram?")
                .setMessage("Завершите запись и сохраните несохранённые изменения перед закрытием.")
                .setNegativeButton("Отмена",null).setPositiveButton("Закрыть",(d,i)->{
                    if(getParentActivity()!=null)getParentActivity().finishAndRemoveTask();
                }).create());
        });
        LinearLayout info=section("Дополнительные функции");
        int revision=2;
        boolean fresh=flag("markNew",true) && prefs().getInt("dgram.seenRevision",0)<revision;
        row(info,fresh?"Что нового в DGram · Новое":"Что нового в DGram","Vault, прокси, фильтры и музыка",null,()->{
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Что нового")
                .setMessage("Vault открывает чат по нажатию. Удерживайте строку для переноса.\n\nВ разделе Конфиденциальность при активном прокси доступно временное исключение для текущего аккаунта.\n\nФильтр сообщений поддерживает шаблоны. Для текста песни LRC удерживайте имя исполнителя в плеере.")
                .setPositiveButton("Понятно",(d,i)->{
                    prefs().edit().putInt("dgram.seenRevision",revision).apply();
                    populate();
                }).create());
        });
        toggle(info,"Отмечать новинки","Пометка до прочтения списка изменений","markNew",true);
        row(info,"Экспорт в TXT или JSON","Выделите до 100 сообщений и удерживайте кнопку копирования. Файл будет доступен вне DGram.",null,null);
        toggle(info,"Авторы сообщений","Добавлять имена в экспортируемый текст","exportAuthors",false);
        toggle(info,"Время в файле","Дата, время и смещение часового пояса","exportTime",false);
        toggle(info,"Источник сообщений","Включать ID чата в файл","exportSource",false);
        toggle(info,"Отметка DGram","Добавлять название клиента в экспорт","exportMark",false);
        SharedPreferences alerts=MessagesController.getNotificationsSettings(currentAccount);
        boolean vibration=alerts.getBoolean("EnableInAppVibrate",true);
        row(info,"Вибрация внутри приложения","Для текущего аккаунта с учётом настроек Android",vibration,()->{
            alerts.edit().putBoolean("EnableInAppVibrate",!vibration).apply();
            populate();
        });
        row(dialogs,"Папки","Создание, название, значок, цвет и порядок",null,()->presentFragment(new DGramFolders(null)));
        toggle(dialogs,"Компактная кнопка бота","Оставляет значок меню вместо широкой надписи у поля ввода","compactBot",true);
        row(dialogs,"Фильтр сообщений","Локальные фразы, регистр и сворачивание текста",null,()->presentFragment(new DGramFilters(currentAccount,0)));
        doubleChoice(gestures,"Двойное нажатие по входящим","doubleIn");
        doubleChoice(gestures,"Двойное нажатие по исходящим","doubleOut");
        toggle(gestures,"Ответ свайпом","В переписке","swipe",true);
        toggle(gestures,"Скрывать клавиатуру при прокрутке","При ручной прокрутке сообщений","hideKeyboardOnScroll",false);
        toggle(dialogs,"Скрыть истории","Только над списком чатов. Запись остаётся в меню.","hideStories",false);
        String[] counters={"Все чаты","Только с включёнными уведомлениями","Скрыть"};
        row(lock,"Счётчик на панели и вкладках папок",counters[counterMode()],null,()->
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Счётчик чатов")
                .setItems(counters,(d,i)->{prefs().edit().putInt("dgram.counterMode",i).apply();populate();}).create()));
        toggle(lock,"Скрыть подсказку контактов","Убирает знак разрешений с вкладки «Контакты»","hideContactBadge",false);
        row(design,"DGram Studio","Палитра, градиенты, стекло и сохранённые темы",null,()->presentFragment(new DGramStudio())).setTag("HEX цвет пузырьки прозрачность интенсивность край обводка тонировка Liquid Glass капля размытие линза увеличение блики пружина преломление растяжение переключатели ползунки радиус переходы избранное импорт экспорт Black Rose");
        row(performance,"Экономия ресурсов","Отключает подсветку панелей и волны в переписке",DGramPalette.economy(),()->{
            prefs().edit().putBoolean("dgram.economy",!DGramPalette.economy()).apply();populate();
        });
        row(performance,"Хранилище и автоочистка","Лимит кеша и сроки хранения на устройстве",null,()->presentFragment(new CacheControlActivity()));
        row(design, "Темы, фон и скругления", null, null, () -> select(1));
        row(gestures, "Кнопки чатов слева", null, leftButtons(), () -> select(11));
        row(animation, "Анимации переходов", null, SharedConfig.animationsEnabled(), () -> select(2));
        row(dialogs, "Главный экран", "Вкладки, значки, папки, аватарки, разделители и кнопки", null, () -> select(3));
        row(design, "Сбросить оформление", "Сбросить палитру, стекло и анимацию панелей", null, () ->
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Вернуть стандартное оформление DGram?")
            .setPositiveButton("Восстановить",(d,w)->{DGramPalette.reset(); applyRose();})
            .setNegativeButton("Отмена",null).create()));
        row(media, "Фото без сжатия", "Оригинал по умолчанию. Другие клиенты могут показать файл. Сохраняются и метаданные фото.", originalPhotos(), () -> select(6));
        row(media, "Видеосообщения", "Разрешение, частота и битрейт", null, () -> select(4));
        row(media, "Голосовые", "Запись и шумоподавление", null, () -> select(5));
        row(media,"DGram Media","Разрешение, FPS и битрейт видео",null,()->presentFragment(new DGramMedia())).setTag("галерея скрыть камера перемотка двойное нажатие кружки микрофон битрейт частота Opus RNNoise шумоподавление");
        row(media, "Сжатие видео", VIDEO[videoPreset()], null, () -> select(7));
        row(chats, "DGram Translate", "Языки и загруженные пакеты", null, () -> presentFragment(new DGramLanguages(currentAccount,0))).setTag("автоперевод оригинал черновик язык загрузить удалить Wi-Fi перевод входящих исходящих");
        row(chats, "Локальный перевод", "Перевод на устройстве. Загрузка пакетов по Wi-Fi", localTranslation(), () -> select(8));
        row(vault, "Скрытые чаты", "Код приложения защищает список только на этом устройстве", null, () -> select(9));
        row(vault, "Скрыть замок Vault", "Удерживайте заголовок DGram над чатами для входа с проверкой доступа", DGramVaultActivity.hideIcon(), () -> {
            prefs().edit().putBoolean("dgram.vault.hideIcon", !DGramVaultActivity.hideIcon()).apply();
            populate();
        });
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
        row(info, "Обновления DGram", "Версии и установка", null, () -> presentFragment(new DGramUpdates()));
        row(info, "О DGram", "Неофициальный клиент Telegram", null, () -> {
            try {
                android.app.Activity a=getParentActivity();
                android.content.pm.PackageInfo p=a.getPackageManager().getPackageInfo(a.getPackageName(),0);
                showDialog(new AlertDialog.Builder(a).setTitle("DGram").setMessage("Неофициальный клиент Telegram\nВерсия "+p.versionName+" ("+p.versionCode+")\nTelegram for Android · GNU GPL v2 или новее")
                    .setPositiveButton("Закрыть", null).create());
            } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
        });
        filterSettings();
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(android.text.Editable s){query=s.toString();filterSettings();}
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
            case 9: DGramVaultActivity.enter(this);
                break;
        }
        populate();
    }
}
