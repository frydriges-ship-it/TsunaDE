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
        require(width(side)<width(center)*.68,"side card perspective");
        require(width(rubber)>width(center),"rubber stretch");
        float[] flat=center.clone(),lens=center.clone();FlowGeometry.mesh(flat,0,180,220,360,160,0,0,0);FlowGeometry.mesh(lens,0,180,220,360,160,0,0,1);
        require(Math.abs(width(flat)-160)<.01f&&width(lens)<167&&width(lens)>width(flat),"adjustable mild lens");
        // Right-side card: the inner (left) edge is nearer and taller.
        int n=FlowGeometry.GRID+1,inner=2*(n*FlowGeometry.GRID+1),outer=2*(n*FlowGeometry.GRID+FlowGeometry.GRID-1);
        require(side[inner+1]-side[2+1]>side[outer+1]-side[2*(FlowGeometry.GRID-1)+1],"near edge perspective");
        require(FlowGeometry.position(3,360)>FlowGeometry.position(2,360),"depth ordering");
        float floor=FlowGeometry.floor(0,220,160);
        FlowGeometry.reflection(center,reflection,180,floor,.46f);
        for(int i=1;i<center.length;i+=2){require(Math.abs(reflection[i-1]-center[i-1])<.001f,"reflection horizontal alignment");require(Float.isFinite(center[i])&&Float.isFinite(reflection[i]),"finite geometry");require(Math.abs((reflection[i]-floor)-(floor-center[i])*.46f)<.002f,"reflection synchronized");}
        float[] plane=new float[8],left=new float[8],right=new float[8],flex=new float[8];
        FlowGeometry.quad(plane,0,180,220,360,160,0,0,0);
        FlowGeometry.quad(right,1,180,220,360,160,0,0,0);
        FlowGeometry.quad(left,-1,180,220,360,160,0,0,0);
        FlowGeometry.quad(flex,0,180,220,360,160,1,.6f,1);
        require(Math.abs(width(plane)-160)<.01f,"unwarped central artwork");
        require(width(right)<width(plane)*.68f&&width(left)<width(plane)*.68f,"compact side panels");
        require(right[5]-right[3]>right[7]-right[1],"reversed side perspective");
        require(left[7]-left[1]>left[5]-left[3],"mirrored side perspective");
        require(width(flex)>width(plane)&&width(flex)<width(plane)*1.06f,"gentle elastic optics");
        float[] mirrored=new float[8];float ground=Math.max(right[5],right[7]);FlowGeometry.reflection(right,mirrored,180,ground,.46f);
        for(int k=0;k<8;k+=2)require(mirrored[k]==right[k]&&mirrored[k+1]>=ground,"reflection stays below floor");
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
