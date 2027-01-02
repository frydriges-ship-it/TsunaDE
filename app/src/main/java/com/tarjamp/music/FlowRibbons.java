package com.tarjamp.music;

import android.graphics.*;
import android.os.SystemClock;

/** Folded translucent sheets rendered by Android's accelerated Canvas.
 * Geometry is sampled at a separate, bounded rate from the gesture renderer.
 * Layered shading across the surface gives folds their own depth and light. */
final class FlowRibbons {
    private static final int SAMPLES=32;
    private final Paint p=new Paint(3);
    private final Sheet[] sheets={new Sheet(),new Sheet(),new Sheet(),new Sheet()};
    private final Matrix lightMatrix=new Matrix();
    private LinearGradient tint;
    private RadialGradient ambient;
    private int cool,warm,lastW,lastH;
    private long updated;
    private boolean logged;
    private static int alpha(int c,int a){return (c&0xffffff)|(Math.max(0,Math.min(255,a))<<24);}
    private static final class Sheet {
        final Path surface=new Path(),fold=new Path(),edge=new Path(),shade=new Path();
        final float[] top=new float[SAMPLES+1],bottom=top.clone(),ridge=top.clone();
        LinearGradient material;
        void update(float w,float h,float center,float width,float amplitude,float phase,float t,float bass,float mid,int a,int b){
            surface.reset();fold.reset();edge.reset();shade.reset();
            for(int i=0;i<=SAMPLES;i++){
                float u=i/(float)SAMPLES,x=u*w;
                // Two drifting, warped spatial modes; width and crease phase are independent.
                double f=u*5.9+phase+t*.48+Math.sin(u*3.1-t*.23)*.62;
                double slow=Math.sin(u*3.7-phase*.33+t*.28);
                float y=center+amplitude*(float)(.72*Math.sin(f)+.28*slow)+h*bass*.012f*(float)Math.sin(f*.81);
                float span=width*(float)(.70+.28*Math.cos(u*6.6+phase-t*.35)+.12*Math.sin(f*1.8));
                top[i]=y-span*.68f;bottom[i]=y+span;ridge[i]=top[i]+(bottom[i]-top[i])*(float)(.55+.24*Math.sin(f+.3+mid*.4));
                if(i==0){surface.moveTo(x,top[i]);fold.moveTo(x,ridge[i]);edge.moveTo(x,bottom[i]);shade.moveTo(x,top[i]);}
                else{surface.lineTo(x,top[i]);fold.lineTo(x,ridge[i]);edge.lineTo(x,bottom[i]);shade.lineTo(x,top[i]);}
            }
            for(int i=SAMPLES;i>=0;i--){float x=w*i/SAMPLES;surface.lineTo(x,bottom[i]);shade.lineTo(x,ridge[i]);}
            surface.close();shade.close();
            material=new LinearGradient(0,center-amplitude-width,0,center+amplitude+width,new int[]{alpha(a,5),alpha(a,40),alpha(b,82),alpha(b,19),alpha(b,0)},new float[]{0,.29f,.55f,.81f,1},Shader.TileMode.CLAMP);
        }
    }
    void draw(Canvas c,int w,int h,float t,FlowColors palette,float cx,float cy,float lower,float bass,float mid,float high,float quality,float intensity){
        if(!logged){logged=true;android.util.Log.i("TsunaFlow","ribbons=FoldedCanvas hw="+c.isHardwareAccelerated());}
        long now=SystemClock.uptimeMillis();boolean sizeChanged=lastW!=w||lastH!=h;
        if(tint==null||sizeChanged||now-updated>=(quality<.8f?80:48)){
            updated=now;lastW=w;lastH=h;cool=palette.cool;warm=palette.warm;
            tint=new LinearGradient(0,0,w,0,new int[]{cool,warm,cool},new float[]{0,.55f,1},Shader.TileMode.CLAMP);
            ambient=new RadialGradient(cx*w,cy*h,Math.max(w,h)*.57f,new int[]{alpha(ArtworkPalette.mix(cool,warm,.38f),58),alpha(cool,15),alpha(cool,0)},new float[]{0,.56f,1},Shader.TileMode.CLAMP);
            for(int k=0;k<4;k++){
                float center=(k<2?cy+(k-.5f)*.045f:lower+(k-2.5f)*.046f)*h;
                sheets[k].update(w,h,center,h*(k<2?.030f:.059f),h*(k<2?.051f:.103f),k*2.4f,t,bass,mid,k%2==0?cool:warm,k%2==0?warm:cool);
            }
        }
        c.drawColor(palette.dark);
        p.setShader(ambient);p.setAlpha(Math.min(255,Math.round(230*intensity)));c.drawRect(0,0,w,h,p);
        for(int k=0;k<sheets.length;k++){
            Sheet s=sheets[k];float power=Math.min(1.35f,intensity)*(k<2?.67f:1);
            p.setStyle(Paint.Style.FILL);p.setShader(s.material);p.setAlpha(Math.min(255,(int)(210*power)));c.drawPath(s.surface,p);
            p.setShader(tint);p.setAlpha(Math.min(255,(int)(24*power)));c.drawPath(s.shade,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(w*.044f);p.setAlpha((int)(13*power));c.drawPath(s.edge,p);
            p.setStrokeWidth(w*.015f);p.setAlpha((int)(48*power));c.drawPath(s.edge,p);
            p.setStrokeWidth(Math.max(1,w*.0038f));p.setAlpha(Math.min(255,(int)((160+38*high)*power)));c.drawPath(s.edge,p);
            p.setStrokeWidth(Math.max(1,w*.002f));p.setAlpha((int)(43*power));c.drawPath(s.fold,p);
        }
        p.setStyle(Paint.Style.FILL);p.setShader(null);p.setAlpha(255);
    }
}
