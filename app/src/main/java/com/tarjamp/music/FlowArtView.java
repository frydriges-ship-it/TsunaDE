package com.tarjamp.music;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import java.util.*;
import java.nio.*;

/** The seven cards, their light and their floor reflections share one projected mesh.
 * The view has no playback ownership; commits go back to the real Flow queue. */
final class FlowArtView extends View {
    static final class Item {
        final long id; final Track track; int slot;
        Bitmap image,soft,previous,reflection,reflectionSource; BitmapShader shader; Bitmap shaderSource; FlowColors colors=FlowColors.DEFAULT,oldColors=FlowColors.DEFAULT;long imageAt;
        FlowColors at(long now,boolean instant){return instant?colors:FlowColors.mix(oldColors,colors,FlowGeometry.smooth((now-imageAt)/360f));}
        Item(Track track,int slot){this.track=track;this.slot=slot;id=track==null?Long.MIN_VALUE:track.id;}
    }
    interface Listener {
        void focus(Item item);
        void choose(Item item);
        void activate();
        void colors(FlowColors colors);
    }
    private final MainActivity host; private final Listener listener;
    private final FlowRibbons ribbons=new FlowRibbons();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path edge=new Path(), unitPath=new Path();
    private final RectF unit=new RectF(0,0,1,1);
    private final float[] corners={0,0,1,0,1,1,0,1};
    private final float[] quad=new float[8],refQuad=new float[8];
    private final Matrix[] planes=new Matrix[7],refPlanes=new Matrix[7];
    private final Path[] outlines=new Path[7];
    private final Matrix textureMatrix=new Matrix();
    private RadialGradient halo; private int haloColor; private float haloSize;
    private final Matrix rimMatrix=new Matrix();
    private final float[][] mesh=new float[7][FlowGeometry.N*2],mirror=new float[7][FlowGeometry.N*2];
    private final int[][] reflectionColors=new int[2][FlowGeometry.N];
    private final int[] order=new int[7];
    private final float[] floors=new float[7];
    private final RectF[] hits=new RectF[7];
    private final ByteBuffer fft=ByteBuffer.allocateDirect(4096).order(ByteOrder.nativeOrder());
    private final float[] bands=new float[3],targets=new float[3],meter=new float[25];
    private final Bitmap placeholder;
    private final boolean react,coverVisible,glowEnabled,customMotion,artColors;
    private final float lens,deformation,reflectionLength,reflectionBrightness,diffusion,glowStrength,ribbonStrength,audioSensitivity,coverOpacity;
    private final int springDuration,ribbonDensity,customColor;private final FlowColors fixedColors;
    private final ArrayList<Item> items=new ArrayList<>(7);
    private FlowColors atmosphere=FlowColors.DEFAULT;
    private LinearGradient rim;private int rimCool,rimWarm;private long focusId=Long.MAX_VALUE;
    private float cx,cy,width,size,lower,meterX,meterY,meterW,offset,strain,bend,activity,clock,reveal=1;
    private float startOffset,startX,startY,lastX;private long lastTouch;
    private boolean horizontal,tracking,settling,visible=true,geometryDirty=true;
    private boolean reduced;private int center,focused;
    private long frame,lastAudio,lastColors; private int lastNotifiedCool,lastNotifiedWarm;private float frameAverage=.016f; private VelocityTracker velocity;
    private NativeMotion.Handle movement;
    FlowArtView(MainActivity host,Listener listener){
        super(host);this.host=host;this.listener=listener;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        react=host.designFlag("tsunamiMusicReactive",true);coverVisible=host.designFlag("tsunamiCoverVisible",true);glowEnabled=host.designFlag("tsunamiOrbGlow",true);artColors=host.designFlag("tsunamiGlowArtColor",true);
        customMotion=host.motionFor("screenMotion");lens=host.designInt("tsunamiLens",20)/100f;deformation=host.designInt("tsunamiDeformation",100)/100f;
        reflectionLength=FlowGeometry.clamp(host.designInt("tsunamiReflectionLength",35)*.46f/35,0,.93f);reflectionBrightness=FlowGeometry.clamp(host.designInt("tsunamiReflection",85)/85f,0,1.18f);
        diffusion=FlowGeometry.clamp(host.designInt("tsunamiReflectionDiffusion",70)/100f,0,1);glowStrength=FlowGeometry.clamp(host.designInt("tsunamiGlowStrength",75)/75f,0,1.34f);
        ribbonStrength=FlowGeometry.clamp(host.designInt("portalIntensity",60)/60f,0,1.67f);ribbonDensity=host.designInt("portalRings",4);customColor=host.designInt("tsunamiGlowColor",0xffc7baff);fixedColors=FlowColors.from(new ArtworkPalette(customColor,customColor,false));
        audioSensitivity=FlowGeometry.clamp(host.designInt("tsunamiBeatSensitivity",55)/55f,0,1.82f);coverOpacity=FlowGeometry.clamp(host.designInt("tsunamiCoverOpacity",100)/100f,0,1);
        springDuration=Math.max(300,Math.min(1100,host.designInt("tsunamiMorph",650)));
        for(int i=0;i<hits.length;i++){hits[i]=new RectF();planes[i]=new Matrix();refPlanes[i]=new Matrix();outlines[i]=new Path();}unitPath.addRoundRect(unit,.17f,.17f,Path.Direction.CW);
        for(int j=0;j<=FlowGeometry.GRID;j++)for(int i=0;i<=FlowGeometry.GRID;i++){
            int n=j*(FlowGeometry.GRID+1)+i;float k=j/(float)FlowGeometry.GRID;
            reflectionColors[0][n]=Color.argb(Math.round(100*k*k*k*(1-diffusion*.40f)),255,255,255);
            reflectionColors[1][n]=Color.argb(Math.round(95*k*k*(1-k)*3*diffusion),255,255,255);
        }
        placeholder=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(placeholder);p.setShader(new LinearGradient(0,0,128,128,0xff39264e,0xff13101d,Shader.TileMode.CLAMP));c.drawRect(0,0,128,128,p);p.setShader(null);p.setColor(0xff9f88bd);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);for(int i=0;i<4;i++)c.drawCircle(64,64,15+i*9,p);p.setStyle(Paint.Style.FILL);c.drawCircle(64,64,6,p);
        android.util.Log.i("TsunaFlow","renderer=ProjectedRoundedCarousel grid="+FlowGeometry.GRID);
    }
    void geometry(float x,float y,float w,float s,float lowerY,float mx,float my,float mw){
        if(cx==x&&cy==y&&width==w&&size==Math.max(1,s)&&lower==lowerY&&meterX==mx&&meterY==my&&meterW==mw)return;cx=x;cy=y;width=w;size=Math.max(1,s);lower=lowerY;meterX=mx;meterY=my;meterW=mw;geometryDirty=true;invalidate();
    }
    void sceneVisible(boolean visible){if(this.visible==visible)return;this.visible=visible;frame=0;if(visible)invalidate();}
    boolean busy(){return tracking||settling;}
    Item visibleItem(){return items.isEmpty()?null:items.get(Math.max(0,Math.min(items.size()-1,Math.round(center+offset))));}
    Bitmap artwork(){Item item=visibleItem();return item==null?null:item.image;}
    boolean same(List<Item> list,int anchor){if(center!=anchor||items.size()!=list.size())return false;for(int i=0;i<list.size();i++)if(items.get(i).id!=list.get(i).id)return false;return true;}
    void bind(List<Item> list,int anchor){
        if(same(list,anchor)){for(int i=0;i<list.size();i++)items.get(i).slot=list.get(i).slot;announce();return;}
        Item previous=visibleItem();long priorAnchor=items.isEmpty()?Long.MIN_VALUE:items.get(center).id;boolean animate=visible&&isShown()&&isAttachedToWindow()&&frame!=0&&anchor>=0&&anchor<list.size()&&priorAnchor!=list.get(anchor).id;stopMotion();tracking=false;releaseVelocity();items.clear();items.addAll(list);center=Math.max(0,Math.min(anchor,items.size()-1));offset=strain=bend=0;
        int previousIndex=-1;if(previous!=null)for(int i=0;i<items.size();i++)if(items.get(i).id==previous.id)previousIndex=i;
        focusId=Long.MAX_VALUE;geometryDirty=true;
        if(previousIndex>=0&&previousIndex!=center&&animate&&motion()){offset=previousIndex-center;settle(0,0,false);}
        
        announce();invalidate();
    }
    private boolean motion(){return customMotion&&NativeMotion.motionAllowed();}
    void artworkChanged(){invalidate();}
    private void stopMotion(){if(movement!=null){movement.cancel();movement=null;}settling=false;reveal=1;}
    private void releaseVelocity(){if(velocity!=null){velocity.recycle();velocity=null;}}
    private void announce(){Item item=visibleItem();focused=items.isEmpty()?0:Math.max(0,Math.min(items.size()-1,Math.round(center+offset)));long id=item==null?Long.MIN_VALUE:item.id;if(id!=focusId){focusId=id;listener.focus(item);}}
    void step(int direction){if(items.isEmpty()||tracking)return;int n=Math.max(-center,Math.min(items.size()-1-center,Math.round(offset)+direction));settle(n,0,true);}
    boolean touch(View owner,MotionEvent e,float localX,float localY){
        if(items.isEmpty())return false;
        int action=e.getActionMasked();float x=localX,y=localY;
        switch(action){
            case MotionEvent.ACTION_DOWN:
                stopMotion();tracking=true;horizontal=false;startOffset=offset;startX=lastX=x;startY=y;lastTouch=e.getEventTime();releaseVelocity();velocity=VelocityTracker.obtain();velocity.addMovement(e);return true;
            case MotionEvent.ACTION_MOVE:
                if(!tracking)return false;if(velocity!=null)velocity.addMovement(e);
                float dx=x-startX,dy=y-startY;if(!horizontal&&Math.abs(dx)>ViewConfiguration.get(host).getScaledTouchSlop()&&Math.abs(dx)>Math.abs(dy)*1.12f){horizontal=true;owner.getParent().requestDisallowInterceptTouchEvent(true);}
                if(horizontal){float raw=startOffset-dx/Math.max(1,width*.28f),lo=-center,hi=items.size()-1-center;offset=raw<lo?lo-(lo-raw)*.20f:raw>hi?hi+(raw-hi)*.20f:raw;offset=FlowGeometry.clamp(offset,lo-.28f,hi+.28f);
                    float speed=(x-lastX)/Math.max(1,e.getEventTime()-lastTouch);float s=FlowGeometry.clamp(speed/2.1f,-1,1);
                    strain+=.45f*(s-strain);bend+=.19f*(strain-bend);geometryDirty=true;announce();invalidate();
                }lastX=x;lastTouch=e.getEventTime();return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if(!tracking)return true;tracking=false;owner.getParent().requestDisallowInterceptTouchEvent(false);float v=0;
                if(velocity!=null){velocity.addMovement(e);velocity.computeCurrentVelocity(1000);v=-velocity.getXVelocity()/Math.max(1,width*.28f);}
                releaseVelocity();
                if(action==MotionEvent.ACTION_CANCEL){settle(0,0,false);return true;}
                if(horizontal){settle(FlowGeometry.target(offset,v,-center,items.size()-1-center),v,true);}
                else{int hit=hit(x,y);if(hit>=0&&hit!=center){settle(hit-center,0,true);}else if(hit==center){owner.performClick();}else settle(0,0,false);}
                return true;
            default:return true;
        }
    }
    private int hit(float x,float y){prepareGeometry();for(int k=items.size()-1;k>=0;k--){int i=order[k];if(hits[i].contains(x,y))return i;}return -1;}
    private void settle(int relative,float velocity,boolean commit){
        stopMotion();relative=Math.max(-center,Math.min(items.size()-1-center,relative));final int target=relative;final float initial=offset,elastic=strain,lag=bend;final float v=FlowGeometry.clamp(velocity,-5,5);
        Runnable finish=()->{movement=null;settling=false;offset=target;strain=bend=0;geometryDirty=true;announce();invalidate();if(commit&&!items.isEmpty()){Item selected=items.get(center+target);if(target!=0)listener.choose(selected);else offset=0;}};
        if(!motion()||!isAttachedToWindow()){finish.run();return;}
        settling=true;movement=NativeMotion.linearFloat(0,1,springDuration,f->{float t=f*.68f;offset=FlowGeometry.spring(initial,target,v,t);strain=FlowGeometry.spring(elastic,0,0,t);bend=FlowGeometry.spring(lag,0,-v*.09f,t);geometryDirty=true;announce();invalidate();},finish);
    }
    private void prepareGeometry(){
        if(!geometryDirty)return;geometryDirty=false;int count=items.size();
        for(int i=0;i<count;i++){
            float r=i-center-offset;
            FlowGeometry.quad(quad,r,cx,cy,width,size,strain*deformation,bend*deformation,lens);
            planes[i].setPolyToPoly(corners,0,quad,0,4);
            outlines[i].reset();unitPath.transform(planes[i],outlines[i]);outlines[i].computeBounds(hits[i],true);
            floors[i]=Math.max(quad[5],quad[7]);
            for(int j=0;j<8;j+=2){refQuad[j]=quad[j];refQuad[j+1]=floors[i]+(floors[i]-quad[j+1])*reflectionLength;}
            refPlanes[i].setPolyToPoly(corners,0,refQuad,0,4);
            order[i]=i;
        }
        for(int i=1;i<count;i++){int v=order[i],j=i-1;while(j>=0&&Math.abs(order[j]-center-offset)<Math.abs(v-center-offset)){order[j+1]=order[j];j--;}order[j+1]=v;}
    }
    private void sampleAudio(float dt,long now){
        PlayerService service=host.service;boolean playing=service!=null&&service.isPlaying();
        activity+=(playing?1-activity:-activity)*Math.min(1,dt*3);
        if(now-lastAudio>110&&!busy()){lastAudio=now;Arrays.fill(targets,0);if(playing&&react&&service.bassEngine!=null&&service.bassEngine.visualData(fft,true)){
            for(int k=0;k<3;k++){int from=k==0?2:k==1?10:48,to=k==0?10:k==1?48:180;float e=0;for(int i=from;i<to;i++){float n=fft.getFloat(i*4);if(Float.isFinite(n))e+=n*n;}targets[k]=FlowGeometry.clamp((float)Math.pow(e/(to-from),.25)*3*audioSensitivity,0,1);}
            for(int i=0;i<meter.length;i++){int bin=2+i*i/4;float n=fft.getFloat(bin*4);meter[i]+=.45f*((Float.isFinite(n)?FlowGeometry.clamp((float)Math.sqrt(Math.abs(n))*3,0,1):0)-meter[i]);}
        }else for(int i=0;i<meter.length;i++)meter[i]*=.83f;}
        for(int i=0;i<3;i++)bands[i]+=(targets[i]-bands[i])*Math.min(1,dt*8);
    }
    private void setRim(FlowColors color){
        if(rim==null||rimCool!=color.cool||rimWarm!=color.warm){rimCool=color.cool;rimWarm=color.warm;rim=new LinearGradient(0,0,1,0,new int[]{rimCool,ArtworkPalette.mix(rimCool,0xffffd6ff,.34f),rimWarm},new float[]{0,.44f,1},Shader.TileMode.CLAMP);}
        rimMatrix.setScale(Math.max(1,size),1);rimMatrix.postTranslate(cx-size*.5f,0);rim.setLocalMatrix(rimMatrix);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;long now=SystemClock.uptimeMillis();float dt=frame==0?.016f:Math.min(.12f,(now-frame)/1000f);frame=now;reduced=!motion();frameAverage+=.045f*(dt-frameAverage);
        if(!reduced){sampleAudio(dt,now);clock+=dt*(.24f+.76f*activity);}
        if(!items.isEmpty()){
            float index=FlowGeometry.clamp(center+offset,0,items.size()-1),fraction=index-(int)index;
            FlowColors desired=artColors?FlowColors.mix(items.get((int)index).at(now,reduced),items.get(Math.min(items.size()-1,(int)index+1)).at(now,reduced),FlowGeometry.smooth(fraction)):fixedColors;
            atmosphere=FlowColors.mix(atmosphere,desired,busy()||reduced?1:Math.min(1,dt*9));if(now-lastColors>=65||reduced){lastColors=now;if(lastNotifiedCool!=atmosphere.cool||lastNotifiedWarm!=atmosphere.warm){lastNotifiedCool=atmosphere.cool;lastNotifiedWarm=atmosphere.warm;listener.colors(atmosphere);}}
        }
        float quality=busy()||ribbonDensity<4?.5f:1;
        ribbons.draw(c,w,h,clock,atmosphere,cx/Math.max(1,w),cy/Math.max(1,h),lower/Math.max(1,h),bands[0],bands[1],bands[2],quality,ribbonStrength);
        prepareGeometry();setRim(atmosphere);
        if(reflectionBrightness>0&&reflectionLength>0&&coverVisible)for(int j=0;j<items.size();j++)if(Math.abs(order[j]-center-offset)<2.1f)drawReflection(c,order[j]);
        if(coverVisible)for(int j=0;j<items.size();j++)drawCard(c,order[j]);
        if(items.isEmpty()){p.setColor(0x20ffffff);p.setStyle(Paint.Style.FILL);c.drawRoundRect(cx-size*.45f,cy-size*.45f,cx+size*.45f,cy+size*.45f,size*.18f,size*.18f,p);}
        drawMeter(c);
        if(visible&&isShown()&&getWindowVisibility()==VISIBLE&&!reduced){if(busy()||activity>.08f)postInvalidateOnAnimation();else postInvalidateDelayed(33);}
    }
    private Bitmap reflection(Item item){
        Bitmap src=item.image;
        if(src==null)return null;
        if(item.reflectionSource==src&&item.reflection!=null)return item.reflection;
        Bitmap result=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
        Canvas cv=new Canvas(result);Paint brush=new Paint(3);
        cv.drawBitmap(item.soft!=null?item.soft:src,null,new RectF(0,0,96,96),brush);
        brush.setShader(new LinearGradient(0,0,0,96,new int[]{0x00ffffff,0x0affffff,0x35ffffff,0x86ffffff},new float[]{0,.35f,.72f,1},Shader.TileMode.CLAMP));
        brush.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));cv.drawRect(0,0,96,96,brush);
        item.reflectionSource=src;item.reflection=result;return result;
    }
    private void drawReflection(Canvas c,int i){
        Item item=items.get(i);Bitmap bitmap=reflection(item);if(bitmap==null)return;
        float q=FlowGeometry.depth(i-center-offset);
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);
        p.setAlpha(Math.min(255,Math.round(155*q*reflectionBrightness*coverOpacity*(1-.35f*diffusion))));
        c.save();c.concat(refPlanes[i]);c.clipPath(unitPath);c.drawBitmap(bitmap,null,unit,p);c.restore();
        p.setAlpha(255);
    }
    private void drawCard(Canvas c,int i){
        float r=i-center-offset,front=(float)Math.exp(-Math.abs(r)*2.1f);
        Item item=items.get(i);Bitmap b=item.image==null?placeholder:item.image;
        if(front>.35f&&glowEnabled&&glowStrength>0){
            int color=ArtworkPalette.mix(atmosphere.cool,atmosphere.warm,.48f);
            if(halo==null||haloColor!=color||haloSize!=size){haloColor=color;haloSize=size;halo=new RadialGradient(0,0,1,new int[]{(color&0xffffff)|0x55000000,(color&0xffffff)|0x19000000,color&0xffffff},new float[]{0,.55f,1},Shader.TileMode.CLAMP);}
            c.save();c.translate(hits[i].centerX(),hits[i].centerY());c.scale(hits[i].width()*.83f,hits[i].height()*.85f);
            p.setShader(halo);p.setAlpha(Math.min(255,(int)(front*glowStrength*180)));c.drawCircle(0,0,1,p);c.restore();
        }
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);
        int opacity=Math.round((190+65*front)*coverOpacity);
        c.save();c.concat(planes[i]);c.clipPath(unitPath);
        p.setAlpha(opacity);c.drawBitmap(b,null,unit,p);
        if(front<.98f){p.setColor(Color.argb((int)(105*(1-front)),8,5,21));c.drawRect(unit,p);}
        c.restore();item.previous=null;
        if(front>.2f&&glowEnabled&&glowStrength>0){
            p.setStyle(Paint.Style.STROKE);p.setStrokeJoin(Paint.Join.ROUND);p.setShader(rim);
            p.setStrokeWidth(Math.max(.8f,size*.0055f));p.setAlpha(Math.min(255,(int)(220*front*glowStrength)));c.drawPath(outlines[i],p);
            p.setShader(null);p.setStrokeWidth(Math.max(.6f,size*.0022f));p.setColor(Color.argb((int)(140*front),255,242,230));c.drawPath(outlines[i],p);
        }
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setAlpha(255);
    }
    private void drawMeter(Canvas c){
        if(meterW<1)return;float pitch=meterW/meter.length,bar=Math.max(1,pitch*.20f);
        p.setStrokeCap(Paint.Cap.ROUND);for(int i=0;i<meter.length;i++){
            float t=i/(float)(meter.length-1),envelope=(float)Math.sin(Math.PI*t),pulse=reduced?.42f:(float)(.42+.18*Math.sin(clock*2.7+i*1.73));
            float height=(.22f+.78f*envelope)*Math.max(.26f,pulse+meter[i]*.75f)*size*.105f;
            float x=meterX-meterW/2+(i+.5f)*pitch;int color=ArtworkPalette.mix(atmosphere.cool,atmosphere.warm,1-Math.abs(t*2-1));p.setColor(color);p.setAlpha(45);p.setStrokeWidth(bar*3.1f);c.drawLine(x,meterY-height/2,x,meterY+height/2,p);p.setAlpha(230);p.setStrokeWidth(bar);c.drawLine(x,meterY-height/2,x,meterY+height/2,p);
        }p.setAlpha(255);p.setStrokeWidth(1);
    }
    @Override protected void onWindowVisibilityChanged(int v){super.onWindowVisibilityChanged(v);frame=0;if(v==VISIBLE)invalidate();}
    @Override protected void onDetachedFromWindow(){stopMotion();releaseVelocity();tracking=false;frame=0;super.onDetachedFromWindow();}
}
