package com.tarjamp.music;
/** Geometry of the continuous poster/reflection fade, independent from Canvas. */
final class TsunamiField {
    final int edge,end;
    final float[] stops;
    final boolean mirror;
    private TsunamiField(int edge,int end,float[] stops,boolean mirror){this.edge=edge;this.end=end;this.stops=stops;this.mirror=mirror;}
    static TsunamiField compute(int w,int h,float portalBottom,int reflection,int length){
        h=Math.max(2,h);
        int edge=Math.max(1,Math.min(h-1,(int)Math.min(h*.70f,Math.max(h*.42f,Math.min(w*.96f,portalBottom)))));
        float strength=Math.max(0,Math.min(1,reflection/100f));
        float distance=Math.max(0,Math.min(1,length/100f*1.7f))*strength;
        int end=Math.min(Math.min(h-1,edge*2),edge+Math.round((h-edge)*distance));
        boolean mirror=end>edge+1;
        if(!mirror)end=edge;
        float e=edge/(float)h,z=end/(float)h;
        float shoulder=e*.72f;
        // At the exact image boundary both samples are identical. Reach full
        // opacity at the exact end of the reflected interval (no bottom seam).
        float[] stops=mirror?new float[]{0,e*.31f,shoulder,e,z,1}:new float[]{0,e*.31f,shoulder,e,1};
        return new TsunamiField(edge,end,stops,mirror);
    }
}
