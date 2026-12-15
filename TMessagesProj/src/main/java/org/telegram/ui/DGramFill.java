package org.telegram.ui;

import android.graphics.*;
import android.graphics.drawable.Drawable;

final class DGramFill extends Drawable {
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final DGramStyle style;
    final int radius,opacity;
    DGramFill(DGramStyle s,int r,int alpha){style=s;radius=r;opacity=alpha;}
    @Override protected void onBoundsChange(Rect r){
        int[] colors=new int[style.colors.length];
        for(int i=0;i<colors.length;i++)colors[i]=Color.parseColor(style.colors[i]);
        p.setColor(colors[0]);
        if(colors.length>1 && !r.isEmpty()){
            double radians=Math.toRadians(style.angle);
            float dx=(float)Math.cos(radians),dy=(float)Math.sin(radians);
            float extent=(Math.abs(dx)*r.width()+Math.abs(dy)*r.height())*.5f;
            float x=r.exactCenterX(),y=r.exactCenterY(),t=style.stop/100f;
            float[] stops=colors.length==4?new float[]{0,t*.75f,t+.25f*(1-t),1}:colors.length==3?new float[]{0,t,1}:null;
            p.setShader(new LinearGradient(x-dx*extent,y-dy*extent,x+dx*extent,y+dy*extent,colors,stops,Shader.TileMode.CLAMP));
        }
        p.setAlpha(opacity*style.alpha/100);
    }
    @Override public void draw(Canvas canvas){
        Rect r=getBounds();canvas.drawRoundRect(r.left,r.top,r.right,r.bottom,radius,radius,p);
    }
    @Override public void getOutline(Outline o){o.setRoundRect(getBounds(),radius);}
    @Override public void setAlpha(int a){p.setAlpha(a*opacity/255*style.alpha/100);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
