package com.tarjamp.music;

/** Color atmosphere is deliberately distinct from normal monochrome player themes. */
final class FlowColors {
    static final FlowColors DEFAULT=new FlowColors(0xff10091e,0xffbc48ff,0xffff983e,0xffe98cff);
    final int dark,cool,warm,accent;
    FlowColors(int d,int c,int w,int a){dark=d;cool=c;warm=w;accent=a;}
    static int hue(float h,float s,float v){
        h=(h%6+6)%6;float chroma=v*s,x=chroma*(1-Math.abs(h%2-1)),m=v-chroma;
        float r=0,g=0,b=0;switch((int)h){case 0:r=chroma;g=x;break;case 1:r=x;g=chroma;break;case 2:g=chroma;b=x;break;case 3:g=x;b=chroma;break;case 4:r=x;b=chroma;break;default:r=chroma;b=x;}
        return ArtworkPalette.rgb(Math.round((r+m)*255),Math.round((g+m)*255),Math.round((b+m)*255));
    }
    static FlowColors from(ArtworkPalette palette){
        if(palette==null||palette.neutral||Math.max(ArtworkPalette.hi(palette.dominant)-ArtworkPalette.lo(palette.dominant),ArtworkPalette.hi(palette.contrast)-ArtworkPalette.lo(palette.contrast))<25)return DEFAULT;
        int source=ArtworkPalette.hi(palette.dominant)-ArtworkPalette.lo(palette.dominant)>28?palette.dominant:palette.contrast;
        float base=ArtworkPalette.hue(source),other=ArtworkPalette.hue(palette.contrast);
        float delta=Math.abs(base-other);delta=Math.min(delta,6-delta);
        if(delta<.65f||ArtworkPalette.hi(palette.contrast)-ArtworkPalette.lo(palette.contrast)<24)other=base+1.55f;
        int a=hue(base,.74f,1f),b=hue(other,.80f,1f);
        // Keep the edge bright, but the environment dark enough for readable controls.
        int dark=ArtworkPalette.mix(0xff080615,ArtworkPalette.mix(a,b,.30f),.055f);
        return new FlowColors(dark,a,b,ArtworkPalette.mix(a,0xfffef5ff,.43f));
    }
    static FlowColors mix(FlowColors a,FlowColors b,float p){
        if(p<=0)return a;if(p>=1)return b;
        return new FlowColors(ArtworkPalette.mix(a.dark,b.dark,p),ArtworkPalette.mix(a.cool,b.cool,p),ArtworkPalette.mix(a.warm,b.warm,p),ArtworkPalette.mix(a.accent,b.accent,p));
    }
}
