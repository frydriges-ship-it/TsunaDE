package com.tarjamp.music;

/** The shared release curve and lossless drag quantizer. Independent of Android for tests. */
public final class MotionPath {
    private MotionPath(){}
    /** Screen animations must expose intermediate frames even after a stalled UI frame. */
    public static final class FrameClock {
        private long previous=Long.MIN_VALUE,elapsed;
        public long step(long frameNanos){
            if(previous==Long.MIN_VALUE){previous=frameNanos;return 0;}
            long delta=Math.max(0,frameNanos-previous);previous=Math.max(previous,frameNanos);
            elapsed+=Math.min(80000000L,delta);return elapsed;
        }
    }
    public static final class Delta {
        private float remainder;
        public int take(float pixels){
            if(!Float.isFinite(pixels)){reset();return 0;}
            float exact=pixels+remainder;
            int integer=Math.round(exact);
            remainder=exact-integer;
            return integer;
        }
        public void reset(){remainder=0;}
    }
    public static float omega(int duration,int spring){
        float seconds=Math.max(200,Math.min(600,duration))/1000f;
        return (5.8f+1.1f*(100-Math.max(0,Math.min(100,spring)))/100f)/seconds;
    }
    // A critically damped path reaches the target without rebounding into a clipped edge.
    // The finger's release velocity is used unless it would overshoot that boundary.
    public static float velocity(float from,float to,float incoming,float omega){
        if(!Float.isFinite(incoming))return 0;
        float distance=to-from;
        float toward=Math.signum(distance);
        float speed=incoming*toward;
        return toward*Math.max(-Math.min(2f,omega*Math.abs(distance)),Math.min(omega*Math.abs(distance),speed));
    }
    public static float at(float from,float to,float initial,float omega,float t){
        if(t<=0)return from;
        double d=from-to;
        double p=to+(d+(initial+omega*d)*t)*Math.exp(-omega*t);
        return (float)Math.max(0,Math.min(1,p));
    }
    public static int duration(float from,float to,float initial,float omega){
        for(int ms=16;ms<=1500;ms+=16){
            float p=at(from,to,initial,omega,ms*.001f);
            float next=at(from,to,initial,omega,(ms+16)*.001f);
            if(Math.abs(p-to)<.0008f&&Math.abs(next-p)<.00025f)return ms;
        }
        return 1500;
    }
}
