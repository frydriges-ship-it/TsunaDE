package com.tarjamp.music;
public final class TsunamiLayoutTest {
    static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    public static void main(String[] args){
        for(int w:new int[]{320,360,600,800,1080})for(int h:new int[]{260,400,580,900,1440}){
            int top=48,labels=148,gap=10;
            TsunamiLayout p=TsunamiLayout.compute(w,h,top,labels,260,gap);
            check(p.size>0,"portal size");
            check(p.portalX-p.size/2>=0&&p.portalX+p.size/2<=w,"portal x");
            check(p.portalY-p.size/2>=top&&p.portalY+p.size/2<=h,"portal y");
            check(p.labelsY>=top&&p.labelsY+p.labelsHeight<=h,"labels y");
            check(p.labelsX>=0&&p.labelsX+p.labelsWidth<=w,"labels x");
            if(p.landscape)check(p.portalX+p.size/2<=p.labelsX,"side by side");
            else check(p.portalY+p.size/2<=p.labelsY,"no portal text overlap");
        }
        System.out.println("TsunamiLayoutTest passed");
    }
}
