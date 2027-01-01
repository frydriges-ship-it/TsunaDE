package com.tarjamp.music;

import java.util.*;

class FlowGeometryTest {
    static void require(boolean value,String name){if(!value)throw new AssertionError(name);}
    static float width(float[] v){float min=Float.MAX_VALUE,max=-Float.MAX_VALUE;for(int i=0;i<v.length;i+=2){min=Math.min(min,v[i]);max=Math.max(max,v[i]);}return max-min;}
    static void mainTest(){
        float[] center=new float[FlowGeometry.N*2],side=center.clone(),reflection=center.clone(),rubber=center.clone();
        FlowGeometry.mesh(center,0,180,220,360,160,0,0);
        FlowGeometry.mesh(side,1,180,220,360,160,0,0);
        FlowGeometry.mesh(rubber,0,180,220,360,160,1,.6f);
        require(width(center)>160&&width(center)<170,"subtle resting bulge");
        require(width(side)<width(center)*.58,"side card perspective");
        require(width(rubber)>width(center),"rubber stretch");
        require(FlowGeometry.position(3,360)>FlowGeometry.position(2,360),"depth ordering");
        float floor=FlowGeometry.bottom(center);
        FlowGeometry.reflection(center,reflection,180,floor,.46f);
        for(int i=1;i<center.length;i+=2){require(Float.isFinite(center[i])&&Float.isFinite(reflection[i]),"finite geometry");require(Math.abs((reflection[i]-floor)-(floor-center[i])*.46f)<.002f,"reflection synchronized");}
        for(float t=0;t<1;t+=.05f)require(Float.isFinite(FlowGeometry.spring(.7f,1,2,t)),"finite spring");
        require(Math.abs(FlowGeometry.spring(.7f,1,2,.68f)-1)<.02f,"spring settle");
        require(FlowGeometry.target(.08f,0,-3,3)==0,"tap not a swipe");
        require(FlowGeometry.target(.8f,1,-3,3)==1,"one swipe");
        require(FlowGeometry.target(9,8,-2,2)==2,"bounded fling");
        require(FlowColors.from(new ArtworkPalette(0xff333333,0xffeeeeee,true))==FlowColors.DEFAULT,"neutral fallback");
        FlowColors c=FlowColors.from(new ArtworkPalette(0xff246a75,0xffffda40,false));
        require(c.cool!=c.warm&&ArtworkPalette.hi(c.dark)<45,"dynamic contrasting palette");
        require(FlowColors.mix(c,FlowColors.DEFAULT,0)==c&&FlowColors.mix(c,FlowColors.DEFAULT,1)==FlowColors.DEFAULT,"palette endpoints");
        TsunamiPreviewCycle<Long> cycle=new TsunamiPreviewCycle<>(x->x);cycle.submit(Arrays.asList(10L,20L,30L,40L),3);cycle.select(20L);
        require(cycle.peek(0)==20L&&cycle.peek(1)!=20L&&cycle.peek(-1)!=20L,"read-only window");require(cycle.peek(0)==20L,"peek does not select");cycle.remove(20L);require(!cycle.contains(20L)&&cycle.peek(0)!=null,"safe dislike");
        System.out.println("Flow projection, squircle, spring, reflection, palette and preview window passed");
    }
    public static void main(String[] args){mainTest();}
}
