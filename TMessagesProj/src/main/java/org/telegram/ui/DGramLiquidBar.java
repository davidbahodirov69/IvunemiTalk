package org.telegram.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import androidx.annotation.RequiresApi;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import org.telegram.messenger.SharedConfig;

/** Transforms only the existing blur3 background. Never samples tab labels or an entire window. */
final class DGramLiquidBar extends LayerDrawable {
    private final MainTabsLayout host;
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Matrix lightTransform=new android.graphics.Matrix();
    private final RectF pill=new RectF();
    private final SpringAnimation travel=new SpringAnimation(new FloatValueHolder(0f));
    private final SpringAnimation lift=new SpringAnimation(new FloatValueHolder(0f));
    private float center=Float.NaN, destination=Float.NaN, speed, pressure;
    private float stretch, bend, zoom, glint, haze, glow, dispersion;
    private int accent, lastHeight;
    private boolean enabled, animate, pressed, failed;
    private boolean flat;
    private int flatColor,flatRadius;
    private final Paint fallbackPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Optics optics;

    DGramLiquidBar(MainTabsLayout host,Drawable surface){
        super(new Drawable[]{surface});
        this.host=host;
        travel.setMinimumVisibleChange(.35f);
        lift.setMinimumVisibleChange(.005f);
        travel.addUpdateListener((a,x,v)->{
            center=x;
            speed=v;
            invalidateSelf();
        });
        lift.addUpdateListener((a,x,v)->{pressure=Math.max(0,Math.min(1.15f,x));invalidateSelf();});
        rim.setStyle(Paint.Style.STROKE);
    }

