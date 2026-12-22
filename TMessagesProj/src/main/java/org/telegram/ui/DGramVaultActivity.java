package org.telegram.ui;

import android.content.SharedPreferences;
import static org.telegram.messenger.AndroidUtilities.dp;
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
    private boolean unreadOnly;
    private String restoredSearch="";
    private static boolean hasUnread(TLRPC.Dialog d){
        return d!=null && (d.unread_count>0 || d.unread_mark);
    }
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
    private TLObject peerObject(long id) {
        long peer = id;
        if (DialogObject.isEncryptedDialog(id)) {
            TLRPC.EncryptedChat chat = getMessagesController().getEncryptedChat(DialogObject.getEncryptedChatId(id));
            if (chat != null) peer = chat.user_id;
        }
        return getMessagesController().getUserOrChat(peer);
    }
    private String title(long id) {
        TLObject obj = peerObject(id);
        return obj == null ? Long.toString(id) : DialogObject.getDialogTitle(obj);
    }
    static boolean hideIcon(){
        return MessagesController.getGlobalMainSettings().getBoolean("dgram.vault.hideIcon",false);
    }
    private ArrayList<Long> pending;
    static void enter(BaseFragment from){enter(from,null);}
    static void enter(BaseFragment from,ArrayList<Long> picked){
        if(SharedConfig.passcodeHash.isEmpty()){from.presentFragment(PasscodeActivity.determineOpenFragment());return;}
        int account=from.getCurrentAccount();
        long uid=UserConfig.getInstance(account).getClientUserId();
        Runnable open=()->{
            if(from.getParentActivity()!=null && account==UserConfig.selectedAccount && uid!=0 &&
                uid==UserConfig.getInstance(account).getClientUserId() && !SharedConfig.appLocked &&
                !SharedConfig.isWaitingForPasscodeEnter && !SharedConfig.passcodeHash.isEmpty())
            {
                DGramVaultActivity vault=new DGramVaultActivity(account,uid);
                if(picked!=null)vault.pending=new ArrayList<>(picked);
                from.presentFragment(vault);
            }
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
                    if(!from.isPaused() && from.getParentActivity()==a && from.getCurrentAccount()==account
                            && !a.isFinishing() && !a.isDestroyed() && SharedConfig.useFingerprintLock && !FingerprintController.checkDeviceFingerprintsChanged())open.run();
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
    static int backgroundSeconds(){
        int value=MessagesController.getGlobalMainSettings().getInt("dgram.vault.background",0);
        return value==5 || value==15 || value==30 ? value : 0;
    }
    @Override public View createView(android.content.Context context){
        View content=super.createView(context);
        org.telegram.ui.ActionBar.ActionBarMenuItem close=actionBar.createMenu().addItem(
            0x44474c,org.telegram.messenger.R.drawable.outline_header_lock_24);
        close.setContentDescription("Заблокировать скрытые папки");
        close.setOnClickListener(v->finishFragment(false));
        if(pending!=null)return content;
        LinearLayout page=column(context);
        page.setBackgroundColor(bg);
        page.addView(content,new LinearLayout.LayoutParams(-1,0,1f));
        body.setPadding(dp(12),dp(8),dp(12),dp(16));
        TextView lock=label("Заблокировать",16,readable(accent,panel),true);
        lock.setGravity(android.view.Gravity.CENTER);
        lock.setMinHeight(dp(52));
        lock.setPadding(dp(12),dp(10),dp(12),dp(10));
        lock.setBackground(new DGramFill(DGramPalette.style(1),dp(22),245));
        lock.setOnClickListener(v->finishFragment(false));
        lock.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(host,info);
                info.setClassName(Button.class.getName());
            }
        });
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.setMargins(dp(12),dp(6),dp(12),dp(12));
        page.addView(lock,lp);
        page.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(0,0,0,Math.min(dp(56),insets.getSystemWindowInsetBottom()));
            return insets;
        });
        fragmentView=page;
        return page;
    }
    static int seconds(){
        int time=MessagesController.getGlobalMainSettings().getInt("dgram.vault.timeout",60);
        return time==15 || time==30 || time==180 || time==300 ? time : 60;
    }
    private boolean valid(){return user!=0 && user==UserConfig.getInstance(currentAccount).getClientUserId() &&
        currentAccount==UserConfig.selectedAccount && !SharedConfig.passcodeHash.isEmpty();}
    @Override String title(){return "Скрытые папки";}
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
        restoredSearch="";pending=null;index=null;super.onFragmentDestroy();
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
        if(!valid() || SharedConfig.appLocked || SharedConfig.isWaitingForPasscodeEnter)return;
        if(index==null)try{index=new DGramVaultIndex(MessagesController.getMainSettings(currentAccount),user);folder=index.selected;}catch(Exception e){error();}
        if(pending!=null){
            if(index==null){row(card(null),"Повторить открытие папок",null,null,this::populate);return;}
            LinearLayout picker=card("Скрыть чаты · "+pending.size());
            row(picker,"Без папки",null,null,()->hidePicked(""));
            for(String id:index.order)row(picker,index.names.optString(id),null,null,()->hidePicked(id));
            row(picker,"Создать папку и скрыть",null,null,this::createFolder);
            row(picker,"Отмена",null,null,()->finishFragment(false));
            return;
        }
        if(index!=null){
            HorizontalScrollView scroller=new HorizontalScrollView(body.getContext());
            scroller.setHorizontalScrollBarEnabled(false);
            LinearLayout tabs=new LinearLayout(body.getContext());
            scroller.addView(tabs,-2,-2);
            body.addView(scroller,-1,-2);
            tab(tabs,"*","Все");
            for(String id:index.order)tab(tabs,id,index.names.optString(id));
            tab(tabs,"","Без папки");
            TextView plus=label("＋",22,accent,true);
            plus.setGravity(android.view.Gravity.CENTER);
            plus.setContentDescription("Создать скрытую папку");
            plus.setOnClickListener(v->createFolder());
            tabs.addView(plus,dp(48),dp(48));
        }
        LinearLayout chats=card(null);
        EditText search=new EditText(body.getContext());
        search.setHint("Поиск в скрытых чатах");
        search.setHintTextColor(muted);
        search.setTextColor(ink);
        search.setSingleLine();
        search.setSaveEnabled(false);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        if(android.os.Build.VERSION.SDK_INT>=26)search.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        search.setPadding(dp(16),dp(12),dp(16),dp(12));
        row(chats,"Только непрочитанные",null,unreadOnly,()->{
            if(!valid() || SharedConfig.appLocked || SharedConfig.isWaitingForPasscodeEnter)return;
            restoredSearch=search.getText().toString();
            unreadOnly=!unreadOnly;
            populate();
        });
        search.setText(restoredSearch);
        search.setSelection(restoredSearch.length());
        restoredSearch="";
        chats.addView(search,-1,-2);
        LinearLayout results=column(body.getContext());
        chats.addView(results,-1,-2);
        Runnable refresh=()->{
            if(search.isAttachedToWindow() && !isPaused())renderHidden(results,search.getText().toString());
        };
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence value,int start,int count,int after){}
            public void onTextChanged(CharSequence value,int start,int before,int count){}
            public void afterTextChanged(android.text.Editable value){
                search.removeCallbacks(refresh);
                search.postDelayed(refresh,100);
            }
        });
        renderHidden(results,search.getText().toString());
        if(index!=null)row(chats,"Добавить чат",null,null,this::add);
        if(index!=null && index.names.has(folder)){
            LinearLayout group=card("Управление папкой");
            row(group,"Переименовать",null,null,()->editFolder(folder));
            int at=index.order.indexOf(folder);
            if(at>0)row(group,"Переместить влево",null,null,()->moveFolder(-1));
            if(at>=0 && at+1<index.order.size())row(group,"Переместить вправо",null,null,()->moveFolder(1));
            row(group,"Удалить папку","Чаты останутся в Vault",null,()->removeFolder(folder));
        }
        LinearLayout top=card("DGram Vault");
        row(top,"При сворачивании",backgroundSeconds()==0?"Блокировать сразу":"Блокировать через "+backgroundSeconds()+" с",null,()->{
            int[] delays={0,5,15,30};
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Блокировка в фоне")
                .setItems(new String[]{"Сразу","Через 5 секунд","Через 15 секунд","Через 30 секунд"},(d,i)->{
                    if(!canEdit())return;
                    if(i==0){setBackgroundDelay(0);return;}
                    showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Разрешить возврат без кода?")
                        .setMessage("В течение "+delays[i]+" с после сворачивания можно будет вернуться в открытый раздел без повторной проверки. Общая блокировка приложения сохраняется.")
                        .setPositiveButton("Разрешить",(prompt,button)->setBackgroundDelay(delays[i]))
                        .setNegativeButton("Отмена",null).create());
                }).create());
        });
        row(top,"Блокировка при бездействии",seconds()+" с",null,()->{
            int[] times={15,30,60,180,300};
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Заблокировать DGram через").setItems(new String[]{"15 секунд","30 секунд","1 минуту","3 минуты","5 минут"},(d,i)->{
                if(!canEdit() || isPaused())return;
                MessagesController.getGlobalMainSettings().edit().putInt("dgram.vault.timeout",times[i]).apply();
                if(getParentActivity() instanceof LaunchActivity)((LaunchActivity)getParentActivity()).resetVaultTimer();
                populate();
            }).create());
        });
        row(top,"Только на этом устройстве","Vault скрывает чаты только в DGram на этом устройстве. В других клиентах они видны. Vault не шифрует всю базу Telegram отдельно.",null,null);
    }
    private void setBackgroundDelay(int seconds){
        if(!canEdit() || isPaused())return;
        MessagesController.getGlobalMainSettings().edit().putInt("dgram.vault.background",seconds).apply();
        populate();
    }
    private void tab(LinearLayout tabs,String id,String name){
        boolean selected=id.equals(folder);
        TextView view=label(name,16,selected?ink:muted,selected);
        view.setSelected(selected);
        view.setPadding(dp(15),dp(12),dp(15),dp(12));
        view.setMinimumHeight(dp(48));
        view.setGravity(android.view.Gravity.CENTER);
        view.setOnClickListener(v->selectFolder(id));
        tabs.addView(view,-2,-2);
        if(selected){
            android.graphics.drawable.GradientDrawable bar=new android.graphics.drawable.GradientDrawable();
            bar.setColor(accent);
            bar.setCornerRadius(dp(2));
            android.graphics.drawable.LayerDrawable layer=new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{bar});
            view.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
                layer.setLayerInset(0,dp(6),Math.max(0,b-t-dp(3)),dp(6),0);
                v.setBackground(layer);
            });
            view.post(()->{if(view.isAttachedToWindow())view.requestRectangleOnScreen(new android.graphics.Rect(0,0,view.getWidth(),view.getHeight()),true);});
        }
    }
    private void moveFolder(int delta){
        if(!canEdit())return;
        int at=index.order.indexOf(folder),next=at+delta;
        if(at<0 || next<0 || next>=index.order.size())return;
        Collections.swap(index.order,at,next);
        selectFolder(folder);
    }
    private void renderHidden(LinearLayout results,String raw){
        results.removeAllViews();
        if(!valid() || SharedConfig.appLocked || SharedConfig.isWaitingForPasscodeEnter)return;
        String q=raw.trim().toLowerCase(java.util.Locale.ROOT);
        ArrayList<Long> matches=new ArrayList<>();
        for(String value:ids(currentAccount)){
            if(index!=null && !"*".equals(folder) && !location(value).equals(folder))continue;
            long did;
            try{did=Long.parseLong(value);}catch(NumberFormatException invalid){continue;}
            if(unreadOnly && !hasUnread(getMessagesController().getDialog(did)))continue;
            if(q.isEmpty() || title(did).toLowerCase(java.util.Locale.ROOT).contains(q))matches.add(did);
        }
        java.util.Collections.sort(matches,(a,b)->{
            TLRPC.Dialog first=getMessagesController().getDialog(a),second=getMessagesController().getDialog(b);
            int byDate=Integer.compare(second==null?0:second.last_message_date,first==null?0:first.last_message_date);
            return byDate!=0?byDate:a.compareTo(b);
        });
        for(long did:matches){
            TLRPC.Dialog d=getMessagesController().getDialog(did);
            String date=d==null || d.last_message_date<=0?null:
                android.text.format.DateUtils.getRelativeTimeSpanString(d.last_message_date*1000L,
                    System.currentTimeMillis(),android.text.format.DateUtils.MINUTE_IN_MILLIS).toString();
            LinearLayout item=row(results,title(did),date,null,()->openHidden(did));
            item.setOnLongClickListener(v->{options(did);return true;});
            TextView menu=label("⋮",22,muted,true);
            menu.setGravity(android.view.Gravity.CENTER);
            menu.setContentDescription("Действия с чатом "+title(did));
            menu.setOnClickListener(v->options(did));
            item.removeViewAt(item.getChildCount()-1);
            item.addView(menu,dp(48),dp(48));
            if(hasUnread(d)){
                String count=d.unread_count>0?Integer.toString(d.unread_count):"•";
                TextView badge=label(count,13,readable(android.graphics.Color.WHITE,accent),true);
                badge.setContentDescription(d.unread_count>0?"Непрочитанных сообщений "+count:"Отмечено непрочитанным");
                badge.setGravity(android.view.Gravity.CENTER);
                badge.setMinWidth(dp(26));
                badge.setPadding(dp(7),0,dp(7),0);
                android.graphics.drawable.GradientDrawable chip=new android.graphics.drawable.GradientDrawable();
                chip.setColor(accent);
                chip.setCornerRadius(dp(13));
                badge.setBackground(chip);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(26));
                lp.setMarginEnd(dp(10));
                item.addView(badge,1,lp);
            }
            TLObject peer=peerObject(did);
            if(peer instanceof TLRPC.Chat || peer instanceof TLRPC.User){
                org.telegram.ui.Components.AvatarDrawable placeholder=new org.telegram.ui.Components.AvatarDrawable();
                placeholder.setInfo(currentAccount,peer);
                org.telegram.ui.Components.BackupImageView avatar=new org.telegram.ui.Components.BackupImageView(body.getContext());
                avatar.getImageReceiver().setAllowLoadingOnAttachedOnly(true);
                avatar.setRoundRadius(dp(24));
                avatar.setForUserOrChat(peer,placeholder);
                avatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                LinearLayout.LayoutParams photo=new LinearLayout.LayoutParams(dp(48),dp(48));
                photo.setMarginEnd(dp(12));
                item.addView(avatar,0,photo);
            }
        }
        if(matches.isEmpty())row(results,!q.isEmpty()?"Ничего не найдено":unreadOnly?"Нет непрочитанных":"Нет скрытых чатов",null,null,null);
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
                index.order.remove(id);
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
                    if(existing==null)index.order.add(f);
                    if(pending!=null)hidePicked(f);else selectFolder(f);
                }catch(Exception e){index=null;folder="";populate();}
            }).setNegativeButton("Отмена",null).create());
    }
    private void hidePicked(String destination){
        if(!canEdit() || pending==null || (!destination.isEmpty() && !index.names.has(destination)))return;
        ArrayList<Long> checked=new ArrayList<>();
        for(Long id:pending){
            if(id==null || id==0 || DialogObject.isFolderDialogId(id) || hidden(currentAccount,id))continue;
            if(getMessagesController().getDialog(id)!=null)checked.add(id);
        }
        if(checked.isEmpty()){
            Toast.makeText(body.getContext(),"Чаты больше недоступны",Toast.LENGTH_SHORT).show();
            finishFragment(false);
            return;
        }
        folder=destination;
        updateHidden(checked,true);
    }
    private void setHidden(long id,boolean hide){
        updateHidden(Collections.singletonList(id),hide);
    }
    private void updateHidden(java.util.List<Long> changes,boolean hide){
        if(!valid() || SharedConfig.appLocked || SharedConfig.isWaitingForPasscodeEnter || getParentActivity()==null)return;
        if(index==null && hide)return;
        Set<String> copy=new HashSet<>(ids(currentAccount));
        SharedPreferences.Editor editor=MessagesController.getMainSettings(currentAccount).edit();
        try{
            for(long id:changes){
                String keyId=Long.toString(id);
                if(hide){
                    copy.add(keyId);
                    index.folders.put(keyId,"*".equals(folder)?"":folder);
                }else{
                    copy.remove(keyId);
                    if(index!=null)index.folders.remove(keyId);
                }
            }
            if(index!=null){
                index.selected=folder;
                index.save(editor);
            }
        }catch(Exception failure){index=null;folder="*";error();populate();return;}
        editor.putStringSet(key(currentAccount),copy).apply();
        pending=null;
        if(hide)for(long id:changes)NotificationsController.getInstance(currentAccount).removeNotificationsForDialog(id);
        NotificationsController.getInstance(currentAccount).updateBadge();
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
    private boolean accessible(long did){
        return valid() && !isPaused() && getParentActivity()!=null && !SharedConfig.appLocked
            && !SharedConfig.isWaitingForPasscodeEnter && hidden(currentAccount,did);
    }
    private void options(long did){
        if(!accessible(did))return;
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(title(did)).setItems(
            index==null?new String[]{"Открыть","Вернуть в список чатов"}:new String[]{"Открыть","Вернуть в список чатов","Переместить"},(dialog,i)->{
                if(!valid() || SharedConfig.appLocked || SharedConfig.isWaitingForPasscodeEnter || !hidden(currentAccount,did))return;
                if(i==2){
                    ArrayList<String> keys=new ArrayList<>(),labels=new ArrayList<>();
                    keys.add("");labels.add("Без папки");
                    for(String f:index.order){keys.add(f);labels.add(index.names.optString(f));}
                    showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Переместить в").setItems(labels.toArray(new String[0]),(d,j)->{
                        if(!accessible(did) || !canEdit())return;
                        String destination=keys.get(j);
                        if(!destination.isEmpty() && !index.names.has(destination))return;
                        folder=destination;
                        setHidden(did,true);
                    }).create());return;
                }
                if(i==1){
                    showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Вернуть чат?")
                        .setMessage("Чат снова будет виден в обычном списке и поиске. Уведомления будут зависеть от настроек чата.")
                        .setNegativeButton("Отмена",null).setPositiveButton("Вернуть",(d,j)->{
                            if(accessible(did))setHidden(did,false);
                        }).create());
                    return;
                }
                openHidden(did);
            }).create());
    }
    private void openHidden(long did){
                if(!accessible(did))return;
                Bundle args = new Bundle();
                if (DialogObject.isEncryptedDialog(did)) args.putInt("enc_id", DialogObject.getEncryptedChatId(did));
                else if (did > 0) args.putLong("user_id", did);
                else args.putLong("chat_id", -did);
                ChatActivity chat = new ChatActivity(args);
                chat.setCurrentAccount(currentAccount);
                chat.dgramVaultOwner = user;
                chat.dgramAuthorizedDialog = did;
                presentFragment(chat);
    }
}
