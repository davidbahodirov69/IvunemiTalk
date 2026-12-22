package org.telegram.ui;

import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.text.Spanned;
import android.text.TextUtils;
import android.widget.Toast;
import com.google.mlkit.nl.languageid.LanguageIdentification;
import com.google.mlkit.nl.languageid.LanguageIdentifier;
import com.google.mlkit.nl.translate.*;
import org.telegram.messenger.*;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.ChatActivityEnterView;

/** Presentation and draft state belong to a single open conversation. */
final class DGramChat {
    private final ChatActivity page;
    private final SharedPreferences settings;
    private final String key;
    private final int ownerAccount;
    private final long ownerUser,ownerDialog;
    private int style, ticket;
    private boolean busy;
    private static final String[] names={"Как в приложении","Чёрная роза","Сиреневый вечер","Мята"};
    private static final int[] accents={0,0xffec86b1,0xffb6a2ed,0xff88cbbd};
    private static final int[] outgoing={0,0xfff5b8d0,0xffd8c6ff,0xffb3e5db};
    private static final int[] incoming={0,0xf51e1820,0xf51f1a29,0xf5142221};

    DGramChat(ChatActivity page,int account,long dialog){
        this.page=page;
        ownerAccount=account;
        ownerUser=UserConfig.getInstance(account).getClientUserId();
        ownerDialog=dialog;
        settings=MessagesController.getMainSettings(account);
        key="dgram.chat.style."+UserConfig.getInstance(account).getClientUserId()+"."+dialog;
        style=settings.getInt(key,0);
        if(style<0 || style>=names.length)style=0;
    }
    private boolean sameChat(){
        return page.getParentActivity()!=null && !page.isPaused() && !SharedConfig.appLocked &&
            !SharedConfig.isWaitingForPasscodeEnter && ownerUser!=0 && page.getCurrentAccount()==ownerAccount &&
            page.getDialogId()==ownerDialog && UserConfig.getInstance(ownerAccount).getClientUserId()==ownerUser;
    }
    private boolean allowTemplates(){
        return sameChat() && !DialogObject.isEncryptedDialog(ownerDialog) && !page.isPeerNoForwards()
            && !DGramVaultActivity.hidden(ownerAccount,ownerDialog);
    }
    boolean gesture(String name,boolean fallback){
        return settings.getBoolean(key+".gesture."+name,DGramSettingsActivity.flag(name,fallback));
    }
    int doubleAction(String name){
        String pref=key+".gesture."+name;
        if(!settings.contains(pref))return DGramSettingsActivity.doubleAction(name);
        if(!settings.getBoolean(pref,true))return 0;
        return settings.getInt(pref+".action",1)==2?2:1;
    }
    void gestures(){
        if(!sameChat())return;
        String[] keys={"swipe","doubleIn","doubleOut","hideKeyboardOnScroll"};
        String[] labels={"Ответ свайпом","Двойное нажатие по входящим","Двойное нажатие по исходящим","Скрытие клавиатуры при прокрутке"};
        String[] items=new String[keys.length+1];
        for(int i=0;i<keys.length;i++){
            String status=(i==1 || i==2)?DGramSettingsActivity.DOUBLE_ACTIONS[doubleAction(keys[i])]:(gesture(keys[i],i!=3)?"Вкл.":"Выкл.");
            items[i]=labels[i]+" · "+status+(settings.contains(key+".gesture."+keys[i])?"":" (общее)");
        }
        items[keys.length]="Вернуть общие настройки";
        page.showDialog(new AlertDialog.Builder(page.getParentActivity()).setTitle("Жесты этого чата")
            .setItems(items,(d,i)->{
                if(!sameChat())return;
                if(i==keys.length){
                    SharedPreferences.Editor editor=settings.edit();
                    for(String name:keys)editor.remove(key+".gesture."+name).remove(key+".gesture."+name+".action");
                    editor.apply();
                    return;
                }
                String pref=key+".gesture."+keys[i];
                if(i==1 || i==2){
                    page.showDialog(new AlertDialog.Builder(page.getParentActivity()).setTitle(labels[i])
                        .setItems(new String[]{"Как в приложении","Выключено","Быстрая реакция","Ответить"},(which,n)->{
                            if(!sameChat())return;
                            if(n==0)settings.edit().remove(pref).remove(pref+".action").apply();
                            else settings.edit().putBoolean(pref,n>1).putInt(pref+".action",n-1).apply();
                        }).create());
                    return;
                }
                page.showDialog(new AlertDialog.Builder(page.getParentActivity()).setTitle(labels[i])
                    .setItems(new String[]{"Как в приложении","Включить","Выключить"},(choice,n)->{
                        if(!sameChat())return;
                        if(n==0)settings.edit().remove(pref).apply();
                        else settings.edit().putBoolean(pref,n==1).apply();
                    }).create());
            }).create());
    }
    boolean custom(){return style!=0;}
    int color(int k) {

            if(k==Theme.key_chat_outBubble) return outgoing[style];
            if(k==Theme.key_chat_outBubbleSelected) return accents[style];
            if(k==Theme.key_chat_inBubble) return incoming[style];
            if(k==Theme.key_chat_inBubbleSelected) return androidx.core.graphics.ColorUtils.blendARGB(incoming[style],accents[style],.28f);
            if(k==Theme.key_chat_outBubbleGradient1 || k==Theme.key_chat_outBubbleGradient2 || k==Theme.key_chat_outBubbleGradient3 || k==Theme.key_chat_outBubbleGradientAnimated) return 0;
            if(k==Theme.key_chat_messageTextOut) return 0xff1d141b;
            if(k==Theme.key_chat_messageLinkOut || k==Theme.key_chat_outTimeText || k==Theme.key_chat_outReplyLine || k==Theme.key_chat_outReplyNameText || k==Theme.key_chat_outSentCheck || k==Theme.key_chat_outSentCheckRead) return 0xff473346;
            if(k==Theme.key_chat_messageTextIn) return 0xfff5f5f5;
            if(k==Theme.key_chat_inTimeText) return 0xffc7bdc8;
            if(k==Theme.key_chat_inReplyNameText || k==Theme.key_chat_inReplyLine || k==Theme.key_chat_messagePanelSend || k==Theme.key_chat_messageLinkIn) return accents[style];
            return Integer.MIN_VALUE;
    }
    void choose(Runnable refresh){
        page.showDialog(new AlertDialog.Builder(page.getParentActivity())
            .setTitle("Оформление только на этом устройстве")
            .setItems(names,(d,i)->{
                style=i;
                if(i==0)settings.edit().remove(key).apply();else settings.edit().putInt(key,i).apply();
                refresh.run();
            }).create());
    }
    Drawable wallpaper(){
        return !custom()?null:new Petals(accents[style]);
    }
    static final class Petals extends Drawable {
        private int opacity=255;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path ribbon=new Path();
        final int accent;
        Shader glow,edge;
        final boolean solid;
        Petals(int accent){this(accent,true);}
        Petals(int accent,boolean solid){this.accent=accent;this.solid=solid;}
        @Override protected void onBoundsChange(Rect r){
            int w=r.width(),h=r.height();
            if(w<=0 || h<=0)return;
            int clear=accent & 0x00ffffff;
            glow=new RadialGradient(.77f*w,.24f*h,w*.73f,clear|0x35000000,clear,Shader.TileMode.CLAMP);
            edge=new LinearGradient(0,0,w,0,new int[]{clear,clear|0x50000000,clear|0xa8000000,clear},null,Shader.TileMode.CLAMP);
            ribbon.rewind();
            ribbon.moveTo(0,.29f*h);
            ribbon.cubicTo(.36f*w,.04f*h,.62f*w,.42f*h,w,.19f*h);
            ribbon.cubicTo(.62f*w,.38f*h,.4f*w,.04f*h,0,.29f*h);
            ribbon.close();
        }
        @Override public void draw(Canvas c){
            Rect r=getBounds();
            if(glow==null)return;
            int save=c.save();
            c.translate(r.left,r.top);
            if(solid){
                p.setShader(null);p.setColor(0xff08080b);p.setAlpha(opacity);
                c.drawRect(0,0,r.width(),r.height(),p);
            }
            p.setColor(Color.WHITE);p.setAlpha(opacity);
            for(int i=0;i<2;i++){
                p.setShader(glow);c.drawRect(0,0,r.width(),r.height(),p);
                p.setShader(edge);c.drawPath(ribbon,p);
                c.rotate(180,r.width()/2f,r.height()/2f);
            }
            c.restoreToCount(save);
        }
        @Override public void setAlpha(int alpha){opacity=alpha;invalidateSelf();}
        @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    void leave(){ticket++;busy=false;}
    private boolean active(int id){
        return ticket==id && sameChat() && !page.isPaused() && page.getParentActivity()!=null &&
            !SharedConfig.appLocked && !SharedConfig.isWaitingForPasscodeEnter;
    }
    private void hint(String message){
        if(page.getParentActivity()!=null)Toast.makeText(page.getParentActivity(),message,Toast.LENGTH_SHORT).show();
    }
    void replies(ChatActivityEnterView field){
        if(field==null || field.isEditingMessage() || field.isRecordingAudioVideo())return;
        if(!allowTemplates()){
            hint("Общие шаблоны недоступны в защищённой переписке");return;
        }
        String slot="dgram.replies."+UserConfig.getInstance(page.getCurrentAccount()).getClientUserId();
        java.util.TreeSet<String> values=new java.util.TreeSet<>(settings.getStringSet(slot,java.util.Collections.emptySet()));
        java.util.ArrayList<String> labels=new java.util.ArrayList<>(values);
        labels.add("＋  Создать общий шаблон");
        page.showDialog(new AlertDialog.Builder(page.getParentActivity()).setTitle("Шаблоны аккаунта")
            .setItems(labels.toArray(new String[0]),(d,i)->{
                if(!allowTemplates())return;
                if(i==labels.size()-1){
                    android.widget.EditText input=new android.widget.EditText(page.getParentActivity());
                    input.setHint("Без паролей и личных данных");input.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
                    input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(512)});
                    page.showDialog(new AlertDialog.Builder(page.getParentActivity()).setTitle("Доступен во всех чатах аккаунта").setView(input)
                        .setPositiveButton("Сохранить",(a,b)->{
                            if(!allowTemplates())return;
                            String s=input.getText().toString().trim();
                            if(values.size()>=40){hint("До 40 шаблонов");return;}
                            if(!s.isEmpty()){values.add(s);settings.edit().putStringSet(slot,values).apply();}
                        }).setNegativeButton("Отмена",null).create());
                }else{
                    String text=labels.get(i);
                    page.showDialog(new AlertDialog.Builder(page.getParentActivity()).setMessage(text)
                        .setPositiveButton("Вставить",(a,b)->{
                            if(!allowTemplates() || field.isEditingMessage() || field.isRecordingAudioVideo())return;
                            CharSequence existing=field.getFieldText();
                            field.setFieldText(TextUtils.isEmpty(existing)?text:TextUtils.concat(existing," ",text));
                        }).setNegativeButton("Отмена",null).setNeutralButton("Удалить",(a,b)->{
                            if(!allowTemplates())return;
                            values.remove(text);settings.edit().putStringSet(slot,values).apply();
                        }).create());
                }
            }).create());
    }
    private boolean canCalculate(ChatActivityEnterView field){
        return field!=null && !busy && allowTemplates() && !page.isPaused() && page.getParentActivity()!=null
            && !field.isEditingMessage() && !field.isRecordingAudioVideo();
    }
    private boolean plain(CharSequence value){
        return !TextUtils.isEmpty(value) && value.length()<=160 && (!(value instanceof Spanned)
            || ((Spanned)value).getSpans(0,value.length(),android.text.style.CharacterStyle.class).length==0);
    }
    void calculate(ChatActivityEnterView field){
        if(!canCalculate(field)){hint("Вычисления в этом режиме недоступны");return;}
        CharSequence value=field.getFieldText();
        if(!plain(value)){hint("Введите выражение до 160 знаков без форматирования, например (12 + 3) × 2");return;}
        String original=value.toString();
        page.showDialog(new AlertDialog.Builder(page.getParentActivity()).setTitle("Вычисления в черновике")
            .setItems(DGramCalculator.OPTIONS,(dialog,index)->{
                if(!canCalculate(field))return;
                String result;
                try {result=DGramCalculator.convert(original,index);}
                catch(IllegalArgumentException | ArithmeticException invalid){
                    if(index==15){hint("Введите дату и время UTC, затем зону, например 2026-01-31 14:30 Asia/Tashkent");return;}
                    if(index==16){hint("Сумма, валюта, ваш курс за единицу, целевая валюта. Пример 100 USD 0,9 EUR");return;}
                    hint(index==8?"Введите время UTC в формате 2026-01-31 14:30":"Проверьте числа, скобки и деление на ноль");return;
                }
                page.showDialog(new AlertDialog.Builder(page.getParentActivity()).setTitle(DGramCalculator.OPTIONS[index])
                    .setMessage(original+"\n→ "+result)
                    .setNegativeButton("Отмена",null)
                    .setPositiveButton("Заменить черновик",(d,i)->{
                        if(!canCalculate(field))return;
                        if(!plain(field.getFieldText()) || !TextUtils.equals(original,field.getFieldText())){
                            hint("Черновик изменился");return;
                        }
                        field.setFieldText(result);
                    }).create());
            }).create());
    }
    void draft(ChatActivityEnterView field){
        if(field==null || field.isEditingMessage() || field.isRecordingAudioVideo() || busy)return;
        int account=page.getCurrentAccount();
        long dialog=page.getDialogId();
        if(DialogObject.isEncryptedDialog(dialog) || page.isPeerNoForwards()){
            hint("Перевод черновика недоступен в защищённой переписке");
            return;
        }
        String target=DGramLanguages.draftTarget(account,dialog);
        CharSequence value=field.getFieldText();
        if(!DGramSettingsActivity.localTranslation()){
            hint("Включите локальный перевод в настройках DGram");return;
        }
        if(target==null || TextUtils.isEmpty(value)){
            if(target==null)hint("Выберите язык для этой переписки");
            page.presentFragment(new DGramLanguages(account,dialog));return;
        }
        if(value instanceof Spanned && ((Spanned)value).getSpans(0,value.length(),android.text.style.CharacterStyle.class).length!=0){
            hint("Перевод доступен для текста без форматирования");return;
        }
        final String original=value.toString();
        final int id=++ticket;
        busy=true;
        hint("Определяю язык. Недостающие модели загрузятся по Wi-Fi.");
        LanguageIdentifier identifier=LanguageIdentification.getClient();
        identifier.identifyLanguage(original).addOnCompleteListener(detected->{
            identifier.close();
            if(!active(id)){if(ticket==id)busy=false;return;}
            String source=detected.isSuccessful()?TranslateLanguage.fromLanguageTag(detected.getResult()):null;
            if(source==null || source.equals(target)){
                busy=false;hint(source==null?"Язык не определён или недоступен":"Текст уже на выбранном языке");return;
            }
            Translator client=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build());
            client.downloadModelIfNeeded(new com.google.mlkit.common.model.DownloadConditions.Builder().requireWifi().build()).onSuccessTask(v->client.translate(original)).addOnCompleteListener(result->{
                client.close();
                if(ticket==id)busy=false;
                if(!active(id) || page.isPeerNoForwards() || page.getCurrentAccount()!=account || page.getDialogId()!=dialog || !DGramSettingsActivity.localTranslation() ||
                    !target.equals(DGramLanguages.draftTarget(account,dialog)) || !TextUtils.equals(original,field.getFieldText()))return;
                if(!result.isSuccessful() || TextUtils.isEmpty(result.getResult())){
                    page.showDialog(new AlertDialog.Builder(page.getParentActivity()).setTitle("Перевод не выполнен")
                        .setMessage("Проверьте Wi-Fi и наличие пакетов "+source+" → "+target+". Текст черновика сохранён.")
                        .setPositiveButton("Повторить",(d,i)->{
                            if(active(id) && page.getDialogId()==dialog && TextUtils.equals(original,field.getFieldText()))draft(field);
                        }).setNegativeButton("Отмена",null).create());
                    return;
                }
                String translated=result.getResult();
                page.showDialog(new AlertDialog.Builder(page.getParentActivity()).setTitle("Перевод · "+source+" → "+target)
                    .setMessage(translated)
                    .setPositiveButton("Вставить в черновик",(d,i)->{
                        if(active(id) && page.getCurrentAccount()==account && !page.isPeerNoForwards() && DGramSettingsActivity.localTranslation() && !field.isEditingMessage() && !field.isRecordingAudioVideo() &&
                            page.getDialogId()==dialog && TextUtils.equals(original,field.getFieldText()))
                            field.setFieldText(translated);
                    }).setNegativeButton("Отмена",null).create());
            });
        });
    }
}
