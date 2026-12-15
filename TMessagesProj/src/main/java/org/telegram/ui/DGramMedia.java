package org.telegram.ui;

import android.widget.LinearLayout;
import org.telegram.messenger.MessagesController;
import org.telegram.ui.ActionBar.AlertDialog;

public final class DGramMedia extends RosePage {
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
        LinearLayout video=card("Редактор видео");
        option(video,"Длинная сторона при открытии","size",SIZE," пикс.");
        option(video,"Предел частоты кадров","fps",RATE," FPS");
        option(video,"Предел битрейта","bits",BITS," Мбит/с");
        row(video,"При сжатии","Размер имеет приоритет над пресетом. Пределы действуют при уменьшении видео в редакторе. Для оригинала отправьте файл. Итог зависит от кодека.",null,null);
        LinearLayout record=card("Запись");
        row(record,"Кружки","Камера, разрешение, частота и битрейт",null,()->presentFragment(new RoundVideoSettingsActivity()));
        row(record,"Голосовые","Режим записи и шумоподавление RNNoise",null,()->presentFragment(new AudioRecorderSettingsActivity()));
    }
}
