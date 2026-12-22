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
        AndroidUtilities.cancelRunOnUIThread(redraw);
        getNotificationCenter().removeObserver(this,NotificationCenter.dialogsNeedReload);
        getNotificationCenter().removeObserver(this,NotificationCenter.dialogFiltersUpdated);
        super.onFragmentDestroy();
    }
    @Override public void didReceivedNotification(int id,int account,Object... args){
        if(body!=null && currentAccount==account && !isPaused()){
            AndroidUtilities.cancelRunOnUIThread(redraw);
            AndroidUtilities.runOnUIThread(redraw,250);
        }
    }
    private final Runnable redraw=()->{if(body!=null && !isPaused())populate();};
    @Override public void onResume(){
        super.onResume();
        if(body!=null)populate();
        getNotificationCenter().addObserver(this,NotificationCenter.dialogsNeedReload);
    }
    @Override public void onPause(){
        getNotificationCenter().removeObserver(this,NotificationCenter.dialogsNeedReload);
        AndroidUtilities.cancelRunOnUIThread(redraw);
        super.onPause();
    }
    @Override void populate(){
        body.removeAllViews();
        LinearLayout list=card("Мои папки");
        row(list,"＋  Создать папку","Готовый фильтр или свой набор чатов",null,this::create);
        java.util.HashMap<String, Integer> firstIds=new java.util.HashMap<>();
        java.util.HashSet<String> duplicates=new java.util.HashSet<>();
        java.util.ArrayList<MessagesController.DialogFilter> folders=new java.util.ArrayList<>();
        for(MessagesController.DialogFilter f:getMessagesController().getDialogFilters()){
            if(f.isDefault())continue;
            String name=normalizedName(f);
            Integer first=firstIds.get(name);
            if(first==null)firstIds.put(name,f.id);
            else if(first!=f.id)duplicates.add(name);
            folders.add(f);
        }
        for(MessagesController.DialogFilter f:folders)
            folder(list,f,duplicates.contains(normalizedName(f)));
        if(!folders.isEmpty())row(list,"Порядок и удаление",null,null,()->presentFragment(new FiltersSetupActivity()));
        row(card("Приватность"),"Скрытые чаты","Доступ по коду на этом устройстве",null,()->{
            DGramVaultActivity.enter(this);
        });
    }
    private static String normalizedName(MessagesController.DialogFilter f){
        return String.valueOf(f.name).trim().toLowerCase(java.util.Locale.ROOT);
    }
    private void folder(LinearLayout list,MessagesController.DialogFilter f,boolean duplicate){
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
        long stats=stats(currentAccount,f);
        int total=(int)(stats>>>32), unread=(int)stats;
        LinearLayout text=column(body.getContext());
        text.setPadding(dp(12),0,dp(5),0);
        text.addView(label(f.name,16,ink,true));
        String description=f.locked?"Недоступна для этого аккаунта":"Чатов в списке · "+total;
        if(duplicate)description+=" · ID "+f.id;
        text.addView(label(description,13,muted,false));
        line.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        if(!f.locked && unread>0){
            TextView badge=label(unread>99?"99+":Integer.toString(unread),13,readable(0xff17121b,color),true);
            badge.setGravity(Gravity.CENTER);badge.setPadding(dp(6),0,dp(6),0);
            badge.setMinWidth(dp(24));GradientDrawable dot=new GradientDrawable();
            dot.setCornerRadius(dp(14));dot.setColor(color);badge.setBackground(dot);
            line.addView(badge,-2,dp(24));
        }
        TextView menu=label("⋮",24,muted,true);
        menu.setGravity(Gravity.CENTER);menu.setContentDescription("Настроить "+f.name+(duplicate?" · ID "+f.id:""));
        menu.setOnClickListener(v->edit(f));
        line.addView(menu,dp(48),dp(48));
        line.setOnClickListener(v->{
            if(f.locked || open==null)edit(f);
            else {finishFragment();open.select(f.id);}
        });
        line.setOnLongClickListener(v->{edit(f);return true;});
        list.addView(line,-1,-2);
    }
    static int badge(int account,MessagesController.DialogFilter filter,int normal){
        int mode=DGramSettingsActivity.counterMode();
        if(mode==2)return 0;
        if(mode==1)return (int)stats(account,filter,true);
        if(!DGramVaultActivity.hasHidden(account))return normal;
        return (int)stats(account,filter);
    }
    // High word: loaded chats, low word: unread chats. Never persist membership.
    private static long stats(int currentAccount,MessagesController.DialogFilter f){
        return stats(currentAccount,f,false);
    }
    static int unmutedBadge(int account){return (int)stats(account,null,true);}
    private static long stats(int currentAccount,MessagesController.DialogFilter f,boolean onlyUnmuted){
        int total=0,unread=0;
        // Telegram only populates f.dialogs for the active filters. Never switch
        // filters or sort the global list just to compute a badge.
        MessagesController controller=MessagesController.getInstance(currentAccount);
        AccountInstance instance=AccountInstance.getInstance(currentAccount);
        if(f!=null && f.locked)return 0L;
        java.util.ArrayList<TLRPC.Dialog> source=f==null||f.isDefault()?controller.getDialogs(0):controller.getAllDialogs();
        if(source==null)return 0L;
        for(TLRPC.Dialog d:DGramVaultActivity.visible(currentAccount,source)){
            long id=d.id;
            if(id==0 || DialogObject.isFolderDialogId(id))continue;
            if(d instanceof TLRPC.TL_dialogCommunity){
                TLRPC.Chat chat=controller.getChat(-id);
                if(chat!=null && !chat.collapsed_in_dialogs)continue;
            } else if(!(d instanceof TLRPC.TL_dialog))continue;
            if(DialogObject.isEncryptedDialog(id)){
                TLRPC.EncryptedChat secret=controller.getEncryptedChat(DialogObject.getEncryptedChatId(id));
                if(secret==null)continue;
                id=secret.user_id;
            }
            if(f!=null && !f.isDefault() && !f.includesDialog(instance,id,d))continue;
            total++;
            if(controller.isDialogUnreadForList(d) && (!onlyUnmuted || !controller.isDialogMuted(d.id,0))) unread++;
        }
        return ((long)total<<32) | (unread & 0xffffffffL);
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
