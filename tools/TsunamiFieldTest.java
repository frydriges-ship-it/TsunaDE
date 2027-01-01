package com.tarjamp.music;
public final class TsunamiFieldTest {
    public static void main(String[] args){
        for(int w:new int[]{320,720,1080})for(int h:new int[]{300,760,1560})for(int strength:new int[]{0,30,85,100})for(int length:new int[]{0,35,100}){
            TsunamiField field=TsunamiField.compute(w,h,h*.45f,strength,length);
            if(field.edge<1||field.end<field.edge||field.end>h)throw new AssertionError("bounds");
            if(field.mirror!=(field.end>field.edge))throw new AssertionError("mirror");
            if((strength==0||length==0)&&field.mirror)throw new AssertionError("disabled");
            for(int i=1;i<field.stops.length;i++)if(field.stops[i]<field.stops[i-1]||field.stops[i]>1)throw new AssertionError("gradient");
            if(field.stops[field.stops.length-2]!=field.end/(float)h)throw new AssertionError("opaque edge");
        }
        System.out.println("TsunamiFieldTest passed");
    }
}
