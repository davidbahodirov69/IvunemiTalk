package org.telegram.ui;

import android.graphics.Color;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.widget.SeekBar;
import android.widget.Switch;
import static org.telegram.messenger.AndroidUtilities.dp;

/** Native range and switch widgets retain platform input, RTL, focus and range semantics. */
final class DGramGlassControls {
    private DGramGlassControls(){}
    private static int strength(){
        return DGramPalette.active() && DGramPalette.glassStrength()>0
            ? Math.max(0,Math.min(100,DGramPalette.setting("controls",70))) : 0;
    }
    private static int tint(int color,int alpha){
        return (color&0xffffff)|(Math.max(0,Math.min(255,alpha))<<24);
    }
    private static GradientDrawable tube(int width,int height,int top,int middle,int bottom,int edge){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,middle,bottom});
        d.setSize(dp(width),dp(height));
        d.setCornerRadius(dp(height/2f));
        d.setStroke(Math.max(1,dp(.6f)),edge);
        return d;
    }
    private static Drawable pebble(boolean pressed,int accent,int strength){
        int size=pressed?28:24;
        int shine=DGramPalette.rimMode()==2?0:Math.max(0,Math.min(100,DGramPalette.setting("glint",68)));
        int base=androidx.core.graphics.ColorUtils.blendARGB(Color.WHITE,accent,pressed?.30f:.10f);
        GradientDrawable inner=tube(size,size,0xffffffff,tint(base,252-strength),tint(base,245),
                tint(Color.WHITE,shine*2));
        GradientDrawable reflection=tube(size,size,tint(Color.WHITE,shine*2),0x00ffffff,
                tint(accent,strength/2),tint(Color.WHITE,shine));
        LayerDrawable lens=new LayerDrawable(new Drawable[]{inner,reflection});
        int inset=dp(pressed?1:3);
        lens.setLayerInset(0,inset,inset,inset,inset);
        lens.setLayerInset(1,inset,inset,inset,inset);
        return lens;
    }
    private static Drawable thumb(int accent,int strength){
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},pebble(true,accent,strength));
        states.addState(new int[0],pebble(false,accent,strength));
        if(org.telegram.messenger.SharedConfig.animationsEnabled() && DGramPalette.setting("spring",52)>0){
            states.setEnterFadeDuration(85);
            states.setExitFadeDuration(90);
        }
        return states;
    }
    static boolean style(Switch widget,int accent,int panel){
        int intensity=strength();
        if(intensity==0)return false;
        StateListDrawable track=new StateListDrawable();
        track.addState(new int[]{android.R.attr.state_checked},tube(52,30,
            androidx.core.graphics.ColorUtils.blendARGB(accent,Color.WHITE,.22f),
            tint(accent,246-intensity/2),tint(accent,238),0x60ffffff));
        track.addState(new int[0],tube(52,30,
            androidx.core.graphics.ColorUtils.blendARGB(panel,Color.WHITE,.33f),
            androidx.core.graphics.ColorUtils.blendARGB(panel,Color.WHITE,.14f),
            androidx.core.graphics.ColorUtils.blendARGB(panel,Color.WHITE,.19f),0x44ffffff));
        widget.setShowText(false);
        widget.setSwitchMinWidth(dp(54));
        widget.setSplitTrack(false);
        widget.setTrackTintList(null);
        widget.setThumbTintList(null);
        widget.setTrackDrawable(track);
        widget.setThumbDrawable(thumb(accent,intensity));
        return true;
    }
    static void style(SeekBar bar,int accent,int panel){
        int intensity=strength();
        if(intensity==0)return;
        GradientDrawable base=tube(64,9,0x60ffffff,tint(panel,158),0x39ffffff,0x48ffffff);
        GradientDrawable liquid=tube(64,9,
            androidx.core.graphics.ColorUtils.blendARGB(accent,Color.WHITE,.32f),
            tint(accent,239),tint(accent,172),0x49ffffff);
        ClipDrawable level=new ClipDrawable(liquid,Gravity.START,ClipDrawable.HORIZONTAL);
        LayerDrawable track=new LayerDrawable(new Drawable[]{base,level});
        track.setId(0,android.R.id.background);
        track.setId(1,android.R.id.progress);
        for(int n=0;n<2;n++){
            track.setLayerGravity(n,Gravity.FILL_HORIZONTAL|Gravity.CENTER_VERTICAL);
            track.setLayerHeight(n,dp(9));
        }
        bar.setProgressTintList(null);
        bar.setProgressBackgroundTintList(null);
        bar.setThumbTintList(null);
        bar.setSplitTrack(false);
        bar.setProgressDrawable(track);
        bar.setThumb(thumb(accent,intensity));
        bar.setThumbOffset(dp(15));
        bar.setMinimumHeight(dp(48));
        bar.setPadding(dp(19),0,dp(19),0);
    }
}
