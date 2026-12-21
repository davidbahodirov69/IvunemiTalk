package org.telegram.ui;

import android.content.SharedPreferences;
import android.widget.EditText;
import android.widget.LinearLayout;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import java.util.ArrayList;
import java.util.Locale;

/** A presentation preference. Never remove, persist or forward message text. */
final class DGramFilters extends RosePage {
    private final long dialog;
    private final long user;
    private final SharedPreferences prefs;
    private final String prefix;
    private static String prefix(int account){
        return "dgram.filters."+UserConfig.getInstance(account).getClientUserId()+".";
    }
    DGramFilters(int account,long dialog){
        setCurrentAccount(account);
        this.dialog=dialog;
        user=UserConfig.getInstance(account).getClientUserId();
        prefs=MessagesController.getMainSettings(account);
        prefix=prefix(account);
    }
    @Override String title(){return "Фильтр сообщений";}
    private boolean valid(){return user!=0 && user==UserConfig.getInstance(currentAccount).getClientUserId();}
    private void toggle(LinearLayout list,String label,String key,boolean fallback){
        boolean state=prefs.getBoolean(prefix+key,fallback);
        row(list,label,null,state,()->{
            if(!valid())return;
            prefs.edit().putBoolean(prefix+key,!state).apply();
            populate();
        });
    }
    @Override void populate(){
        body.removeAllViews();
        if(!valid())return;
        LinearLayout list=card("На этом устройстве · текущий аккаунт");
        toggle(list,"Сворачивать совпадения","enabled",false);
        if(dialog!=0)toggle(list,"Применять в этом чате","allow."+dialog,true);
        toggle(list,"Учитывать регистр","case",false);
        row(list,"Фразы","До 32 строк, по одной фразе в строке. Совпадение в любой части текста.",null,()->{
            EditText input=new EditText(body.getContext());
            input.setTextColor(ink);
            input.setHint("Одна фраза в строке");
            input.setMinLines(3);
            input.setMaxLines(7);
            input.setSaveEnabled(false);
            input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2048)});
            input.setText(prefs.getString(prefix+"terms",""));
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Локальные фразы")
                .setView(input).setNegativeButton("Отмена",null)
                .setPositiveButton("Сохранить",(d,i)->{
                    if(!valid())return;
                    String value=input.getText().toString().trim();
                    if(value.split("\n").length>32){
                        android.widget.Toast.makeText(body.getContext(),"Слишком много строк. Список не изменён.",android.widget.Toast.LENGTH_LONG).show();
                        return;
                    }
                    prefs.edit().putString(prefix+"terms",value).apply();
                    populate();
                }).create());
        });
        row(list,"Только в ленте чата","Текст можно раскрыть. Поиск, уведомления, цитаты и средства доступности могут показывать оригинал. Фразы сохраняются в настройках аккаунта.",null,null);
    }
    static final class Rules {
        final ArrayList<String> terms=new ArrayList<>();
        final boolean sensitive;
        Rules(int account,long dialog){
            SharedPreferences p=MessagesController.getMainSettings(account);
            String k=prefix(account);
            sensitive=p.getBoolean(k+"case",false);
            if(!p.getBoolean(k+"enabled",false) || !p.getBoolean(k+"allow."+dialog,true))return;
            for(String line:p.getString(k+"terms","").split("\n")){
                String term=normalize(line.trim());
                if(!term.isEmpty() && terms.size()<32)terms.add(term);
            }
        }
        String normalize(String text){return sensitive?text:text.toLowerCase(Locale.ROOT);}
        boolean matches(String text){
            if(terms.isEmpty() || text==null)return false;
            String normalized=normalize(text);
            for(String term:terms)if(normalized.contains(term))return true;
            return false;
        }
    }
}
