package org.telegram.ui;

import android.graphics.*;
import android.text.*;
import android.view.MotionEvent;
import android.widget.Toast;
import com.google.mlkit.nl.languageid.*;
import com.google.mlkit.nl.translate.*;
import org.telegram.messenger.*;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.ActionBar.Theme;
import java.util.*;
import static org.telegram.messenger.AndroidUtilities.dp;

/** One foreground conversation. Never change a Telegram message, entity range or server translation. */
public final class DGramIncoming {
    private final ChatActivity page;
    private final int account;
    private final long dialog;
    private final LinkedHashMap<ChatMessageCell,MessageObject> pending=new LinkedHashMap<>();
    private final LinkedHashMap<String,String[]> recent=new LinkedHashMap<>();
    private final Set<ChatMessageCell> visible=Collections.newSetFromMap(new WeakHashMap<ChatMessageCell,Boolean>());
    private int epoch;
    private LanguageIdentifier detector;
    private Translator engine;
    private String engineLanguage;
    private void releaseModels(){
        if(detector!=null){detector.close();detector=null;}
        if(engine!=null){engine.close();engine=null;}
        engineLanguage=null;
    }
    private void modelFailure(int token){
        if(token!=epoch)return;
        working=false;
        target=null;
        pending.clear();
        releaseModels();
        warn("Локальный перевод недоступен. Проверьте установленные языки.");
    }
    private boolean enabled,working,warned,offered;
    private void offerPackages(int token,String source){
        if(offered || !active(token) || page.isPeerNoForwards())return;
        offered=true;
        DGramLanguages.checkPair(source,target,missing->{
            if(!active(token) || page.isPeerNoForwards() || page.getParentActivity()==null)return;
            if(missing==null){warn("Не удалось проверить языковые пакеты");return;}
            if(missing.isEmpty()){warn("Ошибка локального перевода "+source+" → "+target+". Пакеты установлены.");return;}
            page.showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(page.getParentActivity())
                .setTitle("Перевод "+source+" → "+target)
                .setMessage("Скачать по Wi-Fi недостающие пакеты ("+TextUtils.join(", ",missing)+") и повторить перевод на устройстве?")
                .setNegativeButton("Отмена",null)
                .setPositiveButton("Скачать",(d,i)->{
                    if(!active(token) || page.isPeerNoForwards())return;
                    Toast.makeText(page.getParentActivity(),"Ожидание Wi-Fi или загрузка пакетов…",Toast.LENGTH_SHORT).show();
                    DGramLanguages.downloadPair(missing,success->{
                        if(!active(token) || page.isPeerNoForwards())return;
                        if(success)start();
                        else {
                            offered=false;
                            page.showDialog(new org.telegram.ui.ActionBar.AlertDialog.Builder(page.getParentActivity())
                                .setTitle("Не удалось загрузить пакеты")
                                .setMessage("Проверьте Wi-Fi и свободное место.")
                                .setNegativeButton("Отмена",null)
                                .setPositiveButton("Повторить",(dialogButton,which)->offerPackages(token,source)).create());
                        }
                    });
                }).create());
        });
    }
    private DGramFilters.Rules filters;
    private String target;
    DGramIncoming(ChatActivity p,int a,long d){page=p;account=a;dialog=d;}
    void stop(){
        epoch++;enabled=false;filters=null;target=null;working=false;offered=false;pending.clear();recent.clear();warned=false;
        releaseModels();
        for(ChatMessageCell c:new ArrayList<>(visible)) if(c!=null)c.roseSetCard(null);
    }
    void start(){
        stop();
        if(DialogObject.isEncryptedDialog(dialog) || page.isPeerNoForwards())return;
        filters=new DGramFilters.Rules(account,dialog);
        if(DGramLanguages.auto(account,dialog)){
            target=DGramLanguages.incoming(account,dialog);
            if(target==null)warn("Выберите язык DGram Translate");
        }
        enabled=target!=null || !filters.terms.isEmpty();
        for(ChatMessageCell c:new ArrayList<>(visible))if(c!=null)attach(c);
    }
    private void warn(String s){
        if(!warned && page.getParentActivity()!=null){
            warned=true;Toast.makeText(page.getParentActivity(),s,Toast.LENGTH_LONG).show();
        }
    }
    private boolean active(int token){
        return enabled && token==epoch && !page.isPaused() && !SharedConfig.appLocked &&
            !SharedConfig.isWaitingForPasscodeEnter && page.getDialogId()==dialog && page.getCurrentAccount()==account;
    }
    public void detach(ChatMessageCell c){
        visible.remove(c);pending.remove(c);c.roseSetCard(null);
    }
    public void attach(ChatMessageCell c){
        visible.add(c);pending.remove(c);
        MessageObject m=c.getMessageObject();
        if(!enabled || !eligible(m)) {c.roseSetCard(null);return;}
        if(filters!=null && filters.matches(m.messageOwner.message)){
            c.roseSetCard(new Card(c,m,null,"Текст свёрнут по вашему фильтру",false));
            return;
        }
        if(target==null){c.roseSetCard(null);return;}
        pending.put(c,m);pump();
    }
    private boolean eligible(MessageObject m){
        if(m==null || m.deleted || m.isEphemeral() || page.isPeerNoForwards() || m.messageOwner==null || m.getDialogId()!=dialog || m.type!=MessageObject.TYPE_TEXT ||
            m.isOutOwner() || m.isSponsored() || m.isSecret() || m.translated || m.getId()<=0 ||
            m.messageOwner.ttl!=0 || m.messageOwner.ttl_period!=0 || m.messageOwner.noforwards ||
            !TextUtils.equals(m.messageText,m.messageOwner.message) || TextUtils.isEmpty(m.messageOwner.message) ||
            m.messageOwner.message.length()>4096)return false;
        for(org.telegram.tgnet.TLRPC.MessageEntity e:m.messageOwner.entities)
            if(e instanceof org.telegram.tgnet.TLRPC.TL_messageEntitySpoiler)return false;
        return true;
    }
    private void pump(){
        if(working || !active(epoch))return;
        while(!pending.isEmpty()){
            ChatMessageCell c=pending.keySet().iterator().next();
            MessageObject m=pending.remove(c);
            if(m!=c.getMessageObject() || !eligible(m))continue;
            String input=m.messageOwner.message;
            String[] hit=recent.get(input);
            if(hit!=null){show(c,m,hit);continue;}
            working=true;
            int token=epoch;
            try {
            if(detector==null)detector=LanguageIdentification.getClient();
            detector.identifyLanguage(input).addOnCompleteListener(t->{
                if(token!=epoch)return;
                if(!active(token)){working=false;return;}
                if(!visible.contains(c) || c.getMessageObject()!=m || !eligible(m) || !input.equals(m.messageOwner.message)){
                    working=false;pump();return;
                }
                if(!t.isSuccessful() || t.getResult()==null){working=false;warn("Не удалось определить язык");pump();return;}
                String tag=t.getResult();
                String source=TranslateLanguage.fromLanguageTag(tag);
                if(source==null || source.equals(target)){
                    if(source==null && !"und".equals(tag))warn("Нет локальной модели для языка "+tag);
                    done(token,c,m,input,source,null);return;
                }
                try {
                if(engine==null || !source.equals(engineLanguage)){
                    if(engine!=null){engine.close();engine=null;}
                    engine=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build());
                    engineLanguage=source;
                }
                engine.translate(input).addOnCompleteListener(result->{
                    if(active(token) && !result.isSuccessful() && visible.contains(c) && c.getMessageObject()==m && eligible(m))
                        offerPackages(token,source);
                    done(token,c,m,input,source,result.isSuccessful()?result.getResult():null);
                });
                } catch(RuntimeException unavailable){modelFailure(token);}
            });
            } catch(RuntimeException unavailable){modelFailure(token);}
            return;
        }
    }
    private void done(int token,ChatMessageCell c,MessageObject m,String input,String source,String output){
        if(token!=epoch)return;
        working=false;
        if(!active(token))return;
        if(page.isPeerNoForwards()){stop();return;}
        if(!eligible(m) || !input.equals(m.messageOwner.message)){pump();return;}
        String[] data={source,output};
        if(recent.size()>=64)recent.remove(recent.keySet().iterator().next());
        if(output!=null || source==null || source.equals(target))recent.put(input,data);
        if(visible.contains(c) && c.getMessageObject()==m && eligible(m) && input.equals(m.messageOwner.message))show(c,m,data);
        pump();
    }
    private void show(ChatMessageCell c,MessageObject m,String[] data){
        if(TextUtils.isEmpty(data[1]) || data[1].equals(m.messageOwner.message))return;
        c.roseSetCard(new Card(c,m,data[0]+" → "+target,data[1],DGramLanguages.both(account,dialog)));
    }

    public static final class Card {
        final ChatMessageCell cell;
        final MessageObject owner;
        final String original,pair,output;
        final TextPaint body=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        StaticLayout layout;
        int width,height;
        boolean both,pressed;
        Card(ChatMessageCell c,MessageObject m,String p,String text,boolean together){
            cell=c;owner=m;original=m.messageOwner.message;pair=p;output=text;both=together;
            body.setTextSize(dp(16));paint.setTextSize(dp(13));
        }
        public boolean valid(){
            return owner==cell.getMessageObject() && owner.messageOwner!=null && !owner.deleted && !owner.translated
                && !owner.messageOwner.noforwards && owner.messageOwner.ttl==0 && owner.messageOwner.ttl_period==0
                && original.equals(owner.messageOwner.message);
        }
        public boolean hide(){return valid() && !both;}
        public int measure(int w){
            if(!valid())return 0;
            int next=Math.max(1,Math.min(dp(360),w-dp(88)));
            if(layout==null || width!=next){
                width=next;
                layout=StaticLayout.Builder.obtain(output,0,output.length(),body,width).setIncludePad(false).build();
                height=layout.getHeight()+dp(82);
            }
            return height;
        }
        public String action(){return both?(pair==null?"Свернуть снова":"Только перевод"):"Показать оригинал";}
        public void toggle(){both=!both;cell.invalidate();}
        public boolean touch(MotionEvent e){
            if(!valid() || layout==null)return false;
            float y=e.getY()-cell.getHeight()+height;
            boolean inside=y>=height-dp(46) && y<height && e.getX()>=dp(48) && e.getX()<=dp(72)+width;
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN)pressed=inside;
            if(!pressed)return false;
            if(e.getActionMasked()==MotionEvent.ACTION_UP && inside)toggle();
            if(!inside || e.getActionMasked()==MotionEvent.ACTION_CANCEL || e.getActionMasked()==MotionEvent.ACTION_UP)pressed=false;
            return true;
        }
        public void draw(Canvas canvas){
            if(!valid() || layout==null)return;
            int save=canvas.save();
            canvas.translate(dp(48),cell.getHeight()-height);
            int panel=Theme.getColor(Theme.key_dialogBackground)|0xff000000;
            paint.setColor(panel);
            canvas.drawRoundRect(0,dp(3),width+dp(24),height-dp(4),dp(16),dp(16),paint);
            paint.setColor(RosePage.readable(Theme.getColor(Theme.key_dialogButton),panel));
            canvas.drawText(pair==null?"Фильтр DGram":"DGram Translate  ·  "+pair,dp(12),dp(23),paint);
            canvas.drawText(action(),dp(12),height-dp(18),paint);
            body.setColor(RosePage.readable(Theme.getColor(Theme.key_dialogTextBlack),panel));
            canvas.translate(dp(12),dp(33));layout.draw(canvas);canvas.restoreToCount(save);
        }
    }
}