    private static float amount(String key,int fallback){
        return Math.max(0,Math.min(100,DGramPalette.setting(key,fallback)))/100f;
    }
    void configure(int color){
        release();
        android.os.PowerManager power=(android.os.PowerManager)host.getContext().getSystemService(android.content.Context.POWER_SERVICE);
        boolean saving=power!=null && power.isPowerSaveMode();
        flat=DGramPalette.active() && (saving || DGramPalette.glassStrength()==0);
        flatColor=android.graphics.Color.parseColor(DGramPalette.color(1));
        flatRadius=org.telegram.messenger.AndroidUtilities.dp(DGramPalette.setting("radius",22));
        enabled=DGramPalette.active() && !flat;
        accent=color&0xffffff;
        stretch=amount("stretch",64);
        bend=amount("refraction",56);
        zoom=amount("zoom",42);
        glint=DGramPalette.rimMode()==2?0:amount("glint",68);
        haze=amount("blur",44);
        dispersion=amount("dispersion",0);
        glow=amount("drop",72);
        float bounce=amount("spring",52);
        animate=enabled && SharedConfig.animationsEnabled() && bounce>0
            && (Build.VERSION.SDK_INT<26 || android.animation.ValueAnimator.areAnimatorsEnabled());
        float duration=Math.max(80,Math.min(450,DGramPalette.setting("speed",210)));
        float stiffness=Math.min(2600,Math.max(210,880f*210f*210f/(duration*duration)));
        travel.setSpring(new SpringForce(0f).setStiffness(stiffness).setDampingRatio(1f-.41f*bounce));
        lift.setSpring(new SpringForce(0f).setStiffness(680f).setDampingRatio(1f-.37f*bounce));
        lastHeight=0;
        lightTransform.reset();
        failed=false;
        invalidateSelf();
    }
    boolean enabled(){return enabled;}
    boolean flat(){return flat;}
    void release(){
        travel.cancel();
        lift.cancel();
        center=destination=Float.NaN;
        speed=pressure=0;
        pressed=false;
        if(optics!=null)optics.dispose();
        optics=null;
        enabled=false;
    }
    void follow(float target,boolean down){
        if(!enabled)return;
        if(Float.isNaN(target) || Float.isInfinite(target)){
            if(Float.isNaN(center) && !pressed && !lift.isRunning() && pressure==0f)return;
            travel.cancel();
            lift.cancel();
            speed=pressure=0f;
            pressed=false;
            center=destination=Float.NaN;
            invalidateSelf();
            return;
        }

        if(pressed!=down){
            invalidateSelf();
            pressed=down;
            if(animate)lift.animateToFinalPosition(down?1f:0f);
            else pressure=down?1:0;
        }
        if(target==destination)return;
        destination=target;
        if(!animate || Float.isNaN(center)){
            travel.cancel();
            center=target;
            speed=0;
            travel.setStartValue(target);
        }else{
            if(!travel.isRunning())travel.setStartValue(center);
            // Keep the spring target close to the finger even on fast reversals.
            float travelLimit=Math.max(1f,host.getHeight()*.45f);
            if(down && Math.abs(target-center)>travelLimit){
                travel.cancel();
                center=target-Math.copySign(travelLimit,target-center);
                speed=0f;
                travel.setStartValue(center);
                travel.setStartVelocity(0f);
            }
            travel.animateToFinalPosition(target);
        }
        invalidateSelf();
    }
    @Override public void draw(Canvas canvas){
        if(flat){
            float inset=Math.max(0,host.getPaddingTop()-org.telegram.messenger.AndroidUtilities.dp(4));
            fallbackPaint.setColor(flatColor);
            canvas.drawRoundRect(inset,inset,host.getWidth()-inset,host.getHeight()-inset,flatRadius,flatRadius,fallbackPaint);
            return;
        }
        float height=host.getHeight()-host.getPaddingTop()-host.getPaddingBottom();
        if(!enabled || Float.isNaN(center) || height<=0 || host.getWidth()<=0){
            super.draw(canvas);
            return;
        }
        float left=host.getPaddingLeft(),right=host.getWidth()-host.getPaddingRight();
        if(right<=left){super.draw(canvas);return;}
        float x=Math.max(left,Math.min(right,center));
        float width=MainTabsLayout.getInterpolatedWidthByX(x,host);
        if(width<=0 || Float.isNaN(width) || Float.isInfinite(width)){super.draw(canvas);return;}
        float y=host.getPaddingTop()+height*.5f;
        float strain=animate?stretch*Math.min(1f,Math.abs(speed)/Math.max(1f,width*8f)+Math.abs(destination-x)/width*.2f):0;
        float halfW=Math.min((right-left)*.5f,width*(.486f+.085f*strain+.012f*pressure));
        float halfH=height*(.472f+.018f*pressure-.038f*strain);
        x=Math.max(left+halfW,Math.min(right-halfW,x));
        pill.set(x-halfW,y-halfH,x+halfW,y+halfH);
        float radius=Math.min(halfH,halfW)*.91f;
        boolean rendered=false;
        if(!failed && Build.VERSION.SDK_INT>=33 && canvas.isHardwareAccelerated() &&
                (bend>0 || zoom>0 || haze>0 || dispersion>0 || glint>0)){
            try{
                if(optics==null)optics=new Lens33();
                optics.draw(canvas,getDrawable(0),host.getWidth(),host.getHeight(),pill,radius,
                        bend,zoom,glint,haze,pressure,dispersion);
                rendered=true;
            }catch(RuntimeException unavailable){
                if(optics!=null)optics.dispose();
                optics=null;
                failed=true;
            }
        }
        if(!rendered){
            super.draw(canvas);
        }
        if(lastHeight!=host.getHeight()){
            lastHeight=host.getHeight();
            fill.setShader(new LinearGradient(0,host.getPaddingTop(),0,y+height*.5f,
                new int[]{accent|0x75000000,accent|0x37000000,accent|0x67000000},
                null,Shader.TileMode.CLAMP));
            rim.setShader(new LinearGradient(0,host.getPaddingTop(),height*.56f,y+height*.55f,
                new int[]{0xbaffffff,0x1effffff,0x08ffffff,0x78ffd7e7},null,Shader.TileMode.MIRROR));
        }
        fill.setAlpha(Math.min(255,Math.round((192+48*pressure)*glow)));
        canvas.drawRoundRect(pill,radius,radius,fill);
        if(glint>0){
            // Move the reflection across the capsule as it accelerates and settles.
            // Use the existing spring velocity and a cached gradient, including on pre-33 devices.
            float drift=animate?Math.max(-1f,Math.min(1f,speed/Math.max(1f,width*6f))):0;
            lightTransform.setTranslate(x-halfW+halfW*.36f*drift,animate?-pressure*height*.09f:0);
            rim.getShader().setLocalMatrix(lightTransform);
            rim.setStrokeWidth(Math.max(1f,host.getResources().getDisplayMetrics().density*(.48f+.35f*pressure)));
            rim.setAlpha(Math.min(255,Math.round(glint*(155+75*pressure))));
            canvas.drawRoundRect(pill,radius,radius,rim);
        }
    }

