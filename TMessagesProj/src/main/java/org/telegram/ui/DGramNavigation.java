package org.telegram.ui;

import android.content.SharedPreferences;
import android.widget.LinearLayout;
import org.telegram.ui.Components.glass.GlassTabView.TabAnimation;
import org.telegram.messenger.MessagesController;
import org.telegram.ui.ActionBar.AlertDialog;

public final class DGramNavigation extends RosePage {
    static SharedPreferences store(){return MessagesController.getGlobalMainSettings();}
    static String order(){return DGramTabOrder.order(store().getString("dgram.tabs.order",DGramTabOrder.DEFAULT));}
    static int visible(){return DGramTabOrder.visibility(store().getInt("dgram.tabs.show",store().contains("dgram.tabs.order") ? 89 : DGramTabOrder.DEFAULT_VISIBLE));}
    public static int avatar(){return store().getInt("dgram.avatar",28);}
    public static int senderRadius(){return Math.max(0,Math.min(21,store().getInt("dgram.senderRadius",21)));}
    public static int forumRadius(){return Math.max(0,Math.min(28,store().getInt("dgram.forumRadius",16)));}
    public static int separators(){return Math.max(0,Math.min(2,store().getInt("dgram.dialogLines",0)));}
    public static int buttonRadius(){return store().getInt("dgram.compose",17);}
    static String name(int id){
        switch(id){
            case 0:return "Чаты";
            case 2:return "Контакты";
            case 4:return "Звонки";
            case 6:return "Папки";
            default:return "Настройки";
        }
    }
    private static final String[] ICON_NAMES={"Стандартный","Ответы","Палитра","Список","Смайлик","Музыка","Ссылка","Галерея","Подарок"};
    private static final TabAnimation[] ICONS={null,TabAnimation.REPLIES,TabAnimation.COLORS,TabAnimation.CHECKLIST,
        TabAnimation.EMOJI,TabAnimation.MUSIC,TabAnimation.LINK,TabAnimation.GALLERY,TabAnimation.GIFT};
    private static int iconIndex(int id){
        int i=store().getInt("dgram.tabs.icon."+id,0);
        return i>=0 && i<ICONS.length?i:0;
    }
    static TabAnimation icon(int id){
        int i=iconIndex(id);
        if(i!=0)return ICONS[i];
        switch(id){
            case 0:return TabAnimation.CHATS;
            case 2:return TabAnimation.CONTACTS;
            case 4:return TabAnimation.CALLS;
            case 6:return TabAnimation.FILES;
            default:return TabAnimation.SETTINGS;
        }
    }
    private void editIcon(int id){
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Значок · "+name(id))
            .setItems(ICON_NAMES,(d,i)->{
                store().edit().putInt("dgram.tabs.icon."+id,i).apply();
                populate();
            }).create());
    }
    @Override String title(){return "Главный экран";}
    @Override void populate(){
        body.removeAllViews();
        LinearLayout tabs=card("Нижняя панель");
        final String current=order();
        int mask=visible();
        for(int i=0;i<current.length();i++){
            final int at=i,id=current.charAt(i)-'0';
            boolean shown=(mask&(1<<id))!=0;
            row(tabs,name(id),shown?"На панели · нажмите для изменения":"Скрыто",null,()->{
                java.util.ArrayList<String> choices=new java.util.ArrayList<>();
                if(!shown || Integer.bitCount(mask)>1) choices.add(shown?"Скрыть":"Показать");
                if(at>0) choices.add("Переместить влево");
                if(at<current.length()-1) choices.add("Переместить вправо");
                showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(name(id))
                    .setItems(choices.toArray(new String[0]),(d,index)->{
                        String choice=choices.get(index);
                        if(choice.startsWith("Переместить")) store().edit().putString("dgram.tabs.order",
                            DGramTabOrder.move(current,at,choice.endsWith("влево")?-1:1)).apply();
                        else store().edit().putInt("dgram.tabs.show",mask^(1<<id)).apply();
                        populate();
                    }).create());
            });
        }
        LinearLayout icons=card("Значки вкладок");
        for(int i=0;i<current.length();i++){
            final int id=current.charAt(i)-'0';
            row(icons,name(id),ICON_NAMES[iconIndex(id)],null,()->editIcon(id));
        }
        LinearLayout layout=card("Список чатов");
        row(layout,"Ответ свайпом","В переписке",store().getBoolean("dgram.swipe",true),()->{
            store().edit().putBoolean("dgram.swipe",!store().getBoolean("dgram.swipe",true)).apply();populate();
        });
        row(layout,"Форма аватарок",avatar()==28?"Круг":avatar()==16?"Скруглённая":"Квадрат",null,()->
            choose("Аватарки","dgram.avatar",new int[]{28,16,5}));
        row(layout,"Аватарки форумов",forumRadius()+" dp",null,()->choose("Форумы","dgram.forumRadius",new int[]{28,16,5}));
        row(layout,"Аватарки отправителей",senderRadius()+" dp",null,()->choose("Отправители","dgram.senderRadius",new int[]{21,12,4}));
        String[] lines={"Как в Telegram","На всю ширину","Не показывать"};
        row(layout,"Разделители чатов",lines[separators()],null,()->showDialog(new AlertDialog.Builder(getParentActivity())
            .setTitle("Разделители чатов").setItems(lines,(d,i)->{
                store().edit().putInt("dgram.dialogLines",i).apply();populate();
            }).create()));
        row(layout,"Кнопка нового чата",buttonRadius()==24?"Круг":buttonRadius()==17?"Скруглённая":"Квадрат",null,()->
            choose("Новый чат","dgram.compose",new int[]{24,17,6}));
        row(layout,"Расположение кнопок",DGramSettingsActivity.leftButtons()?"Слева":"Справа",null,()->{
            store().edit().putBoolean("dgram.leftButtons",!DGramSettingsActivity.leftButtons()).apply();
            populate();
        });
        row(layout,"Управление папками","Создать, изменить или переставить",null,()->presentFragment(new DGramFolders(null)));
        row(card("Быстрый доступ"),"Удерживайте вкладку","Откроются все разделы, включая скрытые вкладки, профиль и аккаунты.",null,null);
        button("Восстановить панель",()->{
            SharedPreferences.Editor edit=store().edit().remove("dgram.tabs.order").remove("dgram.tabs.show");
            for(int i=0;i<current.length();i++)edit.remove("dgram.tabs.icon."+current.charAt(i));
            edit.apply();
            populate();
        });
    }
    private void choose(String title,String key,int[] values){
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(title)
            .setItems(new String[]{"Круг","Скруглённая","Квадрат"},(d,i)->{
                store().edit().putInt(key,values[i]).apply();populate();
            }).create());
    }
}
