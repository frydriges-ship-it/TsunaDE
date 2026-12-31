package com.tarjamp.music;
public final class MotionPathTest {
    static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    public static void main(String[] args){
        for(int duration:new int[]{200,300,550})for(int spring:new int[]{0,65,100})for(float start:new float[]{.01f,.25f,.6f,.99f})for(float end:new float[]{0f,1f})for(float release:new float[]{-8,-1,0,1,8}){
            float omega=MotionPath.omega(duration,spring),v=MotionPath.velocity(start,end,release,omega);
            int ms=MotionPath.duration(start,end,v,omega);
            float previous=start;
            for(int t=0;t<=ms;t+=4){
                float p=MotionPath.at(start,end,v,omega,t/1000f);
                check(p>=0&&p<=1,"bounded");
                check(Math.abs(p-previous)<.06,"no discontinuous frames");
                previous=p;
            }
            check(Math.abs(MotionPath.at(start,end,v,omega,ms/1000f)-end)<.002,"no terminal snap");
        }
        MotionPath.Delta delta=new MotionPath.Delta();int consumed=0;
        for(int i=0;i<100;i++)consumed+=delta.take(.24f);
        check(consumed==24,"fractional drag preserves distance");
        for(int i=0;i<100;i++)consumed+=delta.take(-.24f);
        check(consumed==0,"reversing drag preserves distance");
        System.out.println("MotionPathTest passed");
    }
}