    private interface Optics {
        void draw(Canvas out,Drawable base,int w,int h,RectF rect,float radius,
                  float bend,float zoom,float glint,float haze,float pressure,float dispersion);
        void dispose();
    }

    @RequiresApi(33)
    private static final class Lens33 implements Optics {
        // Rounded capsule distance and its normal. Offset only samples inside the original bar.
        private static final String PROGRAM=
            "uniform shader scene; uniform float4 box; uniform float4 fx; uniform float3 shape;"+
            "half4 main(float2 xy){"+
            " float2 p=xy-box.xy; float r=shape.x; float2 q=abs(p)-box.zw+float2(r);"+
            " float2 outside=max(q,float2(0.0)); float len=length(outside);"+
            " float sd=len+min(max(q.x,q.y),0.0)-r;"+
            " half4 base=scene.eval(xy); if(sd>=0.0)return base;"+
            " float2 n=sign(p)*outside/max(len,0.001);"+
            " float t=clamp(-sd/max(r,1.0),0.0,1.0);"+
            " float edge=4.0*t*(1.0-t); float z=1.0+fx.y*(0.16+0.12*shape.y);"+
            " float2 uv=box.xy+p/z-n*(edge*edge*fx.x*r*0.245);"+
            " float2 stepX=float2(fx.w,0.0); float2 stepY=stepX.yx;"+
            " half4 col=scene.eval(uv);"+
            " if(fx.w>0.01){col=col*0.40+(scene.eval(uv+stepX)+scene.eval(uv-stepX)+scene.eval(uv+stepY)+scene.eval(uv-stepY))*0.15;}"+
            " if(shape.z>0.0){"+
            " float2 shift=n*(edge*shape.z*r*0.065);"+
            " half red=scene.eval(uv+shift).r; half blue=scene.eval(uv-shift).b;"+
            " col.rb=mix(col.rb,min(half2(col.a),half2(red,blue)),half(edge*shape.z));}"+
            " float lum=dot(n,float2(-0.54,-0.84));"+
            " float shine=pow(abs(lum),5.0)*(1.0-smoothstep(0.0,0.20,t))*fx.z;"+
            " col.rgb=mix(col.rgb,half3(col.a),half(shine*0.55));"+
            " return mix(base,col,half(smoothstep(0.0,1.4,-sd)));}";
        private final android.graphics.RuntimeShader shader=new android.graphics.RuntimeShader(PROGRAM);
        private final android.graphics.RenderNode node=new android.graphics.RenderNode("DGram tab backdrop");
        private float x=Float.NaN,y,w0,h0,press;
        @Override public void draw(Canvas out,Drawable base,int w,int h,RectF rect,float radius,
                    float bend,float zoom,float glint,float haze,float pressure,float dispersion){
            float px=rect.centerX(),py=rect.centerY(),hw=rect.width()*.5f,hh=rect.height()*.5f;
            if(node.getWidth()!=w || node.getHeight()!=h)node.setPosition(0,0,w,h);
            Canvas recording=node.beginRecording();
            try{base.draw(recording);}finally{node.endRecording();}
            if(px!=x || py!=y || hw!=w0 || hh!=h0 || pressure!=press){
                shader.setFloatUniform("box",px,py,hw,hh);
                shader.setFloatUniform("fx",bend,zoom,glint,haze*hh*.095f);
                shader.setFloatUniform("shape",radius,pressure,dispersion);
                node.setRenderEffect(android.graphics.RenderEffect.createRuntimeShaderEffect(shader,"scene"));
                x=px;y=py;w0=hw;h0=hh;press=pressure;
            }
            out.drawRenderNode(node);
        }
        @Override public void dispose(){node.discardDisplayList();}
    }
}
