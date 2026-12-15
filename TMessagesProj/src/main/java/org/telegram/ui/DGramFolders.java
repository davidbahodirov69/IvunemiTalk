package org.telegram.ui;

import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.*;
import org.telegram.messenger.*;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.Premium.LimitReachedBottomSheet;
import static org.telegram.messenger.AndroidUtilities.dp;

public final class DGramFolders extends RosePage implements NotificationCenter.NotificationCenterDelegate {
    public interface Open { void select(int id); }
    private final Open open;
    private static final String[] icons={"▱","★","✎","♥","✦","☕","◆","☾"};
    private static final int[] colors={0,0xfff6aece,0xffbda6e8,0xff8fd5bf,0xff99bcea,0xffffc184};
    private static final String[] names={"Цвет темы","Роза","Сирень","Мята","Небо","Персик"};
    private static final String[] choices={"Личные","Группы","Каналы","Боты","Свой фильтр"};

    DGramFolders(Open open){this.open=open;}
    static String prefix(int account,int id){
        return "dgram.folder."+UserConfig.getInstance(account).getClientUserId()+"."+id+".";
    }
    private static SharedPreferences prefs(int account){return MessagesController.getMainSettings(account);}
    static int tint(int account,int id){
        int i=prefs(account).getInt(prefix(account,id)+"color",0);
        return colors[i>=0 && i<colors.length?i:0];
    }
    static String icon(int account,int id){
        int i=prefs(account).getInt(prefix(account,id)+"icon",0);
        return icons[i>=0 && i<icons.length?i:0];
    }
    static int revision(int account){return prefs(account).getInt("dgram.folder.revision",0);}
    private void change(int id,String key,int value){
        prefs(currentAccount).edit().putInt(prefix(currentAccount,id)+key,value)
            .putInt("dgram.folder.revision",revision(currentAccount)+1).apply();
        populate();
    }
    @Override String title(){return "Папки";}
    @Override public boolean onFragmentCreate(){
        if(!super.onFragmentCreate())return false;
        getNotificationCenter().addObserver(this,NotificationCenter.dialogFiltersUpdated);
        return true;
    }
    @Override public void onFragmentDestroy(){
        getNotificationCenter().removeObserver(this,NotificationCenter.dialogFiltersUpdated);
        super.onFragmentDestroy();
    }
    @Override public void didReceivedNotification(int id,int account,Object... args){
        if(body!=null && currentAccount==account)populate();
    }
    @Override public void onResume(){super.onResume(); if(body!=null)populate();}
    @Override void populate(){
        body.removeAllViews();
        LinearLayout hero=card(null);
        ImageView emblem=new ImageView(body.getContext());
        emblem.setImageResource(R.drawable.msg_folders);
        emblem.setColorFilter(readable(accent,panel));
        emblem.setPadding(dp(10),dp(10),dp(10),dp(10));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(68),dp(68));
        lp.gravity=Gravity.CENTER_HORIZONTAL;
        hero.addView(emblem,lp);
        TextView hint=label("Группируйте чаты по темам или типу переписки",15,muted,false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(16),0,dp(16),dp(16));
        hero.addView(hint,-1,-2);
        LinearLayout list=card("Мои папки");
        int count=0;
        for(MessagesController.DialogFilter f:getMessagesController().getDialogFilters()){
            if(f.isDefault()) continue;
            folder(list,f);
            count++;
        }
        if(count==0) row(list,"Создайте первую папку","Выберите готовый фильтр или соберите собственный",null,this::create);
        else row(list,"Порядок и удаление","Перетащите папки в редакторе Telegram",null,()->presentFragment(new FiltersSetupActivity()));
        button("＋  Создать папку",this::create);
        row(card("Приватность"),"Скрытые чаты","Доступ по коду на этом устройстве",null,()->{
            if(SharedConfig.passcodeHash.isEmpty())presentFragment(PasscodeActivity.determineOpenFragment());
            else {
                PasscodeActivity gate=new PasscodeActivity(PasscodeActivity.TYPE_ENTER_CODE_TO_MANAGE_SETTINGS);
                gate.setOnEnteredCode(()->presentFragment(new DGramVaultActivity()));
                presentFragment(gate);
            }
        });
    }
    private void folder(LinearLayout list,MessagesController.DialogFilter f){
        LinearLayout line=new LinearLayout(body.getContext());
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(dp(12),dp(6),dp(6),dp(6));
        int color=tint(currentAccount,f.id);
        if(color==0)color=accent;
        TextView symbol=label(icon(currentAccount,f.id),22,readable(color,panel),true);
        symbol.setGravity(Gravity.CENTER);
        GradientDrawable tile=new GradientDrawable();
        tile.setColor(alpha(color,32));tile.setCornerRadius(dp(13));symbol.setBackground(tile);
        line.addView(symbol,dp(40),dp(40));
        int total=0,unread=0;
        for(TLRPC.Dialog d:f.dialogs){
            if(d.id==0 || DialogObject.isFolderDialogId(d.id) || DGramVaultActivity.hidden(currentAccount,d.id))continue;
            total++;
            if(d.unread_count>0 || d.unread_mark) unread++;
        }
        LinearLayout text=column(body.getContext());
        text.setPadding(dp(12),0,dp(5),0);
        text.addView(label(f.name,16,ink,true));
        text.addView(label(f.locked?"Недоступна для этого аккаунта":"Чатов в списке · "+total,13,muted,false));
        line.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        if(!f.locked && unread>0){
            TextView badge=label(unread>99?"99+":Integer.toString(unread),13,readable(0xff17121b,color),true);
            badge.setGravity(Gravity.CENTER);badge.setPadding(dp(6),0,dp(6),0);
            badge.setMinWidth(dp(24));GradientDrawable dot=new GradientDrawable();
            dot.setCornerRadius(dp(14));dot.setColor(color);badge.setBackground(dot);
            line.addView(badge,-2,dp(24));
        }
        TextView menu=label("⋮",24,muted,true);
        menu.setGravity(Gravity.CENTER);menu.setContentDescription("Настроить "+f.name);
        menu.setOnClickListener(v->edit(f));
        line.addView(menu,dp(48),dp(48));
        line.setOnClickListener(v->{
            if(f.locked || open==null)edit(f);
            else {finishFragment();open.select(f.id);}
        });
        line.setOnLongClickListener(v->{edit(f);return true;});
        list.addView(line,-1,-2);
    }
    private void limit(){
        showDialog(new LimitReachedBottomSheet(this,getContext(),LimitReachedBottomSheet.TYPE_FOLDERS,currentAccount,null));
    }
    private void edit(MessagesController.DialogFilter f){
        if(f.locked){limit();return;}
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(f.name)
            .setItems(new String[]{"Название, чаты и фильтры","Цвет на устройстве","Значок на устройстве","Порядок и удаление"},(d,i)->{
                if(i==0)presentFragment(new FilterCreateActivity(f));
                else if(i==3)presentFragment(new FiltersSetupActivity());
                else showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(f.name)
                    .setItems(i==1?names:icons,(dialog,index)->change(f.id,i==1?"color":"icon",index)).create());
            }).create());
    }
    private void create(){
        int n=getMessagesController().getDialogFilters().size();
        if((!getUserConfig().isPremium() && n-1>=getMessagesController().config.dialogFiltersLimitDefault.get())
            || n>=getMessagesController().config.dialogFiltersLimitPremium.get()){limit();return;}
        int[] flags={MessagesController.DIALOG_FILTER_FLAG_CONTACTS|MessagesController.DIALOG_FILTER_FLAG_NON_CONTACTS,
            MessagesController.DIALOG_FILTER_FLAG_GROUPS,MessagesController.DIALOG_FILTER_FLAG_CHANNELS,
            MessagesController.DIALOG_FILTER_FLAG_BOTS};
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Новая папка")
            .setItems(choices,(d,i)->presentFragment(i<flags.length?
                FilterCreateActivity.rosePreset(choices[i],flags[i]):new FilterCreateActivity())).create());
    }
}
