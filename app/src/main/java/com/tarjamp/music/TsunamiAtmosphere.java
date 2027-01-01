package com.tarjamp.music;

import android.graphics.*;

/** Continuous full-bleed album field. The reflection shares the exact edge
 * sample of the cover; the tinted shade reaches opacity before the mirror ends. */
final class TsunamiAtmosphere {
    private final Paint image=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint field=new Paint(3),shade=new Paint(3),halo=new Paint(3);
    private final RectF rect=new RectF();
    private int width=-1,height=-1,tone,base,keyEdge,keyEnd;
    private TsunamiField cachedGeometry;private int gw,gh,gr,gl,gp;
    private LinearGradient fade;
    private RadialGradient light;
    private final Matrix matrix=new Matrix();
    private static int alpha(int c,int a){return (c&0xffffff)|(a<<24);}
    private void update(int w,int h,TsunamiField geometry,int color,int baseColor){
        if(w==width&&h==height&&geometry.edge==keyEdge&&geometry.end==keyEnd&&color==tone&&baseColor==base)return;
        width=w;height=h;keyEdge=geometry.edge;keyEnd=geometry.end;tone=color;base=baseColor;
        int dark=ArtworkPalette.mix(0xff080a10,base,.16f);
        int mid=ArtworkPalette.surface(dark,color);
        int lower=ArtworkPalette.mix(dark,mid,.45f);
        int[] colors=geometry.mirror?
            new int[]{alpha(dark,154),alpha(dark,65),alpha(mid,145),alpha(mid,206),lower,dark}:
            new int[]{alpha(dark,154),alpha(dark,65),alpha(mid,145),lower,dark};
        fade=new LinearGradient(0,0,0,h,colors,geometry.stops,Shader.TileMode.CLAMP);
        field.setColor(dark);
        light=new RadialGradient(0,0,1,new int[]{alpha(color,46),alpha(color,18),alpha(color,0)},new float[]{0,.54f,1},Shader.TileMode.CLAMP);
        shade.setShader(fade);halo.setShader(light);
    }
    private void pair(Canvas c,Bitmap b,int w,TsunamiField geometry,int opacity){
        if(b==null||b.isRecycled()||opacity<=0)return;
        int edge=geometry.edge;
        float scale=Math.max(w/(float)b.getWidth(),edge/(float)b.getHeight());
        float dw=b.getWidth()*scale,dh=b.getHeight()*scale;
        float y=(edge-dh)*.36f;
        rect.set((w-dw)*.5f,y,(w+dw)*.5f,y+dh);
        image.setAlpha(opacity);
        int saved=c.save();c.clipRect(0,0,w,edge);c.drawBitmap(b,null,rect,image);c.restoreToCount(saved);
        if(geometry.mirror){
            // Exact continuity at edge: same opacity, same sampled row, reversed
            // vertical direction. The shade (not a hard clip) controls diffusion.
            saved=c.save();c.clipRect(0,edge,w,geometry.end);
            c.translate(0,2f*edge);c.scale(1,-1);
            c.drawBitmap(b,null,rect,image);c.restoreToCount(saved);
        }
        image.setAlpha(255);
    }
    void draw(Canvas c,int w,int h,Bitmap old,Bitmap now,float cross,int oldColor,int newColor,int base,int opacity,int reflection,int length,float px,float py,float radius){
        if(w<1||h<2)return;
        float f=Math.max(0,Math.min(1,cross));
        int bottom=Math.round(py+radius);
        if(cachedGeometry==null||gw!=w||gh!=h||gr!=reflection||gl!=length||gp!=bottom){gw=w;gh=h;gr=reflection;gl=length;gp=bottom;cachedGeometry=TsunamiField.compute(w,h,bottom,reflection,length);}
        TsunamiField geometry=cachedGeometry;
        int color=ArtworkPalette.mix(oldColor,newColor,f);color=0xff000000|(color&0x00fcfcfc);
        update(w,h,geometry,color,base);
        c.drawRect(0,0,w,h,field);
        int a=Math.max(0,Math.min(255,Math.round(opacity*2.55f)));
        if(old!=null&&f<1){
            float next=now==null?0:a*f/255f;
            int retiring=Math.round(a*(1-f)/Math.max(.001f,1-next));
            pair(c,old,w,geometry,retiring);
        }
        pair(c,now,w,geometry,Math.round(a*f));
        c.drawRect(0,0,w,h,shade);
        float r=Math.max(w*.40f,radius*1.85f);
        matrix.setScale(r,r*.85f);matrix.postTranslate(px,py);
        light.setLocalMatrix(matrix);
        c.drawRect(0,0,w,h,halo);
    }
}
