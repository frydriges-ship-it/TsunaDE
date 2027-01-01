package com.tarjamp.music;

/** Geometry in pixels. All controls reserve their space before artwork is sized. */
final class TsunamiLayout {
    final int portalX,portalY,size,labelsX,labelsY,labelsWidth,labelsHeight;
    final boolean landscape;
    private TsunamiLayout(int x,int y,int s,int lx,int ly,int lw,int lh,boolean landscape){
        portalX=x;portalY=y;size=s;labelsX=lx;labelsY=ly;labelsWidth=lw;labelsHeight=lh;this.landscape=landscape;
    }
    static TsunamiLayout compute(int w,int h,int top,int labels,int desired,int gap){
        int aw=Math.max(1,w),ah=Math.max(1,h-top-gap);
        boolean wide=aw>ah*1.36f&&aw>desired*1.65f;
        if(wide){
            int left=Math.round(aw*.47f);
            int size=Math.min(desired,Math.min(left-gap*2,ah-gap*2));
            size=Math.max(1,size);
            int cx=left/2,cy=top+ah/2;
            int lh=Math.min(labels,ah);
            return new TsunamiLayout(cx,cy,size,left+gap,top+(ah-lh)/2,Math.max(1,aw-left-gap*2),lh,true);
        }
        int lh=Math.min(labels,Math.max(1,ah-gap-1));
        int available=Math.max(1,ah-lh-gap);
        int size=Math.max(1,Math.min(desired,Math.min(Math.round(aw*.78f),available)));
        int extra=Math.max(0,available-size);
        int y=top+Math.round(extra*.40f)+size/2;
        return new TsunamiLayout(aw/2,y,size,gap,Math.min(h-lh,y+size/2+gap),Math.max(1,aw-gap*2),lh,false);
    }
}
