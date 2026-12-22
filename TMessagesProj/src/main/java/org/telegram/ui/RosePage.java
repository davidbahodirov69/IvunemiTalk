package org.telegram.ui;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.content.res.ColorStateList;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared layout for DGram panels. The glass is layered over a static light field. */
abstract class RosePage extends BaseFragment {
    LinearLayout body;
    int bg, panel, accent, ink, muted;
    boolean effects;

    static int readable(int preferred, int surface) {
        if (androidx.core.graphics.ColorUtils.calculateContrast(preferred, surface) >= 4.5) return preferred;
        return androidx.core.graphics.ColorUtils.calculateLuminance(surface) > .179 ? Color.BLACK : Color.WHITE;
    }

    @Override public View createView(Context c) {
        bg = Color.parseColor(DGramPalette.color(0));
        panel = Color.parseColor(DGramPalette.color(1));
        accent = Color.parseColor(DGramPalette.color(2));
        ink = readable(Color.parseColor(DGramPalette.color(4)), panel);
        muted = readable(Color.parseColor(DGramPalette.color(5)), panel);
        effects = !DGramPalette.economy() && SharedConfig.animationsEnabled() && !((android.os.PowerManager)c.getSystemService(Context.POWER_SERVICE)).isPowerSaveMode();
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setBackgroundColor(bg);
        actionBar.setItemsColor(readable(accent, bg), false);
        actionBar.setTitleColor(readable(ink, bg));
        actionBar.setTitle(title());
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override public void onItemClick(int id) { if (id == -1) finishFragment(); }
        });
        ScrollView scroll = new ScrollView(c) {
            final Paint light = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
                super.onSizeChanged(w,h,oldW,oldH);
                if (effects && w>0) light.setShader(new RadialGradient(w*.89f,dp(38),w*.85f,
                    alpha(accent,53),alpha(accent,0),Shader.TileMode.CLAMP));
            }
            @Override protected void dispatchDraw(Canvas canvas) {
                if (light.getShader()!=null) canvas.drawRect(0,0,getWidth(),getHeight(),light);
                super.dispatchDraw(canvas);
            }
        };
        scroll.setBackground(new DGramFill(DGramPalette.style(0),0,255));
        scroll.setVerticalScrollBarEnabled(false);
        body = column(c);
        body.setPadding(dp(16),dp(12),dp(16),dp(64));
        scroll.addView(body,-1,-2);
        fragmentView = scroll;
        populate();
        if (effects) {
            body.setTranslationY(dp(9));
            body.setAlpha(.5f);
            body.animate().translationY(0).alpha(1).setDuration(DGramPalette.setting("speed",210)).start();
        }
        return fragmentView;
    }

    abstract String title();
    abstract void populate();
    static int alpha(int color,int a) { return (color & 0xffffff) | a << 24; }
    static LinearLayout column(Context c) {
        LinearLayout group = new LinearLayout(c);
        group.setOrientation(LinearLayout.VERTICAL);
        return group;
    }
    TextView label(String value,int size,int color,boolean bold) {
        TextView t = new TextView(body.getContext());
        t.setText(value);
        t.setTextColor(color);
        t.setTextSize(size);
        if (bold) t.setTypeface(DGramSettingsActivity.flag("systemBold",false)?Typeface.DEFAULT_BOLD:Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return t;
    }
    LinearLayout card(String name) {
        Context c = body.getContext();
        if (name!=null) {
            TextView t = label(name,14,readable(accent,bg),true);
            t.setPadding(dp(9),dp(21),0,dp(8));
            body.addView(t);
        }
        LinearLayout group = column(c);
        int strength=effects?DGramPalette.glassStrength():0;
        group.setBackground(new DGramFill(DGramPalette.style(1),dp(DGramPalette.setting("radius",22)),255-strength/2));
        group.setClipToOutline(true);
        group.setPadding(0,dp(3),0,dp(3));
        body.addView(group,-1,-2);
        return group;
    }
    void brand(LinearLayout group,String subtitle) {
        ImageView icon = new ImageView(body.getContext());
        icon.setImageResource(R.drawable.dgram_start_logo);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(88),dp(88));
        lp.gravity=Gravity.CENTER_HORIZONTAL;
        lp.topMargin=dp(12);
        group.addView(icon,lp);
        TextView title = label("DGram",26,ink,true);
        title.setGravity(Gravity.CENTER);
        group.addView(title,-1,-2);
        TextView summary = label(subtitle,14,muted,false);
        summary.setGravity(Gravity.CENTER);
        summary.setPadding(dp(14),dp(5),dp(14),dp(18));
        group.addView(summary,-1,-2);
    }
    LinearLayout row(LinearLayout group,String title,String hint,Boolean checked,Runnable action) {
        Context c=body.getContext();
        if(group.getChildCount()>0) {
            View line=new View(c);
            line.setBackgroundColor(alpha(muted,DGramSettingsActivity.flag("dividers",true)?34:0));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,1);
            lp.setMargins(dp(16),0,dp(16),0);
            group.addView(line,lp);
        }
        LinearLayout r=new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(55));
        int vertical=checked==null?dp(12):dp(4);
        r.setPadding(dp(16),vertical,dp(16),vertical);
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(alpha(accent,45)),null,new ColorDrawable(Color.WHITE)));
        LinearLayout copy=column(c);
        copy.addView(label(title,16,ink,true));
        if(hint!=null) copy.addView(label(hint,13,muted,false));
        r.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        if(checked==null) {
            if(action!=null) r.addView(label("›",24,readable(accent,panel),false));
        } else {
            Switch toggle=new Switch(c);
            toggle.setChecked(checked);
            if(!DGramGlassControls.style(toggle,accent,panel)){
                toggle.setThumbTintList(ColorStateList.valueOf(readable(Color.WHITE,checked?accent:panel)));
                toggle.setTrackTintList(ColorStateList.valueOf(checked?accent:alpha(muted,110)));
            }
            toggle.setContentDescription(title);
            toggle.setSaveEnabled(false);
            toggle.setMinHeight(dp(48));
            toggle.setEnabled(action!=null);
            if(action!=null){
                toggle.setOnCheckedChangeListener((button,on)->{
                    if(on!=checked){
                        button.setChecked(checked);
                        action.run();
                    }
                });
            }
            r.addView(toggle);
        }
        if(action!=null) r.setOnClickListener(v->action.run());
        group.addView(r,-1,-2);
        return r;
    }
    void button(String caption,Runnable click) {
        TextView t=label(caption,16,readable(Color.BLACK,Color.parseColor(DGramPalette.color(7))),true);
        GradientDrawable fill=new GradientDrawable();
        fill.setColor(accent);
        fill.setCornerRadius(dp(19));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33000000),new DGramFill(DGramPalette.style(7),dp(19),255),null));
        t.setGravity(Gravity.CENTER);
        t.setMinimumHeight(dp(52));
        t.setOnClickListener(v->click.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(16);
        body.addView(t,lp);
    }
}
