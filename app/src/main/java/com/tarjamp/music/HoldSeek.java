package com.tarjamp.music;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.TextView;

/** One gesture owns the transport key: tap OR seek, never both. */
final class HoldSeek implements View.OnTouchListener, View.OnAttachStateChangeListener {
    final MainActivity host; final TextView key; final int direction,slop;
    boolean down,held; float x,y; long started; Track track;
    HoldSeek(MainActivity host,TextView key,int direction){
        this.host=host;this.key=key;this.direction=direction;slop=ViewConfiguration.get(host).getScaledTouchSlop();
    }
    final Runnable tick=new Runnable(){public void run(){
        if(!down||!key.isAttachedToWindow()||host.service==null||track==null||host.service.current()!=track){cancel();return;}
        if(!held){held=true;host.haptic(key);}
        int duration=host.service.duration();
        int step=(int)Math.min(9000,1200+(SystemClock.uptimeMillis()-started)*2);
        // Keep playing track selected, even when reaching its end.
        host.service.seek(Math.max(0,Math.min(Math.max(0,duration-1000),host.service.position()+direction*step)));
        if(down)key.postDelayed(this,250);
    }};
    void cancel(){down=false;key.removeCallbacks(tick);key.setPressed(false);if(host.motionFor("touchMotion"))NativeMotion.pressScale(key,1,true);if(key.getParent()!=null)key.getParent().requestDisallowInterceptTouchEvent(false);}
    @Override public boolean onTouch(View v,MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                down=true;held=false;x=e.getX();y=e.getY();started=SystemClock.uptimeMillis();track=host.service==null?null:host.service.current();key.setPressed(true);
                if(host.motionFor("touchMotion"))NativeMotion.pressScale(key,.95f,false);
                if(key.getParent()!=null)key.getParent().requestDisallowInterceptTouchEvent(true);
                key.postDelayed(tick,ViewConfiguration.getLongPressTimeout());return true;
            case MotionEvent.ACTION_MOVE:
                if(down&&(Math.abs(e.getX()-x)>slop*2||Math.abs(e.getY()-y)>slop*2))cancel();return true;
            case MotionEvent.ACTION_UP:
                boolean tap=down&&!held;cancel();if(tap){host.haptic(key);key.performClick();}return true;
            case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_POINTER_DOWN:cancel();return true;
            default:return true;
        }
    }
    @Override public void onViewAttachedToWindow(View v){}
    @Override public void onViewDetachedFromWindow(View v){cancel();}
}
