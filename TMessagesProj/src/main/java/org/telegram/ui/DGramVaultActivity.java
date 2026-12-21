package org.telegram.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.messenger.FingerprintController;
import androidx.biometric.BiometricPrompt;
import android.widget.*;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class DGramVaultActivity extends RosePage {
    private DGramVaultIndex index;
    private String folder="*";
    private final long user;
    private org.telegram.messenger.FlagSecureReason secure;
    private DGramVaultActivity(int account,long user){setCurrentAccount(account);this.user=user;}
    private static String key(int account) { return "dgram.hidden." + UserConfig.getInstance(account).getClientUserId(); }
    private static Set<String> ids(int account) {
        return MessagesController.getMainSettings(account).getStringSet(key(account), Collections.emptySet());
    }
    public static boolean hasHidden(int account) { return !ids(account).isEmpty(); }
    public static boolean hidden(int account, long did) { return did != 0 && ids(account).contains(Long.toString(did)); }
    public static boolean hiddenResult(int account, Object item) {
        if (item instanceof MessageObject) return hidden(account, ((MessageObject) item).getDialogId());
        if (item instanceof TLRPC.EncryptedChat) return hidden(account, DialogObject.makeEncryptedDialogId(((TLRPC.EncryptedChat) item).id));
        return item instanceof TLObject && hidden(account, DialogObject.getDialogId((TLObject) item));
    }
    public static ArrayList<TLRPC.Dialog> visible(int account, ArrayList<TLRPC.Dialog> source) {
        Set<String> hidden = ids(account);
        if (source == null || hidden.isEmpty()) return source;
        ArrayList<TLRPC.Dialog> visible = new ArrayList<>(source.size());
        for (TLRPC.Dialog dialog : source) if (!hidden.contains(Long.toString(dialog.id))) visible.add(dialog);
        return visible;
    }
    private String title(long id) {
        long peer = id;
        if (DialogObject.isEncryptedDialog(id)) {
            TLRPC.EncryptedChat chat = getMessagesController().getEncryptedChat(DialogObject.getEncryptedChatId(id));
            if (chat != null) peer = chat.user_id;
        }
        TLObject obj = getMessagesController().getUserOrChat(peer);
        return obj == null ? Long.toString(id) : DialogObject.getDialogTitle(obj);
    }
    static boolean hideIcon(){
        return MessagesController.getGlobalMainSettings().getBoolean("dgram.vault.hideIcon",false);
    }
    static void enter(BaseFragment from){
        if(SharedConfig.passcodeHash.isEmpty()){from.presentFragment(PasscodeActivity.determineOpenFragment());return;}
        int account=from.getCurrentAccount();
        long uid=UserConfig.getInstance(account).getClientUserId();
        Runnable open=()->{
            if(from.getParentActivity()!=null && account==UserConfig.selectedAccount && uid!=0 &&
                uid==UserConfig.getInstance(account).getClientUserId() && !SharedConfig.appLocked &&
                !SharedConfig.isWaitingForPasscodeEnter && !SharedConfig.passcodeHash.isEmpty())
                from.presentFragment(new DGramVaultActivity(account,uid));
        };
        Runnable pin=()->{
            PasscodeActivity gate=new PasscodeActivity(PasscodeActivity.TYPE_ENTER_CODE_TO_MANAGE_SETTINGS);
            gate.setOnEnteredCode(open);
            from.presentFragment(gate);
        };
        if(!SharedConfig.useFingerprintLock || !(from.getParentActivity() instanceof LaunchActivity)
            || !FingerprintController.isKeyReady() || FingerprintController.checkDeviceFingerprintsChanged()){pin.run();return;}
        LaunchActivity a=(LaunchActivity)from.getParentActivity();
        try{
            BiometricPrompt prompt=new BiometricPrompt(a,androidx.core.content.ContextCompat.getMainExecutor(a),new BiometricPrompt.AuthenticationCallback(){
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r){
                    if(!from.isPaused() && SharedConfig.useFingerprintLock && !FingerprintController.checkDeviceFingerprintsChanged())open.run();
                }
                @Override public void onAuthenticationError(int code,CharSequence msg){
                    if(!from.isPaused() && from.getParentActivity()==a && !SharedConfig.appLocked && code!=BiometricPrompt.ERROR_USER_CANCELED && code!=BiometricPrompt.ERROR_CANCELED)pin.run();
                }
            });
            prompt.authenticate(new BiometricPrompt.PromptInfo.Builder().setTitle("Скрытые чаты")
               .setNegativeButtonText("Ввести код приложения")
               .setAllowedAuthenticators(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG).build());
        }catch(RuntimeException unavailable){pin.run();}
    }
    public static boolean anyHidden(){
        for(int a=0;a<UserConfig.MAX_ACCOUNT_COUNT;a++)if(UserConfig.getInstance(a).isClientActivated() && hasHidden(a))return true;
        return false;
    }
    static int seconds(){return MessagesController.getGlobalMainSettings().getInt("dgram.vault.timeout",60);}
    private boolean valid(){return user!=0 && user==UserConfig.getInstance(currentAccount).getClientUserId() &&
        currentAccount==UserConfig.selectedAccount && !SharedConfig.passcodeHash.isEmpty();}
    @Override String title(){return "Скрытые чаты";}
    @Override public void onResume(){
        super.onResume();
        if(!valid()){finishFragment(false);return;}
        if(secure==null && getParentActivity()!=null)secure=new org.telegram.messenger.FlagSecureReason(getParentActivity().getWindow(),()->true);
        if(secure!=null)secure.attach();
        if(getParentActivity() instanceof LaunchActivity)((LaunchActivity)getParentActivity()).resetVaultTimer();
        if(body!=null)populate();
    }
    @Override public void onFragmentDestroy(){
        if(secure!=null)secure.detach();
        index=null;super.onFragmentDestroy();
    }
    private void error(){
        Toast.makeText(body.getContext(),"Не удалось открыть данные папок. Чаты остаются скрытыми.",Toast.LENGTH_LONG).show();
    }
    private String location(String id){
        String f=index==null?"":index.folders.optString(id,"");
        return index!=null && index.names.has(f)?f:"";
    }
    @Override void populate(){
        body.removeAllViews();
        if(!valid())return;
        if(index==null)try{index=new DGramVaultIndex(MessagesController.getMainSettings(currentAccount),user);folder=index.selected;}catch(Exception e){error();}
        LinearLayout top=card("DGram Vault");
        row(top,"Заблокировать сейчас","При выходе из приложения блокировка немедленная",null,()->finishFragment(false));
        row(top,"Блокировка при бездействии",seconds()+" с",null,()->{
            int[] times={15,30,60,180,300};
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Заблокировать DGram через").setItems(new String[]{"15 секунд","30 секунд","1 минуту","3 минуты","5 минут"},(d,i)->{
                MessagesController.getGlobalMainSettings().edit().putInt("dgram.vault.timeout",times[i]).apply();
                if(getParentActivity() instanceof LaunchActivity)((LaunchActivity)getParentActivity()).resetVaultTimer();
                populate();
            }).create());
        });
        row(top,"Только на этом устройстве","Vault скрывает чаты только в DGram на этом устройстве. В других клиентах они видны. Vault не шифрует всю базу Telegram отдельно.",null,null);
        if(index!=null){
            LinearLayout group=card("Защищённые папки");
            row(group,("*".equals(folder)?"✓  ":"")+"Все",null,null,()->selectFolder("*"));
            row(group,(folder.isEmpty()?"✓  ":"")+"Без папки",null,null,()->selectFolder(""));
            java.util.Iterator<String> it=index.names.keys();
            while(it.hasNext()){
                String f=it.next();
                row(group,(folder.equals(f)?"✓  ":"")+index.names.optString(f),null,null,()->selectFolder(f));
            }
            if(index.names.has(folder)){
                row(group,"Переименовать папку",null,null,()->editFolder(folder));
                row(group,"Удалить папку","Чаты останутся в Vault",null,()->removeFolder(folder));
            }
            row(group,"＋  Создать папку",null,null,this::createFolder);
        }
        LinearLayout chats=card(index==null || "*".equals(folder)?"Все скрытые чаты":folder.isEmpty()?"Без папки":index.names.optString(folder));
        if(index!=null)row(chats,"＋  Добавить чат",null,null,this::add);
        for(String value:ids(currentAccount)){
            if(index!=null && !"*".equals(folder) && !location(value).equals(folder))continue;
            long id=Long.parseLong(value);
            row(chats,title(id),null,null,()->options(id));
        }
    }
    private boolean canEdit(){
        return valid() && index!=null && !SharedConfig.appLocked && !SharedConfig.isWaitingForPasscodeEnter;
    }
    private void selectFolder(String id){
        if(!canEdit())return;
        try{
            index.selected=id;
            SharedPreferences.Editor editor=MessagesController.getMainSettings(currentAccount).edit();
            index.save(editor);
            editor.apply();
            folder=id;
        }catch(Exception e){index=null;folder="*";error();}
        populate();
    }
    private void removeFolder(String id){
        if(!canEdit() || !index.names.has(id))return;
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Удалить папку?")
            .setMessage("Все чаты из неё останутся скрытыми в разделе «Без папки».")
            .setPositiveButton("Перенести и удалить папку",(d,i)->{
                if(!canEdit() || !index.names.has(id))return;
                for(String value:ids(currentAccount))
                    if(id.equals(location(value)))index.folders.remove(value);
                index.names.remove(id);
                selectFolder("");
            }).setNegativeButton("Отмена",null).create());
    }
    private void createFolder(){editFolder(null);}
    private void editFolder(String existing){
        EditText input=new EditText(body.getContext());input.setSingleLine();input.setTextColor(ink);
        if(existing!=null)input.setText(index.names.optString(existing));
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(48)});
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Название папки").setView(input)
            .setPositiveButton(existing==null?"Создать":"Сохранить",(d,i)->{
                String name=input.getText().toString().trim();
                if(!canEdit() || name.isEmpty() || (existing!=null && !index.names.has(existing)))return;
                try{
                    String f=existing==null?java.util.UUID.randomUUID().toString():existing;
                    index.names.put(f,name);
                    selectFolder(f);
                }catch(Exception e){index=null;folder="";populate();}
            }).setNegativeButton("Отмена",null).create());
    }
    private void setHidden(long id, boolean hide) {
        Set<String> copy = new HashSet<>(ids(currentAccount));
        if (hide) copy.add(Long.toString(id)); else copy.remove(Long.toString(id));
        if(!valid() || SharedConfig.appLocked || SharedConfig.isWaitingForPasscodeEnter)return;
        SharedPreferences.Editor editor=MessagesController.getMainSettings(currentAccount).edit().putStringSet(key(currentAccount),copy);
        if(index!=null){try{
            index.selected=folder;
            if(hide)index.folders.put(Long.toString(id),"*".equals(folder)?"":folder);else index.folders.remove(Long.toString(id));
            index.save(editor);
        }catch(Exception failure){index=null;folder="";error();populate();return;}
        }else if(hide)return;
        editor.apply();
        if (hide) NotificationsController.getInstance(currentAccount).removeNotificationsForDialog(id);
        android.content.Context context = getParentActivity();
        android.appwidget.AppWidgetManager manager = android.appwidget.AppWidgetManager.getInstance(context);
        for (Class<?> provider : new Class<?>[]{org.telegram.messenger.ChatsWidgetProvider.class, org.telegram.messenger.ContactsWidgetProvider.class, org.telegram.messenger.FeedWidgetProvider.class}) {
            int[] widgets = manager.getAppWidgetIds(new android.content.ComponentName(context, provider));
            manager.notifyAppWidgetViewDataChanged(widgets, org.telegram.messenger.R.id.list_view);
        }
        getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
        populate();
    }
    private void add(){
            ArrayList<Long> choices = new ArrayList<>();
            ArrayList<String> names = new ArrayList<>();
            for (TLRPC.Dialog d : getMessagesController().getAllDialogs()) {
                if (d.id == 0 || DialogObject.isFolderDialogId(d.id) || hidden(currentAccount, d.id)) continue;
                choices.add(d.id);
                names.add(title(d.id));
            }
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Выбери чат").setItems(names.toArray(new String[0]), (dialog, i) -> setHidden(choices.get(i), true)).create());
    }
    private void options(long did){
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(title(did)).setItems(
            index==null?new String[]{"Открыть","Вернуть в список чатов"}:new String[]{"Открыть","Вернуть в список чатов","Переместить"},(dialog,i)->{
                if(!valid())return;
                if(i==2){
                    ArrayList<String> keys=new ArrayList<>(),labels=new ArrayList<>();
                    keys.add("");labels.add("Без папки");
                    java.util.Iterator<String> it=index.names.keys();
                    while(it.hasNext()){String f=it.next();keys.add(f);labels.add(index.names.optString(f));}
                    showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Переместить в").setItems(labels.toArray(new String[0]),(d,j)->{folder=keys.get(j);setHidden(did,true);}).create());return;
                }
                if (i == 1) { setHidden(did, false); return; }
                Bundle args = new Bundle();
                if (DialogObject.isEncryptedDialog(did)) args.putInt("enc_id", DialogObject.getEncryptedChatId(did));
                else if (did > 0) args.putLong("user_id", did);
                else args.putLong("chat_id", -did);
                ChatActivity chat = new ChatActivity(args);
                chat.dgramAuthorizedDialog = did;
                presentFragment(chat);
            }).create());
    }
}
