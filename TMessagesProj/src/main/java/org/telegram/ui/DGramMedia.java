package org.telegram.ui;

import android.widget.LinearLayout;
import org.telegram.utils.settings.SharedSettings;
import org.telegram.utils.recorder.round.RoundVideoSession;
import org.telegram.messenger.MessagesController;
import org.telegram.ui.ActionBar.AlertDialog;

public final class DGramMedia extends RosePage {
    private static final String[] CAMERA={"Последняя использованная","Фронтальная","Основная"};
    private static final String[] MIC={"Системная обработка","Микрофон","Режим распознавания речи","Без аппаратной обработки, если доступно"};
    private static final String[] LIGHT={"100 %","75 %","50 %","25 %"};
    private static final String[] TONE={"Нейтральный","Холодный","Тёплый"};
    public static float screenLight(){return 1f-.25f*choice("screenLight",LIGHT);}
    public static float screenTone(){
        int mode=choice("screenTone",TONE);
        return mode==0?.5f:mode==1?0f:1f;
    }
    public static boolean holdZoom(){return DGramSettingsActivity.flag("holdZoom",false);}
    private void control(LinearLayout group,String title,String detail,String key,boolean initial){
        boolean checked=DGramSettingsActivity.flag(key,initial);
        row(group,title,detail,checked,()->{
            MessagesController.getGlobalMainSettings().edit().putBoolean("dgram."+key,!checked).apply();
            populate();
        });
    }
    private static int choice(String key,String[] options){
        int n=MessagesController.getGlobalMainSettings().getInt("dgram.record."+key,0);
        return n<0 || n>=options.length?0:n;
    }
    private void recordingOption(LinearLayout group,String title,String key,String[] items){
        row(group,title,items[choice(key,items)],null,()->showDialog(
            new AlertDialog.Builder(getParentActivity()).setTitle(title).setItems(items,(d,n)->{
                MessagesController.getGlobalMainSettings().edit().putInt("dgram.record."+key,n).apply();
                populate();
            }).create()));
    }
    public static RoundVideoSession.CameraFacing initialCamera(){
        switch(choice("camera",CAMERA)){
            case 1:return RoundVideoSession.CameraFacing.FRONT;
            case 2:return RoundVideoSession.CameraFacing.BACK;
            default:return SharedSettings.roundVideoLastCamera.get();
        }
    }
    public static boolean rememberCamera(){return choice("camera",CAMERA)==0;}
    private static final int[] SEEK={10,5,15,30};
    public static int seekMillis(){return 1000*SEEK[index("seek",SEEK)];}
    public static boolean hideCameraTile(){return DGramSettingsActivity.flag("hideCameraTile",false);}
    @Override public void onResume(){
        super.onResume();
        if(body!=null)populate();
    }
    private static final int[] SIZE={0,480,854,1280,1920},RATE={0,24,30,60},BITS={0,1,2,4,6,8,12};
    private static int index(String key,int[] values){
        int n=MessagesController.getGlobalMainSettings().getInt("dgram.video."+key,0);
        return n>=0 && n<values.length?n:0;
    }
    public static int preset(int count){
        int n=index("size",SIZE);
        return n==0 || count<=1?-1:Math.min(count-1,n-1);
    }
    public static int fps(int original){
        int limit=RATE[index("fps",RATE)];
        return limit==0 || original<=0?original:Math.min(original,limit);
    }
    public static int bitrate(int original){
        int limit=BITS[index("bits",BITS)]*1000000;
        return limit==0 || original<=0?original:Math.min(original,limit);
    }
    @Override String title(){return "DGram Media";}
    private void option(LinearLayout group,String label,String key,int[] values,String unit){
        String[] names=new String[values.length];
        names[0]="Автоматически";
        for(int i=1;i<names.length;i++)names[i]=values[i]+unit;
        row(group,label,names[index(key,values)],null,()->showDialog(new AlertDialog.Builder(getParentActivity())
            .setTitle(label).setItems(names,(d,i)->{
                MessagesController.getGlobalMainSettings().edit().putInt("dgram.video."+key,i).apply();populate();
            }).create()));
    }
    @Override void populate(){
        body.removeAllViews();
        LinearLayout player=card("Просмотр и вложения");
        control(player,"Кнопки громкости и видео","Восстанавливать громкость плеера при нажатии. Системная громкость управляется как обычно.","volumeKeys",true);
        control(player,"Пауза при потере фокуса","При приостановке окна видео, кроме уже открытого режима «Картинка в картинке»","pauseVideo",false);
        row(player,"Перемотка двойным нажатием",seekMillis()/1000+" с",null,()->{
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Шаг перемотки")
                .setItems(new String[]{"10 с","5 с","15 с","30 с"},(d,i)->{
                    MessagesController.getGlobalMainSettings().edit().putInt("dgram.video.seek",i).apply();
                    populate();
                }).create());
        });
        row(player,"Скрыть камеру в галерее","При следующем открытии вложений",hideCameraTile(),()->{
            MessagesController.getGlobalMainSettings().edit().putBoolean("dgram.hideCameraTile",!hideCameraTile()).apply();
            populate();
        });
        LinearLayout video=card("Редактор видео");
        option(video,"Длинная сторона при открытии","size",SIZE," пикс.");
        option(video,"Предел частоты кадров","fps",RATE," FPS");
        option(video,"Предел битрейта","bits",BITS," Мбит/с");
        row(video,"При сжатии","Размер имеет приоритет над пресетом. Пределы действуют при уменьшении видео в редакторе. Для оригинала отправьте файл. Итог зависит от кодека.",null,null);
        LinearLayout record=card("Запись");
        recordingOption(record,"Яркость экрана при вспышке кружков","screenLight",LIGHT);
        recordingOption(record,"Оттенок экранной вспышки","screenTone",TONE);
        control(record,"Удерживать зум кружка","До смены камеры или завершения записи. Сведите пальцы для уменьшения.","holdZoom",false);
        recordingOption(record,"Начальная камера кружков","camera",CAMERA);
        if(org.telegram.messenger.MediaController.shouldUseAudioRecorderV2(currentAccount)){
            recordingOption(record,"Источник звука для голосовых","mic",MIC);
            row(record,"Запись Opus","Входной сигнал 48 кГц, моно. Режим распознавания не переводит речь в текст. При несовместимости используется системный источник. RNNoise настраивается отдельно.",null,null);
        }else row(record,"Выбор источника звука","Доступен в новом режиме записи голосовых",null,()->presentFragment(new AudioRecorderSettingsActivity()));
        row(record,"Высокое качество кружков","Цель 640 × 640, 60 кадров/с, 4 Мбит/с. Камера и кодек могут снизить параметры.",null,()->{
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Применить профиль записи?")
                .setMessage("Увеличатся расход заряда и размер файла. Параметры можно поменять в настройках кружков.")
                .setNegativeButton("Отмена",null).setPositiveButton("Применить",(d,i)->{
                    SharedSettings.roundVideoCameraResolution.set(RoundVideoSession.CameraResolution.HIGH);
                    SharedSettings.roundVideoOutputResolution.set(RoundVideoSession.OutputResolution.P640);
                    SharedSettings.roundVideoFrameRate.set(RoundVideoSession.FrameRate.FPS_60);
                    SharedSettings.roundVideoVideoBitrate.set(4_000_000);
                    populate();
                }).create());
        });
        String target=SharedSettings.roundVideoOutputResolution.get().getSize()+"p · "+
            SharedSettings.roundVideoFrameRate.get().getValue()+" FPS · "+SharedSettings.roundVideoVideoBitrate.get()/1000+" кбит/с";
        row(record,"Кружки",target,null,()->presentFragment(new RoundVideoSettingsActivity()));
        row(record,"Голосовые","Режим записи и шумоподавление RNNoise",null,()->presentFragment(new AudioRecorderSettingsActivity()));
    }
}
