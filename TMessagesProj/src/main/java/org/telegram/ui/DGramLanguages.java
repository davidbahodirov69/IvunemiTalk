package org.telegram.ui;

import android.widget.*;
import android.text.*;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.TranslateRemoteModel;
import com.google.mlkit.common.model.RemoteModelManager;
import com.google.mlkit.common.model.DownloadConditions;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import java.util.*;
import static org.telegram.messenger.AndroidUtilities.dp;

public final class DGramLanguages extends RosePage {
    interface PairCheck { void complete(List<String> missing); }
    interface DownloadResult { void complete(boolean success); }

    static void checkPair(String from,String to,PairCheck callback){
        RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel.class)
            .addOnCompleteListener(task->{
                if(!task.isSuccessful()){callback.complete(null);return;}
                Set<String> installed=new HashSet<>();
                installed.add("en");
                for(TranslateRemoteModel model:task.getResult())installed.add(model.getLanguage());
                List<String> missing=new ArrayList<>();
                if(!installed.contains(from))missing.add(from);
                if(!installed.contains(to))missing.add(to);
                callback.complete(missing);
            });
    }
    static void downloadPair(List<String> missing,DownloadResult callback){
        List<com.google.android.gms.tasks.Task<?>> jobs=new ArrayList<>();
        DownloadConditions wifi=new DownloadConditions.Builder().requireWifi().build();
        for(String language:missing){
            TranslateRemoteModel model=new TranslateRemoteModel.Builder(language).build();
            jobs.add(RemoteModelManager.getInstance().download(model,wifi));
        }
        com.google.android.gms.tasks.Tasks.whenAll(jobs).addOnCompleteListener(t->callback.complete(t.isSuccessful()));
    }
    private final String key;
    private static android.content.SharedPreferences prefs(){return MessagesController.getGlobalMainSettings();}
    static boolean auto(int account,long dialog){
        return DGramSettingsActivity.localTranslation() && prefs().getBoolean("dgram.auto",false)
            && prefs().getBoolean(key(account,dialog)+".on",true);
    }
    static boolean both(int account,long dialog){
        return prefs().getBoolean(key(account,dialog)+".both",prefs().getBoolean("dgram.both",true));
    }
    static String incoming(int account,long dialog){
        String fallback=TranslateLanguage.fromLanguageTag(org.telegram.messenger.LocaleController.getInstance().getCurrentLocale().toLanguageTag());
        return target(account,dialog,fallback);
    }
    private void toggle(LinearLayout group,String title,String sub,String id,boolean fallback){
        boolean state=prefs().getBoolean(id,fallback);
        row(group,title,sub,state,()->{prefs().edit().putBoolean(id,!state).apply();populate();});
    }
    private final RemoteModelManager models = RemoteModelManager.getInstance();
    private final Set<String> failures=new HashSet<>(),deleting=new HashSet<>();
    private boolean installedOnly;
    private String previousQuery="";
    private final Set<String> available = new HashSet<>(), busy = new HashSet<>();
    private final List<String> languages = new ArrayList<>(TranslateLanguage.getAllLanguages());
    private LinearLayout list;
    private EditText search;
    private TextView summary;
    private int request;
    private boolean destroyed;

    private static String key(int account,long dialog) {
        return dialog == 0 ? "dgram.lang.default" :
            "dgram.lang." + UserConfig.getInstance(account).getClientUserId() + "." + dialog;
    }
    public DGramLanguages(int account,long dialog) {
        key = key(account,dialog);
        final List<String> priority=Arrays.asList("ru","ko","en","zh","uz");
        Collections.sort(languages,(a,b)->{
            int left=priority.indexOf(a),right=priority.indexOf(b);
            if(left<0 && right<0)return name(a).compareToIgnoreCase(name(b));
            return Integer.compare(left<0?priority.size():left,right<0?priority.size():right);
        });
    }
    public static String target(int account,long dialog,String fallback) {
        android.content.SharedPreferences p=MessagesController.getGlobalMainSettings();
        String value=p.getString(key(account,dialog),p.getString(key(account,0),null));
        return value!=null && TranslateLanguage.getAllLanguages().contains(value) ? value : fallback;
    }
    private static String name(String code) {
        return Locale.forLanguageTag(code).getDisplayLanguage(new Locale("ru"));
    }
    @Override String title() { return "DGram Translate"; }
    @Override void populate() {
        if(search!=null)previousQuery=search.getText().toString();
        body.removeAllViews();
        boolean global=key.equals(key(0,0));
        LinearLayout controls=card("На устройстве");
        toggle(controls,"Автоперевод во всех чатах","Для входящих текстов. Скачайте нужные пакеты ниже.","dgram.auto",false);
        if(!global) toggle(controls,"Разрешить в этом чате","При включённом автопереводе",key+".on",true);
        toggle(controls,"Оригинал рядом с переводом","Нажмите на карточку, чтобы сменить вид",global?"dgram.both":key+".both",global || prefs().getBoolean("dgram.both",true));
        if(!global)row(controls,"Язык черновика", "По умолчанию совпадает с языком перевода",null,()->outgoing());
        if(!DGramSettingsActivity.localTranslation())row(controls,"Локальный перевод выключен","Включите его в настройках DGram",null,null);
        if(!languages.contains("uz"))row(controls,"Узбекский пока недоступен","В ML Kit нет локальной модели. Текст не отправляется в облако.",null,null);
        row(controls,"Google ML Kit","Автоперевод использует только установленные пакеты. Машинный перевод может содержать ошибки.",null,null);
        LinearLayout header=card(null);
        summary=label("",16,ink,true);
        summary.setPadding(dp(16),dp(14),dp(16),dp(12));
        header.addView(summary);
        row(header, global ? "Как в Telegram" : "Использовать общий язык", "Сбросить выбор",null,()->choose(null));
        search=new EditText(body.getContext());
        search.setHint("Язык или код");
        search.setText(previousQuery);
        search.setSelection(previousQuery.length());
        search.setSingleLine();
        search.setTextColor(ink);
        search.setHintTextColor(muted);
        search.setPadding(dp(16),dp(14),dp(16),dp(14));
        header.addView(search,-1,-2);
        row(header,"Только установленные","Включая базовый английский",installedOnly,()->{installedOnly=!installedOnly;populate();});
        list=card("Языки и пакеты");
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable e){ render(); }
        });
        render();
        refresh();
    }
    static String draftTarget(int a,long d){
        return prefs().getString(key(a,d)+".draft",target(a,d,null));
    }
    private void outgoing(){
        String[] items=new String[languages.size()+1];
        items[0]="Как для входящих";
        String selected=prefs().getString(key+".draft",null);
        for(int i=0;i<languages.size();i++)items[i+1]=(languages.get(i).equals(selected)?"✓  ":"")+name(languages.get(i));
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Язык черновика").setItems(items,(d,i)->{
            prefs().edit().putString(key+".draft",i==0?null:languages.get(i-1)).apply();
        }).create());
    }
    private void choose(String code) {
        MessagesController.getGlobalMainSettings().edit().putString(key,code).apply();
        render();
    }
    private void refresh() {
        int id=++request;
        models.getDownloadedModels(TranslateRemoteModel.class).addOnCompleteListener(t->{
            if(destroyed || id!=request) return;
            if(t.isSuccessful()){
                available.clear();
                for(TranslateRemoteModel m:t.getResult()) available.add(m.getLanguage());
                render();
            } else toast("Не удалось прочитать список пакетов");
        });
    }
    private void render() {
        String selected=MessagesController.getGlobalMainSettings().getString(key,null);
        summary.setText((key.equals(key(0,0))?"Общий язык":"Язык этого чата")+" · "+
            (selected==null?"по умолчанию":name(selected))+"\nИсходный язык определяется автоматически");
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        list.removeAllViews();
        for(String code:languages){
            if(installedOnly && !"en".equals(code) && !available.contains(code) && !busy.contains(code) && !failures.contains(code))continue;
            Locale l=Locale.forLanguageTag(code);
            String terms=name(code)+" "+l.getDisplayLanguage(l)+" "+l.getDisplayLanguage(Locale.ENGLISH)+" "+code;
            if(!terms.toLowerCase(Locale.ROOT).contains(q)) continue;
            String state=code.equals("en")?"Базовый язык":busy.contains(code)?(deleting.contains(code)?"Удаление…":"Ожидание Wi-Fi или загрузка…"):failures.contains(code)?"Ошибка · повторить":available.contains(code)?"Загружен":"По запросу";
            LinearLayout entry=row(list,(code.equals(selected)?"✓  ":"")+name(code),code+" · "+state,null,()->options(code));
            entry.setPadding(dp(16),dp(5),dp(16),dp(5));
            if(busy.contains(code)){
                ProgressBar progress=new ProgressBar(body.getContext());
                progress.setIndeterminate(true);
                entry.addView(progress,0,new LinearLayout.LayoutParams(dp(24),dp(24)));
            }
        }
        if(list.getChildCount()==0) row(list,"Язык не найден","Показаны языки локального перевода ML Kit",null,null);
    }
    private void options(String code) {
        if(busy.contains(code)) return;
        boolean remove=available.contains(code);
        String operation=remove?"Удалить пакет":"Скачать пакет по Wi-Fi";
        if(failures.contains(code))operation=remove?"Повторить удаление":"Повторить загрузку по Wi-Fi";
        String[] actions=code.equals("en")?new String[]{"Выбрать"}:
            new String[]{"Выбрать",operation};
        showDialog(new AlertDialog.Builder(getParentActivity()).setTitle(name(code)).setItems(actions,(d,i)->{
            if(i==0){ choose(code); return; }
            if(!busy.add(code)) return;
            failures.remove(code);
            if(remove)deleting.add(code);
            render();
            TranslateRemoteModel m=new TranslateRemoteModel.Builder(code).build();
            com.google.android.gms.tasks.Task<Void> task=remove?models.deleteDownloadedModel(m):
                models.download(m,new DownloadConditions.Builder().requireWifi().build());
            task.addOnCompleteListener(t->{
                busy.remove(code);
                if(destroyed) return;
                deleting.remove(code);
                if(!t.isSuccessful()){
                    failures.add(code);
                    toast(remove?"Не удалось удалить пакет":"Проверьте Wi-Fi и свободное место");
                }else{
                    if(remove)available.remove(code);else available.add(code);
                    toast(remove?"Пакет удалён":"Пакет готов к переводу");
                }
                render();
                refresh();
            });
        }).create());
    }
    private void toast(String s) {
        if(getParentActivity()!=null) Toast.makeText(getParentActivity(),s,Toast.LENGTH_SHORT).show();
    }
    @Override public void onFragmentDestroy() {
        destroyed=true;
        super.onFragmentDestroy();
    }
}
