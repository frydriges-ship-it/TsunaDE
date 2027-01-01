package com.tarjamp.music;
import android.content.Context;import android.graphics.*;import android.os.SystemClock;import android.view.View;
/** Shared shape for the idle Play and the playing artist portrait. */
final class WaveOrb extends View{
 final Paint paint=new Paint(3);final Path contour=new Path(),triangle=new Path();final RectF dst=new RectF();final int tint;final boolean animated;long start=SystemClock.uptimeMillis();boolean loading,showPortrait;float morph=0,photoMix=1;Bitmap portrait,oldPortrait;String artistKey="";NativeMotion.Handle transition,photoTransition;final CornerPathEffect rounding=new CornerPathEffect(4);int morphDuration=600,portraitDuration=1200,deformation=100,deformSpeed=55;
 int form;boolean glass,classicTsunami;final Paint rimPaint=new Paint(3);LinearGradient glassRim;float rimRadius=-1;
 boolean musicReactive=true,glowEnabled=true,pulseGlow=false,demo=false,audioPlaying;int musicStrength=50,sensitivity=55,glowStrength=40,glowColor=tintFallback(),glowExtent=55;int artistMotion=75,fireStrength=60,sparkStrength=60;boolean fireEnabled=false,sparkEnabled=true;final OrbFlame fire=new OrbFlame();float contentScale=1;long lastSample;final OrbBeat beat=new OrbBeat();java.nio.ByteBuffer fft;RadialGradient halo;int haloColor;final Paint light=new Paint(3);final RectF glowRect=new RectF();final RectF photoBounds=new RectF();int photoGeneration,morphGeneration;
 // The orb shares the original organic contour and photo morph. Its
 // material is a reusable unit-radius shader stack, not a flat painted disc.
 final Paint material=new Paint(3),specular=new Paint(3),shade=new Paint(3);
 final Matrix orbMatrix=new Matrix(),rimMatrix=new Matrix();
 RadialGradient volume,innerShade;SweepGradient bevel;int materialColor;
 void materialFor(int color,float x,float y,float radius,float phase){
    if(volume==null||materialColor!=color){
      materialColor=color;
      int bright=blend(color,Color.WHITE,.64f),deep=blend(color,0xff121320,.68f);
      volume=new RadialGradient(-.33f,-.41f,1.58f,new int[]{bright,color,blend(color,deep,.45f),deep},new float[]{0,.35f,.72f,1},Shader.TileMode.CLAMP);
      innerShade=new RadialGradient(-.16f,-.18f,1.25f,new int[]{0x00ffffff,0x00ffffff,0x16101422,0xbb080b14},new float[]{0,.46f,.78f,1},Shader.TileMode.CLAMP);
      bevel=new SweepGradient(0,0,new int[]{0x20ffffff,0xa0ffffff,0x23ffffff,0xb030344e,0x35ffffff,0xd4ffffff,0x20ffffff},new float[]{0,.14f,.29f,.48f,.64f,.83f,1});
    }
    orbMatrix.reset();orbMatrix.setScale(radius,radius);orbMatrix.postTranslate(x,y);
    volume.setLocalMatrix(orbMatrix);innerShade.setLocalMatrix(orbMatrix);
    rimMatrix.reset();rimMatrix.setRotate(-28f+phase);rimMatrix.postTranslate(x,y);bevel.setLocalMatrix(rimMatrix);
 }
 static int blend(int a,int b,float f){return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));}
 static int tintFallback(){return 0xffc7baff;}
 float activity=0;NativeMotion.Handle activityMotion;
 void setAudioPlaying(boolean p){
    if(audioPlaying==p)return;
    audioPlaying=p;setContentDescription(p&&showPortrait?"Пауза":"Воспроизвести ЦУНАМИ");
    if(activityMotion!=null)activityMotion.cancel();
    float target=p?1f:0f;
    if(animated)activityMotion=NativeMotion.tweenFloat(activity,target,p?420:1100,v->{activity=v;invalidate();},()->{activity=target;activityMotion=null;invalidate();});
    else activity=target;
    lastSample=0;invalidate();
 }
 boolean needsMargin(){return glowEnabled||fireEnabled;}
 void readBeat(long now){if(!animated||(!musicReactive&&!glowEnabled&&!fireEnabled)){beat.reset();return;}if(!audioPlaying){beat.update(now,0,sensitivity);return;}if(lastSample!=0&&now-lastSample<45)return;lastSample=now;float bass=0;if(demo){float cycle=(now%600)/600f;bass=.08f+.65f*(float)Math.exp(-cycle*13f);}else if(getContext() instanceof MainActivity){MainActivity h=(MainActivity)getContext();BassEngine e=h.service==null?null:h.service.bassEngine;if(e!=null){if(fft==null)fft=java.nio.ByteBuffer.allocateDirect(4096).order(java.nio.ByteOrder.nativeOrder());if(e.visualData(fft,true)){float sum=0;for(int i=2;i<=10;i++){float value=fft.getFloat(i*4);if(Float.isFinite(value))sum+=Math.max(0,value)*Math.max(0,value);}bass=Math.min(1,(float)Math.sqrt(Math.sqrt(sum))*1.65f);}}}beat.update(now,bass,sensitivity);}
 void glow(Canvas c,float x,float y,float rad,float f,long now){
   if(!glowEnabled||f<=0||glowStrength<=0)return;
   float reaction=animated&&musicReactive?activity*musicStrength/100f:0;
   float energy=reaction*beat.level,impulse=reaction*beat.pulse;
   float power=glowStrength/100f;
   float alpha=f*power*(.66f+.48f*energy+(pulseGlow?.46f:.20f)*impulse);
   float outer=rad*(1.16f+.28f*glowExtent/100f+.60f*energy+.40f*impulse);
   float flames=animated&&fireEnabled?activity*fireStrength/100f*beat.glow:0;
   float limit=Math.max(rad,Math.min(x,y)-2);
   fire.drawField(c,x,y,rad,outer,limit,Math.min(.92f,alpha),glowColor,flames,now,beat.beatAt,fireEnabled&&sparkEnabled?Math.round(activity*sparkStrength):0);
 }
 WaveOrb(Context c,int tint,boolean motion){super(c);this.tint=tint;animated=motion;if(c instanceof MainActivity){MainActivity h=(MainActivity)c;classicTsunami=h.prefs!=null&&h.prefs.getBoolean("tsunamiLegacyGraphics",false);}setClickable(true);setFocusable(true);setContentDescription("Воспроизвести ЦУНАМИ");}
 void setLoading(boolean l){if(loading!=l){loading=l;invalidate();}}
 void setPortrait(Bitmap b){if(b==portrait)return;final int generation=++photoGeneration;if(photoTransition!=null){photoTransition.cancel();photoTransition=null;}
    Bitmap previous=oldPortrait!=null&&photoMix<.5f?oldPortrait:portrait;oldPortrait=classicTsunami&&b==null?null:previous;portrait=b;
    photoMix=animated&&(oldPortrait!=null||!classicTsunami&&b!=null)?0:1;
    if(photoMix<1)photoTransition=NativeMotion.tweenFloat(0,1,classicTsunami?Math.min(650,portraitDuration):Math.max(260,Math.min(480,portraitDuration)),f->{if(generation!=photoGeneration)return;photoMix=f;invalidate();},()->{if(generation!=photoGeneration)return;photoMix=1;oldPortrait=null;photoTransition=null;invalidate();});else oldPortrait=null;invalidate();
 }
 @Override protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}

 void showArtist(boolean yes){if(showPortrait==yes)return;showPortrait=yes;final int generation=++morphGeneration;if(transition!=null){transition.cancel();transition=null;}float target=yes?1:0;setContentDescription(yes&&audioPlaying?"Пауза":"Воспроизвести ЦУНАМИ");if(animated){transition=NativeMotion.tweenFloat(morph,target,morphDuration,f->{if(generation!=morphGeneration)return;morph=Math.max(0,Math.min(1,f));invalidate();},()->{if(generation!=morphGeneration)return;morph=target;transition=null;invalidate();});}else{morph=target;invalidate();}}
 void image(Canvas c,Bitmap b,float alpha,float x,float y,float r){if(b==null||b.isRecycled()||alpha<=0)return;float scale=Math.max(2*r/b.getWidth(),2*r/b.getHeight()),w=b.getWidth()*scale,h=b.getHeight()*scale;dst.set(x-w/2,y-h/2,x+w/2,y+h/2);paint.setAlpha(Math.round(alpha*255));c.drawBitmap(b,null,dst,paint);paint.setAlpha(255);}

 // Portrait capsule is a single clipped image. Its rim and play control share
 // geometry and do not render a second cover or a full-screen glow texture.
 final RectF capsule=new RectF();
 final Paint portalPaint=new Paint(3),portalShade=new Paint(3),portalRim=new Paint(3);
 final Matrix portalMatrix=new Matrix();
 RadialGradient portalLight;LinearGradient portalGlass;int portalTint;
 void drawCapsule(Canvas c){
    long now=SystemClock.uptimeMillis();
    boolean capture=GlassLens.capturing;
    boolean running=audioPlaying&&!capture&&animated;
    if(running)readBeat(now);
    float cx=getWidth()*.5f,cy=getHeight()*.5f,r=Math.min(cx,cy)*contentScale;
    if(r<=1)return;
    float density=getResources().getDisplayMetrics().density;
    float energy=running&&musicReactive?beat.level*musicStrength/100f:0;
    float phase=running?(now-start)*.001f*deformSpeed/55f:0;
    float drift=running?(float)Math.sin(phase*1.6f)*.018f*deformation/100f:0;
    float rx=r*(.91f+energy*.025f+drift),ry=r*(.97f+energy*.02f-drift);
    if(form==1){rx=ry=r*.96f;}else if(form==3){rx=ry=r*.94f;}
    capsule.set(cx-rx,cy-ry,cx+rx,cy+ry);
    float corner=form==1?r:form==3?r*.30f:r*.62f;
    if(form==2)corner=r*.79f;
    contour.reset();contour.addRoundRect(capsule,corner,corner,Path.Direction.CW);
    int color=glowColor;
    if(portalLight==null||portalTint!=color){
        portalTint=color;
        portalLight=new RadialGradient(0,0,1,new int[]{(color&0xffffff)|0x64000000,(color&0xffffff)|0x22000000,color&0xffffff},new float[]{0,.58f,1},Shader.TileMode.CLAMP);
        portalGlass=new LinearGradient(0,-1,0,1,new int[]{0x3cffffff,0x04ffffff,0x78070b13},new float[]{0,.35f,1},Shader.TileMode.CLAMP);
    }
    portalMatrix.setScale(r*1.27f,r*1.31f);portalMatrix.postTranslate(cx,cy);portalLight.setLocalMatrix(portalMatrix);
    if(glowEnabled){portalPaint.setShader(portalLight);portalPaint.setAlpha(Math.min(255,Math.round(glowStrength*2.55f)));c.drawCircle(cx,cy,r*1.25f,portalPaint);portalPaint.setShader(null);portalPaint.setAlpha(255);}
    portalPaint.setColor(blend(0xff121723,color,.18f));c.drawPath(contour,portalPaint);
    int saved=c.save();c.clipPath(contour);
    // When no verified artist portrait exists, show a designed wave mark —
    // never substitute another album cover or invent a person's photo.
    if(oldPortrait==null||portrait==null){
        portalPaint.setStyle(Paint.Style.STROKE);portalPaint.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<5;i++){
            float y=cy+(i-2)*ry*.19f;
            triangle.reset();triangle.moveTo(cx-rx*.82f,y);
            triangle.cubicTo(cx-rx*.27f,y-ry*.55f,cx+rx*.20f,y+ry*.55f,cx+rx*.86f,y-ry*.10f);
            portalPaint.setColor(blend(color,0xffd9e3ed,.40f));portalPaint.setAlpha(63+i*12);portalPaint.setStrokeWidth(Math.max(density*1.6f,r*.014f));c.drawPath(triangle,portalPaint);
        }
        portalPaint.setAlpha(255);portalPaint.setStyle(Paint.Style.FILL);
    }
    image(c,oldPortrait,portrait==null?1-photoMix:1,cx,cy,Math.max(rx,ry));
    image(c,portrait,photoMix,cx,cy,Math.max(rx,ry));
    portalMatrix.setScale(rx,ry);portalMatrix.postTranslate(cx,cy);portalGlass.setLocalMatrix(portalMatrix);
    portalShade.setShader(portalGlass);c.drawPath(contour,portalShade);portalShade.setShader(null);c.restoreToCount(saved);
    portalRim.setColor(blend(color,Color.WHITE,.40f));portalRim.setAlpha(205);portalRim.setStyle(Paint.Style.STROKE);portalRim.setStrokeWidth(Math.max(1,density*1.35f));c.drawPath(contour,portalRim);portalRim.setStyle(Paint.Style.FILL);portalRim.setAlpha(255);
    // Always a clear action: large incoming play disc, compact pause/play disc
    // while active, with a large touch target provided by the entire capsule.
    float active=OrbBeat.smooth(morph);
    float button=r*(.34f-.09f*active)*(isPressed()?.94f:1f),bx=cx+rx*.43f*active,by=cy+ry*.50f*active;
    int buttonColor=ArtworkPalette.ensureContrast(blend(color,0xffedf2fa,.68f),0xff10151e,4.5);portalPaint.setColor(buttonColor);c.drawCircle(bx,by,button,portalPaint);
    portalPaint.setColor(ArtworkPalette.ink(buttonColor));
    if(loading){portalPaint.setStyle(Paint.Style.STROKE);portalPaint.setStrokeWidth(Math.max(density*2,button*.08f));portalPaint.setStrokeCap(Paint.Cap.ROUND);c.drawArc(bx-button*.47f,by-button*.47f,bx+button*.47f,by+button*.47f,(now%1200)*.3f,245,false,portalPaint);portalPaint.setStyle(Paint.Style.FILL);}
    else if(showPortrait&&audioPlaying){
        float bw=button*.18f,bh=button*.43f;
        c.drawRoundRect(bx-bw*1.65f,by-bh,bx-bw*.22f,by+bh,bw*.30f,bw*.30f,portalPaint);
        c.drawRoundRect(bx+bw*.22f,by-bh,bx+bw*1.65f,by+bh,bw*.30f,bw*.30f,portalPaint);
    }else{
        triangle.reset();triangle.moveTo(bx-button*.25f,by-button*.43f);triangle.lineTo(bx+button*.48f,by);triangle.lineTo(bx-button*.25f,by+button*.43f);triangle.close();
        portalPaint.setPathEffect(rounding);c.drawPath(triangle,portalPaint);portalPaint.setPathEffect(null);
    }
    if(!capture&&animated&&(loading||running&&musicReactive)&&isShown()&&getWindowVisibility()==VISIBLE&&!(getContext() instanceof MainActivity&&((MainActivity)getContext()).screenAnimating))postInvalidateDelayed(33);
 }
 @Override protected void onDraw(Canvas c){if(!classicTsunami){drawCapsule(c);return;}long now=SystemClock.uptimeMillis();boolean capture=GlassLens.capturing;if(!capture)readBeat(now);float x=getWidth()*.5f,y=getHeight()*.5f,r=Math.min(x,y)*contentScale,t=animated?(now-start)/1000f*deformSpeed/55f:0;if(r<=0)return;float f=OrbBeat.smooth(morph),musicScale=animated&&musicReactive?activity*beat.level*musicStrength/100f*.055f:0,rad=r*(.91f+.09f*f)*(1+f*musicScale);if(!capture)glow(c,x,y,rad,.48f+.52f*f,now);contour.reset();for(int i=0;i<=72;i++){double a=i*Math.PI*2/72;float organic=.085f*(float)Math.sin(a*3+t*1.1)+.055f*(float)Math.cos(a*2-t*.83)+.025f*(float)Math.sin(a*4+t*.6);float drift=animated?(.45f+.55f*f)*artistMotion/100f*(.50f+.40f*activity):0;float mod=1+((1-f)*(1-f)*deformation/100f+drift)*organic;if(form==1)mod=1;
 if(form==2)mod=.91f+.08f*(float)Math.cos(6*a+t*1.35);
 if(form==3)mod=.86f/(float)Math.pow(Math.pow(Math.cos(a),4)+Math.pow(Math.sin(a),4),.25);
 float px=x+(float)Math.cos(a)*rad*mod,py=y+(float)Math.sin(a)*rad*mod;if(i==0)contour.moveTo(px,py);else contour.lineTo(px,py);}contour.close();
 materialFor(blend(0xff171c27,glowColor,.24f),x,y,rad,animated?4f*(float)Math.sin(t*.19):0);
 material.setShader(volume);material.setAlpha(glass?180:255);c.drawPath(contour,material);material.setShader(null);material.setAlpha(255);
 if(f>0||portrait!=null){int saved=c.save();c.clipPath(contour);float imageRadius=rad*(1+.12f*(1-f)*deformation/100f+.10f*f*artistMotion/100f);float artOpacity=.94f+.06f*f;image(c,oldPortrait,artOpacity,x,y,imageRadius);image(c,portrait,artOpacity*(oldPortrait==null?1:photoMix),x,y,imageRadius);if(f<1){paint.setColor(Color.BLACK);paint.setAlpha(Math.round(40*(1-f)));c.drawPath(contour,paint);paint.setAlpha(255);}shade.setShader(innerShade);shade.setAlpha(Math.round(180*f));c.drawPath(contour,shade);shade.setShader(null);shade.setAlpha(255);c.restoreToCount(saved);}
 if(!capture){float px=getResources().getDisplayMetrics().density;specular.setStyle(Paint.Style.STROKE);specular.setShader(bevel);specular.setStrokeWidth(Math.max(1,px*(glass?2.1f:1.55f)));specular.setAlpha(220);c.drawPath(contour,specular);specular.setShader(null);specular.setAlpha(255);specular.setStyle(Paint.Style.FILL);}
 if(f<1){float fade=1-f,rr=rad*.26f;paint.setColor(0xff11151f);paint.setAlpha(Math.round(180*fade));c.drawCircle(x,y,rr,paint);paint.setColor(Color.WHITE);paint.setAlpha(Math.round(255*fade));if(loading){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(2,r*.018f));paint.setStrokeCap(Paint.Cap.ROUND);c.drawArc(x-rr*.53f,y-rr*.53f,x+rr*.53f,y+rr*.53f,t*170,230,false,paint);paint.setStyle(Paint.Style.FILL);}else{triangle.reset();triangle.moveTo(x-rr*.22f,y-rr*.44f);triangle.lineTo(x+rr*.48f,y);triangle.lineTo(x-rr*.22f,y+rr*.44f);triangle.close();paint.setPathEffect(rounding);c.drawPath(triangle,paint);paint.setPathEffect(null);}}paint.setAlpha(255);
 if(f>.85f&&activity<.99f&&!loading){float rr=rad*.62f;paint.setColor(Color.WHITE);paint.setAlpha(Math.round(255*(1-activity)));triangle.reset();triangle.moveTo(x-rr*.28f,y-rr*.45f);triangle.lineTo(x+rr*.46f,y);triangle.lineTo(x-rr*.28f,y+rr*.45f);triangle.close();c.drawPath(triangle,paint);paint.setAlpha(255);}
 if(!capture&&animated&&!(getContext() instanceof MainActivity&&((MainActivity)getContext()).screenAnimating)&&isShown()&&getWindowVisibility()==VISIBLE&&(f<1||loading||activityMotion!=null||artistMotion>0||audioPlaying&&(musicReactive||glowEnabled||fireEnabled))){if(audioPlaying||activityMotion!=null||loading)postInvalidateOnAnimation();else postInvalidateDelayed(42); }}
 @Override protected void onDetachedFromWindow(){++morphGeneration;++photoGeneration;if(activityMotion!=null){activityMotion.cancel();activityMotion=null;}activity=audioPlaying?1:0;if(transition!=null){transition.cancel();transition=null;}if(photoTransition!=null){photoTransition.cancel();photoTransition=null;}oldPortrait=null;photoMix=1;beat.reset();lastSample=0;super.onDetachedFromWindow();}
}
