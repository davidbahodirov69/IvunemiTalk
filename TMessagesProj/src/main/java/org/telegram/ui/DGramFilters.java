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
        toggle(list,"Шаблоны вместо буквальных фраз","patterns",false);
        toggle(list,"Только целые слова","words",false);
        row(list,"Фразы","До 32 строк. Строки длиннее 128 знаков всегда буквальные. В шаблонах ^ и $ обозначают границы текста, точка — один знак, \\d — цифру, \\s — пробел, \\b — границу слова. Остальные символы буквальные.",null,()->{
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
        private final ArrayList<java.util.regex.Pattern> compiled=new ArrayList<>();
        // Never pass a raw expression to Pattern. No user-supplied repetition, lookaround or backreferences.
        static String expression(String term,boolean patterns,boolean words){
            StringBuilder re=new StringBuilder();
            if(words)re.append("(?<![\\p{L}\\p{N}\\p{M}_])");
            StringBuilder literal=new StringBuilder();
            for(int i=0;i<term.length();i++){
                char c=term.charAt(i);
                String token=null;
                if(patterns){
                    if(c=='^' && i==0)token="\\A";
                    else if(c=='
        Rules(int account,long dialog){
            SharedPreferences p=MessagesController.getMainSettings(account);
            String k=prefix(account);
            sensitive=p.getBoolean(k+"case",false);
            if(!p.getBoolean(k+"enabled",false) || !p.getBoolean(k+"allow."+dialog,true))return;
            boolean patterns=p.getBoolean(k+"patterns",false), words=p.getBoolean(k+"words",false);
            for(String line:p.getString(k+"terms","").split("\n")){
                String term=normalize(line.trim());
                if(term.isEmpty() || terms.size()>=32)continue;
                if(patterns || words){
                    if(term.length()>128) {
                        compiled.add(java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(term)));
                    } else {
                        compiled.add(java.util.regex.Pattern.compile(expression(term,patterns,words)));
                    }
                }
                terms.add(term);
            }
        }
        String normalize(String text){return sensitive?text:text.toLowerCase(Locale.ROOT);}
        boolean matches(String text){
            if(terms.isEmpty() || text==null)return false;
            String normalized=normalize(text);
            if(!compiled.isEmpty()){
                for(java.util.regex.Pattern rule:compiled){
                    java.util.regex.Matcher matcher=rule.matcher(normalized);
                    if(matcher.find() && matcher.end()>matcher.start())return true;
                }
                return false;
            }
            for(String term:terms)if(normalized.contains(term))return true;
            return false;
        }
    }
}
 && i==term.length()-1)token="\\z";
                    else if(c=='.')token=".";
                    else if(c=='\\' && i+1<term.length()){
                        char next=term.charAt(++i);
                        if(next=='d'||next=='s'||next=='b')token="\\"+next;
                        else if(next=='\\'||next=='^'||next=='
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
||next=='.')c=next;
                        else {literal.append(c);c=next;}
                    }
                }
                if(token==null){literal.append(c);continue;}
                if(literal.length()>0){re.append(java.util.regex.Pattern.quote(literal.toString()));literal.setLength(0);}
                re.append(token);
            }
            if(literal.length()>0)re.append(java.util.regex.Pattern.quote(literal.toString()));
            if(words)re.append("(?![\\p{L}\\p{N}\\p{M}_])");
            return re.toString();
        }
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
