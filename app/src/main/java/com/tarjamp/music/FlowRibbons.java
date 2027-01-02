package com.tarjamp.music;

import android.graphics.*;

/** A cached emissive silk surface. Only four GPU-composited textured quads
 * move each frame, avoiding path tessellation and hard sampled wave edges. */
final class FlowRibbons {
    private final Paint p=new Paint(3);
    private final RectF dest=new RectF();
    private static final Bitmap[] silk={create(0),create(1)};
    private final Matrix matrix=new Matrix();
    private final RadialGradient ambience=new RadialGradient(0,0,1,new int[]{0x44ffffff,0x11ffffff,0x00ffffff},new float[]{0,.55f,1},Shader.TileMode.CLAMP);
    private int cool,warm,fadeTone,fadeHeight;private LinearGradient fade;private PorterDuffColorFilter coolTint,warmTint;
    private static Bitmap create(int type){
        int w=360,h=116;int[] pixels=new int[w*h];
        for(int x=0;x<w;x++){
            double u=x/(double)(w-1),phase=type==0?.2:2.8;
            double ridge=h*(.50+.19*Math.sin(u*6.2+phase)+.055*Math.cos(u*11.7+phase));
            double fold=h*(.07+.075*(.5+.5*Math.cos(u*7.7+phase)));
            for(int y=0;y<h;y++){
                double d=(y-ridge),sheet=(d+fold*.75)/Math.max(1,fold);
                double outer=.13*Math.exp(-d*d/150),edge=.56*Math.exp(-d*d/2.1);
                double body=.21*Math.exp(-sheet*sheet*1.6),crease=.095*Math.exp(-Math.pow((d+fold*.42)/2.4,2));
                double fade=Math.min(1,Math.min(y,h-1-y)/12.0);
                int a=(int)(255*Math.min(.92,outer+edge+body+crease)*fade);
                pixels[y*w+x]=(a<<24)|0xffffff;
            }
        }
        return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
    }
    void draw(Canvas c,int w,int h,float t,FlowColors palette,float cx,float cy,float lower,float bass,float mid,float high,float quality,float intensity){
        c.drawColor(palette.dark);
        if(coolTint==null||cool!=palette.cool||warm!=palette.warm){cool=palette.cool;warm=palette.warm;coolTint=new PorterDuffColorFilter(cool,PorterDuff.Mode.SRC_IN);warmTint=new PorterDuffColorFilter(warm,PorterDuff.Mode.SRC_IN);}
        if(intensity<=0)return;
        p.setShader(ambience);p.setColorFilter(coolTint);p.setAlpha(Math.min(200,(int)(110*intensity)));
        c.save();c.translate(cx*w,cy*h);c.scale(w*.73f,h*.39f);c.drawCircle(0,0,1,p);c.restore();p.setShader(null);
        for(int k=0;k<4;k++){
            float phase=t*.54f+k*1.8f;
            float center=(k<2?cy+(k-.5f)*.04f:lower+(k-2.5f)*.054f)*h;
            float span=h*(k<2?.21f:.33f)*(1+.12f*bass+.09f*(float)Math.sin(phase));
            float dx=w*.095f*(float)Math.sin(phase),dy=h*.012f*(float)Math.sin(phase*.8f+k);
            dest.set(-w*.26f+dx,center-span/2+dy,w*1.26f+dx,center+span/2+dy);
            p.setColorFilter(k%2==0?coolTint:warmTint);
            p.setAlpha(Math.min(255,(int)((k<2?92:164)*intensity*(.85f+.15f*high))));
            c.save();c.rotate((float)Math.sin(phase*.5f)*3.2f,w*.5f,center);c.drawBitmap(silk[k%2],null,dest,p);c.restore();
        }
        p.setShader(null);p.setColorFilter(null);p.setAlpha(255);
        if(fade==null||fadeHeight!=h||fadeTone!=palette.dark){fadeHeight=h;fadeTone=palette.dark;fade=new LinearGradient(0,h*.86f,0,h,palette.dark&0xffffff,palette.dark,Shader.TileMode.CLAMP);}
        p.setShader(fade);c.drawRect(0,h*.86f,w,h,p);p.setShader(null);
    }
}
