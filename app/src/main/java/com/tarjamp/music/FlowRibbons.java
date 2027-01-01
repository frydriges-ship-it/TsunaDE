package com.tarjamp.music;

import android.graphics.*;
import android.os.Build;

/** Procedural translucent folded light sheets. API 33+ uses Skia's AGSL GPU
 * pipeline; older devices use the same curving silhouettes and layered light. */
final class FlowRibbons {
    private static final String AGSL=
      "uniform float2 resolution; uniform float time; uniform float3 dark; uniform float3 a; uniform float3 b; uniform float4 scene; uniform float3 audio; uniform float quality; uniform float intensity;\n"+
      "float tsunaHash(float n){return fract(sin(n*127.1+31.7)*43758.5453);}\n"+
      "float tsunaNoise(float x){float i=floor(x),f=fract(x); f=f*f*(3.0-2.0*f);return mix(tsunaHash(i),tsunaHash(i+1.0),f);}\n"+
      "float fold(float x,float phase,float speed){float q=x*3.0+time*speed*(1.0+audio.y*.35);return (tsunaNoise(q+phase)-.5)*.70+(tsunaNoise(q*1.91-phase*.7)-.5)*.30;}\n"+
      "float3 sheet(float2 p,float middle,float phase,float amp,float wide,float speed,float revers,float presence){\n"+
      " float x=p.x;float z=fold(x,phase,speed);float arc=sin((x*1.45+phase*.18+time*speed*.38)*6.283);\n"+
      " float center=middle+amp*(arc*.70+z*.75)+audio.x*.016*arc;\n"+
      " float cu=fold(x+.021,phase,speed)-fold(x-.021,phase,speed);\n"+
      " float width=wide*(.60+.56*tsunaNoise(x*4.5+phase+time*.078))*(.88+.20*cos(x*8.0+phase));\n"+
      " float top=center-width*(.61+.26*sin(x*5.0+phase));float bottom=center+width;\n"+
      " float y=p.y;float u=(y-top)/max(.001,bottom-top);float inside=smoothstep(-.02,.08,u)*(1.0-smoothstep(.88,1.02,u));\n"+
      " float crest=top+(bottom-top)*(.79-.21*sin(x*7.0+phase+time*.16));\n"+
      " float dt=abs(y-top),db=abs(y-bottom),dc=abs(y-crest);float edge=min(dt,db);\n"+
      " float slope=abs(cu)*7.0;float light=.65+.35*cos(x*5.3+phase+time*.12);\n"+
      " float3 tint=mix(a,b,clamp(.5+.5*sin(x*5.5+phase+revers),0.0,1.0));\n"+
      " float3 rim=mix(tint,float3(1.0,.90,.96),.55);\n"+
      " float volumetric=inside*(.025+.17*pow(clamp(1.0-abs(2.0*u-1.0),0.0,1.0),.55))*(.7+light*.4);\n"+
      " float glow=exp(-edge/(.024+.007*audio.x))*.14+exp(-edge/.008)*.28;\n"+
      " float ridge=exp(-dc/.011)*inside*(.04+.08*light);\n"+
      " float core=exp(-min(db+(revers > 0.0 ? 0.0 : 0.003),dt+(revers > 0.0 ? 0.003 : 0.0))/(.0018+.0012*audio.z))*(.45+.30*light);\n"+
      " return presence*(tint*(volumetric+glow+ridge)+rim*core*(.7+.3*clamp(slope,0.0,1.0)));}\n"+
      "half4 main(float2 frag){float2 p=frag/resolution;float2 d=(p-scene.xy)*float2(resolution.x/resolution.y,1.0);\n"+
      " float g=exp(-dot(d,d)*19.0);float3 col=dark+mix(a,b,smoothstep(.18,.85,p.x))*g*(.10+.06*audio.x);\n"+
      " float upper=scene.y-.025;float lower=scene.w;\n"+
      " col+=sheet(p,upper-.034,3.8,.062,.047,.085,1.0,.44);\n"+
      " col+=sheet(p,upper+.015,0.4,.048,.035,-.068,-1.0,.55);\n"+
      " if(quality>.6)col+=sheet(p,lower-.014,5.1,.105,.055,.049,1.0,.42);\n"+
      " col+=sheet(p,lower,1.1,.098,.052,-.057,1.0,.76);\n"+
      " col+=sheet(p,lower+.024,3.7,.079,.047,.063,-1.0,.58);\n"+
      " float vignette=1.0-.33*pow(abs(p.x-.5)*2.0,1.7)-.12*abs(p.y-.48);\n"+
      " return half4(half3(clamp((dark+(col-dark)*intensity)*vignette,0.0,1.0)),1.0);}";
    interface Renderer {void draw(Canvas c,int w,int h,float time,FlowColors palette,float cx,float cy,float lower,float bass,float mid,float treble,float quality,float intensity);}
    private Renderer gpu;private final Renderer fallback=new Fallback();private boolean tried;
    void draw(Canvas c,int w,int h,float time,FlowColors palette,float cx,float cy,float lower,float bass,float mid,float treble,float quality,float intensity){
        if(!tried&&Build.VERSION.SDK_INT>=33&&c.isHardwareAccelerated()){tried=true;try{gpu=new Gpu();android.util.Log.i("TsunaFlow","ribbons=AGSL");}catch(RuntimeException e){android.util.Log.w("TsunaFlow","AGSL unavailable, using native ribbons",e);}}
        if(gpu!=null&&c.isHardwareAccelerated()){try{gpu.draw(c,w,h,time,palette,cx,cy,lower,bass,mid,treble,quality,intensity);return;}catch(RuntimeException e){gpu=null;android.util.Log.w("TsunaFlow","Shader draw failed; native fallback",e);}}
        fallback.draw(c,w,h,time,palette,cx,cy,lower,bass,mid,treble,quality,intensity);
    }
    @android.annotation.TargetApi(33)
    private static final class Gpu implements Renderer {
        final RuntimeShader shader=new RuntimeShader(AGSL);final Paint p=new Paint(3);
        Gpu(){p.setShader(shader);}
        void color(String key,int v){shader.setFloatUniform(key,Color.red(v)/255f,Color.green(v)/255f,Color.blue(v)/255f);}
        public void draw(Canvas c,int w,int h,float t,FlowColors palette,float cx,float cy,float lower,float bass,float mid,float treble,float quality,float intensity){
            shader.setFloatUniform("resolution",(float)w,(float)h);shader.setFloatUniform("time",t);color("dark",palette.dark);color("a",palette.cool);color("b",palette.warm);
            shader.setFloatUniform("scene",cx,cy,0f,lower);shader.setFloatUniform("audio",bass,mid,treble);shader.setFloatUniform("quality",quality);shader.setFloatUniform("intensity",intensity);c.drawRect(0,0,w,h,p);
        }
    }
    private static final class Fallback implements Renderer {
        final Paint p=new Paint(3);final Path sheet=new Path(),rim=new Path();final Matrix matrix=new Matrix();final float[] upper=new float[41],lowerEdge=new float[41]; int ca,cb;LinearGradient gradient;
        private int alpha(int c,int a){return (c&0xffffff)|(a<<24);}
        public void draw(Canvas c,int w,int h,float t,FlowColors palette,float cx,float cy,float lower,float bass,float mid,float high,float quality,float intensity){
            c.drawColor(palette.dark);if(gradient==null||ca!=palette.cool||cb!=palette.warm){ca=palette.cool;cb=palette.warm;gradient=new LinearGradient(0,0,1,0,new int[]{ca,cb,ca},new float[]{0,.55f,1},Shader.TileMode.CLAMP);}
            matrix.setScale(w,1);gradient.setLocalMatrix(matrix);
            for(int k=0;k<4;k++){float phase=k*2.4f,center=(k<2?cy+(k-.5f)*.033f:lower+(k-2.5f)*.036f)*h,amp=h*(k<2?.047f:.093f),width=h*(k<2?.036f:.054f);
                sheet.reset();rim.reset();
                for(int i=0;i<=40;i++){float x=i/40f;float y=center+amp*(float)(.76*Math.sin(x*8.6+phase+t*.38)+.24*Math.sin(x*18+phase*.8-t*.22));float fold=width*(.69f+.31f*(float)Math.sin(x*6.4+phase+t*.18));upper[i]=y-fold*.75f;lowerEdge[i]=y+fold;if(i==0){sheet.moveTo(0,upper[i]);rim.moveTo(0,lowerEdge[i]);}else{sheet.lineTo(x*w,upper[i]);rim.lineTo(x*w,lowerEdge[i]);}}
                for(int i=40;i>=0;i--)sheet.lineTo(w*i/40f,lowerEdge[i]);sheet.close();p.setShader(gradient);p.setStyle(Paint.Style.FILL);p.setAlpha(Math.min(255,(int)((k<2?39:57)*intensity)));c.drawPath(sheet,p);
                p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);for(int j=5;j>=1;j--){p.setStrokeWidth(Math.max(1,w*.0033f*j*j));p.setAlpha(Math.min(255,(int)((j==1?190:Math.max(7,28-j*4))*intensity)));c.drawPath(rim,p);}p.setStyle(Paint.Style.FILL);p.setAlpha(255);p.setShader(null);
            }
        }
    }
}
