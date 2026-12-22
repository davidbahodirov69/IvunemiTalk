package org.telegram.ui;

import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;
import org.telegram.messenger.MessagesController;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import static org.telegram.messenger.AndroidUtilities.dp;

final class DGramStudio extends RosePage {
    final SharedPreferences prefs=MessagesController.getGlobalMainSettings();
    int selected=-1,point;
    DGramStyle draft;
    float[] hsv=new float[3];
    EditText hex;
    View preview,box;
    TextView incomingSample,outgoingSample;
    private TextView sample(LinearLayout parent, String text, int gravity){
        TextView bubble=label(text,15,ink,false);
        bubble.setPadding(dp(14),dp(9),dp(14),dp(9));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-2,-2);
        params.gravity=gravity;
        params.setMargins(dp(10),dp(6),dp(10),dp(8));
        parent.addView(bubble,params);
        return bubble;
    }
    private DGramStyle sampleStyle(int index){
        return selected==index && draft!=null ? draft : DGramPalette.style(index);
    }
    private void redrawSamples(){
        DGramStyle in=sampleStyle(6),out=sampleStyle(3);
        incomingSample.setBackground(new DGramFill(in,dp(16),255));
        outgoingSample.setBackground(new DGramFill(out,dp(16),255));
        incomingSample.setTextColor(readable(Color.parseColor(sampleStyle(4).colors[0]),Color.parseColor(in.colors[0])));
        outgoingSample.setTextColor(readable(Color.WHITE,Color.parseColor(out.colors[0])));
        ((View)incomingSample.getParent()).setBackground(new DGramFill(sampleStyle(0),dp(16),255));
    }
    private void chatPreview(){
        LinearLayout area=card("Предпросмотр чата");
        LinearLayout messages=column(body.getContext());
        area.addView(messages,-1,-2);
        incomingSample=sample(messages,"Входящее сообщение",Gravity.START);
        outgoingSample=sample(messages,"Исходящее сообщение",Gravity.END);
        redrawSamples();
    }
    boolean updating;
    @Override String title(){return "DGram Studio";}
    private void apply(){
        Theme.switchThemeWithReveal(Theme.getTheme("DGram"),Theme.isCurrentThemeNight(),-1,null);
        finishFragment();
    }
    private String export(){
        StringBuilder b=new StringBuilder("DGRAM1");
        for(int i=0;i<9;i++)b.append('|').append(DGramPalette.style(i));
        return b.toString();
    }
    private void restore(String raw){
        try{
            DGramStyle[] styles=DGramStyle.parse(raw);
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Заменить текущую палитру?")
                .setPositiveButton("Применить",(d,i)->{
                    SharedPreferences.Editor e=prefs.edit();
                    for(int j=0;j<9;j++)DGramPalette.store(e,j,styles[j]);
                    e.apply();apply();
                }).setNegativeButton("Отмена",null).create());
        }catch(Exception bad){Toast.makeText(body.getContext(),"Проверьте код палитры DGram",Toast.LENGTH_SHORT).show();}
    }
    interface Picker { void accept(int value); }
    private void effect(LinearLayout group,String name,String key,int fallback){
        slider(group,name,0,100,DGramPalette.setting(key,fallback),
            v->prefs.edit().putInt("dgram."+key,v).apply());
    }
    private void slider(LinearLayout group,String name,int min,int max,int value,Picker changed){
        TextView title=label(name+" · "+value,14,ink,false);title.setPadding(dp(16),dp(8),0,0);group.addView(title);
        SeekBar bar=new SeekBar(body.getContext());bar.setMax(max-min);bar.setProgress(value-min);
        bar.setContentDescription(name);
        DGramGlassControls.style(bar,accent,panel);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int v,boolean user){if(user){title.setText(name+" · "+(min+v));changed.accept(min+v);}}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });group.addView(bar,-1,dp(48));
    }
    @Override void populate(){
        body.removeAllViews();
        chatPreview();
        if(selected>=0){editor();return;}
        LinearLayout palette=card("Палитра");
        for(int i=0;i<9;i++){
            int n=i;
            LinearLayout item = row(palette,DGramPalette.LABELS[n],DGramPalette.color(n),null,()->{
                selected=n;point=0;draft=DGramPalette.style(n);populate();
            });
            View swatch=new View(body.getContext());
            swatch.setBackground(new DGramFill(DGramPalette.style(n),dp(8),255));
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(32),dp(32));
            size.setMarginEnd(dp(12));
            item.addView(swatch,0,size);
            item.setPadding(dp(16),dp(6),dp(16),dp(6));
        }
        row(card("Пресеты"),"Black Rose","Прежняя палитра DGram",null,
            () -> restore(DGramPalette.blackRosePreset()));
        LinearLayout glass=card("Панели DGram");
        boolean enabled=prefs.getBoolean("dgram.glassEnabled",true);
        row(glass,"Liquid Glass","Панель и ввод. Экономичный режим имеет приоритет.",enabled,()->{
            prefs.edit().putBoolean("dgram.glassEnabled",!enabled).apply();
            populate();
        });
        String[] outline={"Мягкий блик","Ровная линия","Без обводки"};
        row(glass,"Край стекла",outline[DGramPalette.rimMode()],null,()->
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Край стекла")
                .setItems(outline,(d,i)->{prefs.edit().putInt("dgram.rim",i).apply();populate();}).create()));
        slider(glass,"Интенсивность стекла",0,100,DGramPalette.setting("glass",38),v->{
            prefs.edit().putInt("dgram.glass",v).apply();glass.setBackground(new DGramFill(DGramPalette.style(1),dp(DGramPalette.setting("radius",22)),Color.alpha(DGramPalette.glassTint(panel))));
        });
        slider(glass,"Плотность тонировки",0,100,DGramPalette.setting("glassOpacity",68),v->{
            prefs.edit().putInt("dgram.glassOpacity",v).apply();
            glass.setBackground(new DGramFill(DGramPalette.style(1),dp(DGramPalette.setting("radius",22)),Color.alpha(DGramPalette.glassTint(panel))));
        });
        slider(glass,"Радиус",0,36,DGramPalette.setting("radius",22),v->{
            prefs.edit().putInt("dgram.radius",v).apply();glass.setBackground(new DGramFill(DGramPalette.style(1),dp(v),255));
        });
        slider(glass,"Переходы, мс",80,450,DGramPalette.setting("speed",210),v->prefs.edit().putInt("dgram.speed",v).apply());
        LinearLayout optics=card("Капля на панели вкладок");
        if(android.os.Build.VERSION.SDK_INT<31)row(optics,"Сплошной фон","Динамическая панель доступна с Android 12. Остальные настройки сохраняются.",null,null);
        else if(android.os.Build.VERSION.SDK_INT<33)row(optics,"Облегчённый режим","Для оптической линзы нужен Android 13 или новее.",null,null);
        else if(!enabled || DGramPalette.economy())row(optics,"Эффекты приостановлены","Включите Liquid Glass и выключите экономию ресурсов, чтобы увидеть изменения.",null,null);
        if(android.os.Build.VERSION.SDK_INT>=33){
            effect(optics,"Дополнительное размытие","blur",44);
            effect(optics,"Преломление","refraction",56);
            effect(optics,"Увеличение","zoom",42);
        if(android.os.Build.VERSION.SDK_INT>=33)effect(optics,"Цветное преломление по краям","dispersion",0);
        }
        effect(optics,"Растяжение","stretch",64);
        effect(optics,"Пружина","spring",52);
        effect(optics,"Блики","glint",68);
        effect(optics,"Розовая подсветка","drop",72);
        effect(optics,"Стекло переключателей и ползунков","controls",70);
        LinearLayout saved=card("Мои палитры");
        row(saved,"Сохранить палитру","Только оформление, без данных аккаунта",null,()->{
            EditText input=new EditText(body.getContext());input.setSingleLine();input.setTextColor(ink);
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Имя палитры").setView(input).setPositiveButton("Сохранить",(d,i)->{
                String name=input.getText().toString().trim();
                if(name.isEmpty() || name.length()>40)return;
                prefs.edit().putString("dgram.saved."+name,export()).apply();populate();
            }).setNegativeButton("Отмена",null).create());
        });
        for(String k:new TreeSet<>(prefs.getAll().keySet()))if(k.startsWith("dgram.saved."))
            row(saved,k.substring(12),"Применить палитру",null,()->restore(prefs.getString(k,"")));
        row(saved,"Экспорт","Скопировать код палитры",null,()->{
            ((android.content.ClipboardManager)body.getContext().getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("DGram",export()));
            Toast.makeText(body.getContext(),"Палитра скопирована",Toast.LENGTH_SHORT).show();
        });
        row(saved,"Импорт","Вставьте код DGRAM1",null,()->{
            EditText input=new EditText(body.getContext());input.setTextColor(ink);
            input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(640)});
            showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Код палитры").setView(input)
                .setPositiveButton("Проверить",(d,i)->restore(input.getText().toString().trim())).setNegativeButton("Отмена",null).create());
        });
    }
    private void refresh(boolean rewrite){
        if(rewrite){
            updating=true;hex.setText(draft.colors[point]);hex.setSelection(hex.length());updating=false;
        }
        redrawSamples();
        box.invalidate();
        preview.setBackground(new DGramFill(draft,dp(15),255));
    }
    private View spectrum(boolean hue){
        return new View(body.getContext()){
            final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas){
                float w=getWidth(),h=getHeight();
                if(w==0 || h==0)return;
                if(hue)brush.setShader(new LinearGradient(0,0,w,0,new int[]{Color.RED,Color.YELLOW,Color.GREEN,Color.CYAN,Color.BLUE,Color.MAGENTA,Color.RED},null,Shader.TileMode.CLAMP));
                else brush.setShader(new LinearGradient(0,0,w,0,Color.WHITE,Color.HSVToColor(new float[]{hsv[0],1,1}),Shader.TileMode.CLAMP));
                canvas.drawRect(0,0,w,h,brush);
                if(!hue){
                    brush.setShader(new LinearGradient(0,0,0,h,0,Color.BLACK,Shader.TileMode.CLAMP));canvas.drawRect(0,0,w,h,brush);
                }
                brush.setShader(null);brush.setStyle(Paint.Style.STROKE);brush.setStrokeWidth(dp(3));brush.setColor(Color.WHITE);
                canvas.drawCircle(w*(hue?hsv[0]/360:hsv[1]),h*(hue?.5f:1-hsv[2]),dp(9),brush);brush.setStyle(Paint.Style.FILL);
            }
            @Override public boolean onTouchEvent(MotionEvent e){
                int a=e.getActionMasked();
                getParent().requestDisallowInterceptTouchEvent(a!=MotionEvent.ACTION_UP && a!=MotionEvent.ACTION_CANCEL);
                if(a==MotionEvent.ACTION_CANCEL)return true;
                float x=Math.max(0,Math.min(1,e.getX()/Math.max(1,getWidth())));
                if(hue)hsv[0]=359.99f*x;
                else{hsv[1]=x;hsv[2]=1-Math.max(0,Math.min(1,e.getY()/Math.max(1,getHeight())));}
                draft.colors[point]=String.format(Locale.ROOT,"#%06X",Color.HSVToColor(hsv)&0xffffff);
                refresh(true);invalidate();return true;
            }
        };
    }
    private void movePoint(int delta){
        int next=point+delta;
        if(next<0 || next>=draft.colors.length)return;
        String previous=draft.colors[point];
        draft.colors[point]=draft.colors[next];
        draft.colors[next]=previous;
        point=next;
        populate();
    }
    private void removePoint(){
        if(draft.colors.length<=1)return;
        String[] next=new String[draft.colors.length-1];
        System.arraycopy(draft.colors,0,next,0,point);
        System.arraycopy(draft.colors,point+1,next,point,next.length-point);
        draft.colors=next;
        point=Math.min(point,next.length-1);
        populate();
    }
    private void editor(){
        LinearLayout controls=card(DGramPalette.LABELS[selected]);
        Color.colorToHSV(Color.parseColor(draft.colors[point]),hsv);
        hex=new EditText(body.getContext());hex.setSingleLine();hex.setTextColor(ink);hex.setHint("HEX");
        hex.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});controls.addView(hex,-1,dp(48));
        preview=new View(body.getContext());controls.addView(preview,-1,dp(28));
        box=spectrum(false);controls.addView(box,-1,dp(188));
        View hue=spectrum(true);controls.addView(hue,-1,dp(34));
        hex.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int b,int c){}
            public void afterTextChanged(Editable s){
                if(updating || !s.toString().matches("#?[a-fA-F0-9]{6}"))return;
                draft.colors[point]=s.length()==7?s.toString():"#"+s;
                Color.colorToHSV(Color.parseColor(draft.colors[point]),hsv);refresh(false);hue.invalidate();
            }
        });
        refresh(true);
        boolean surface=selected==0 || selected==1 || selected==7;
        if(surface || selected==3){
            for(int j=0;j<draft.colors.length;j++){
                int k=j;row(controls,(j==point?"✓  ":"")+"Цвет "+(j+1),draft.colors[j],null,()->{point=k;populate();});
            }
            if(point>0)row(controls,"Сдвинуть цвет к началу",null,null,()->movePoint(-1));
            if(point+1<draft.colors.length)row(controls,"Сдвинуть цвет к концу",null,null,()->movePoint(1));
            if(draft.colors.length>1)row(controls,"Убрать выбранный цвет",null,null,this::removePoint);
            if(draft.colors.length<4)row(controls,draft.colors.length==1?"Градиент":"＋  Добавить цвет",null,null,()->{
                int n=draft.colors.length;draft.colors=Arrays.copyOf(draft.colors,n+1);draft.colors[n]=DGramPalette.color(2);point=n;populate();
            });
            if(draft.colors.length>1)row(controls,"Один цвет","Оставить выбранный",null,()->{draft.colors=new String[]{draft.colors[point]};point=0;populate();});
        }
        if(surface && draft.colors.length>1){
            slider(controls,"Угол",0,359,draft.angle,v->{draft.angle=v;refresh(false);});
            if(draft.colors.length>2)slider(controls,"Положение",5,95,draft.stop,v->{draft.stop=v;refresh(false);});
        }
        if(selected==1 || selected==7)slider(controls,"Непрозрачность",40,100,draft.alpha,v->{draft.alpha=v;refresh(false);});
        row(controls,"В избранное","Сохранить этот образец",null,()->{
            Set<String> fav=new HashSet<>(prefs.getStringSet("dgram.faves",Collections.emptySet()));
            if(fav.size()>=24){Toast.makeText(body.getContext(),"В избранном уже 24 образца",Toast.LENGTH_SHORT).show();return;}
            fav.add(draft.toString());prefs.edit().putStringSet("dgram.faves",fav).apply();populate();
        });
        for(String f:prefs.getStringSet("dgram.faves",Collections.emptySet())){
            DGramStyle saved=new DGramStyle(f);
            if(saved.colors.length>1 && !surface && selected!=3)continue;
            row(controls,TextUtils.join(" · ",saved.colors),"Нажмите для выбора, удерживайте для удаления",null,()->{draft=saved;point=0;populate();})
                .setOnLongClickListener(v->{
                    showDialog(new AlertDialog.Builder(getParentActivity()).setTitle("Убрать из избранного?")
                        .setPositiveButton("Убрать",(d,i)->{
                            Set<String> fav=new HashSet<>(prefs.getStringSet("dgram.faves",Collections.emptySet()));
                            fav.remove(f);prefs.edit().putStringSet("dgram.faves",fav).apply();populate();
                        }).setNegativeButton("Отмена",null).create());
                    return true;
                });
        }
        row(controls,"Сбросить цвет",null,null,()->{draft=DGramPalette.original(selected);point=0;populate();});
        row(controls,"Отмена",null,null,()->{selected=-1;populate();});
        button("Применить",()->{
            if(!hex.getText().toString().matches("#?[a-fA-F0-9]{6}")){hex.setError("Нужно 6 символов HEX");return;}
            SharedPreferences.Editor e=prefs.edit();DGramPalette.store(e,selected,draft);e.apply();apply();
        });
    }
}
