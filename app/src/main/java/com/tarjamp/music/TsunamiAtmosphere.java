package com.tarjamp.music;

import android.graphics.*;

/** Album surface with one vertically mirrored continuation and an opaque tint
 * above both. No full-size offscreen compositing, runtime shader or blur per frame. */
final class TsunamiAtmosphere {
    private final Paint image=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint field=new Paint(3),shade=new Paint(3),halo=new Paint(3);
    private final RectF rect=new RectF();
    private int width=-1,height=-1,tone,base,keyEdge;
    private LinearGradient fade;
    private RadialGradient light;
    private final Matrix matrix=new Matrix();
    private void update(int w,int h,int edge,int color,int baseColor){
        if(w==width&&h==height&&edge==keyEdge&&color==tone&&baseColor==base)return;
        width=w;height=h;keyEdge=edge;tone=color;base=baseColor;
        int dark=ArtworkPalette.mix(0xff080a10,base,.26f);
        int mid=ArtworkPalette.mix(dark,color,.48f);
        float at=Math.max(.2f,Math.min(.7f,edge/(float)h));
        fade=new LinearGradient(0,0,0,h,new int[]{0xa0080a10,0x20080a10,(mid&0xffffff)|0x52000000,(mid&0xffffff)|0xdd000000,dark},new float[]{0,at*.46f,at,Math.min(.91f,at+.22f),1},Shader.TileMode.CLAMP);
        field.setColor(dark);
        light=new RadialGradient(0,0,1,new int[]{(color&0xffffff)|0x48000000,(color&0xffffff)|0x14000000,color&0xffffff},new float[]{0,.54f,1},Shader.TileMode.CLAMP);
        shade.setShader(fade);halo.setShader(light);
    }
    private void pair(Canvas c,Bitmap b,int w,int h,int edge,int alpha,int reflect,int length){
        if(b==null||b.isRecycled()||alpha<=0)return;
        float scale=Math.max(w/(float)b.getWidth(),edge/(float)b.getHeight());
        float dw=b.getWidth()*scale,dh=b.getHeight()*scale;
        float y=(edge-dh)*.36f;
        rect.set((w-dw)*.5f,y,(w+dw)*.5f,y+dh);
        image.setAlpha(alpha);
        int saved=c.save();c.clipRect(0,0,w,edge);c.drawBitmap(b,null,rect,image);c.restoreToCount(saved);
        if(reflect>0&&length>0){
            float bottom=Math.min(h,edge+(h-edge)*Math.min(1,length/100f*1.7f));
            saved=c.save();c.clipRect(0,edge,w,bottom);c.translate(0,2f*edge);c.scale(1,-1);
            image.setAlpha(Math.round(alpha*reflect/100f*.60f));c.drawBitmap(b,null,rect,image);c.restoreToCount(saved);
        }
        image.setAlpha(255);
    }
    void draw(Canvas c,int w,int h,Bitmap old,Bitmap now,float cross,int oldColor,int newColor,int base,int opacity,int reflection,int length,float px,float py,float radius){
        if(w<1||h<1)return;
        float f=Math.max(0,Math.min(1,cross));
        // Cover extent follows viewport dimensions, never the moving portal.
        int edge=(int)Math.min(h*.70f,Math.max(w*.83f,h*.48f));
        int color=ArtworkPalette.mix(oldColor,newColor,f);color=0xff000000|(color&0x00fcfcfc);
        update(w,h,edge,color,base);
        c.drawRect(0,0,w,h,field);
        int alpha=Math.max(0,Math.min(255,Math.round(opacity*2.55f)));
        if(old!=null&&f<1){
            float next=now==null?0:alpha*f/255f;
            int retiring=Math.round(alpha*(1-f)/Math.max(.001f,1-next));
            pair(c,old,w,h,edge,retiring,reflection,length);
        }
        pair(c,now,w,h,edge,Math.round(alpha*f),reflection,length);
        c.drawRect(0,0,w,h,shade);
        float r=Math.max(w*.35f,radius*1.65f);
        matrix.setScale(r,r*.85f);matrix.postTranslate(px,py);
        light.setLocalMatrix(matrix);
        c.drawRect(0,0,w,h,halo);
    }
}
