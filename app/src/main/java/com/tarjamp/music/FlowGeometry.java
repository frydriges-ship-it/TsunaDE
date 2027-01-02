package com.tarjamp.music;

/** The projection and rubber surface are shared by art, rim and reflection. In
 * normalized card coordinates the mesh is warped before perspective projection. */
final class FlowGeometry {
    static final int GRID=10, N=(GRID+1)*(GRID+1);
    static float clamp(float v,float a,float b){return Math.max(a,Math.min(b,v));}
    static float smooth(float v){v=clamp(v,0,1);return v*v*(3-2*v);}
    static float position(float relative,float width){return Math.copySign(width*.515f*(1-(float)Math.exp(-Math.abs(relative)*.79f)),relative);}
    static float depth(float relative){return (float)Math.exp(-Math.abs(relative)*.68f);}
    static float side(float relative,float size){return size*(.53f+.47f*depth(relative));}
    static float centerY(float relative,float y,float size){return y-size*.055f*(1-depth(relative));}
    // Precomputed corner rounding leaves the interior texture virtually undistorted.
    private static final float[] X=new float[N],Y=new float[N],U=new float[N],V=new float[N],LENS=new float[N];
    static {int n=0;for(int j=0;j<=GRID;j++)for(int i=0;i<=GRID;i++){
        float u=2f*i/GRID-1,v=2f*j/GRID-1;
        float corner=.145f*smooth((Math.abs(u)-.65f)/.35f)*smooth((Math.abs(v)-.65f)/.35f);
        U[n]=u;V[n]=v;X[n]=u*(1-corner);Y[n]=v*(1-corner);LENS[n]=1-(u*u+v*v)*.5f;n++;
    }}
    static float floor(float relative,float cy,float size){return cy+size*(.5f-.16f*(1-depth(relative)));}
    static void mesh(float[] vertices,float relative,float cx,float cy,float areaWidth,float size,float strain,float bend){
        mesh(vertices,relative,cx,cy,areaWidth,size,strain,bend,.2f);
    }
    static void mesh(float[] vertices,float relative,float cx,float cy,float areaWidth,float size,float strain,float bend,float lens){
        float a=Math.abs(relative),front=(float)Math.exp(-a*1.35f),s=side(relative,size);
        float x0=cx+position(relative,areaWidth),base=floor(relative,cy,size);
        float angle=(float)Math.toRadians(Math.copySign(56*(1-Math.exp(-a*2.1)),relative));
        float cos=(float)Math.cos(angle),sin=(float)Math.sin(angle),half=s*.5f;
        float stretch=clamp(strain,-1,1)*front,lag=clamp(bend,-1,1)*front,fish=clamp(lens,0,1)*.075f*front;
        for(int i=0;i<N;i++){
            float u=U[i],v=V[i],k=1+fish*LENS[i];
            float x=X[i]*k*(1+.018f*Math.abs(stretch))+.014f*lag*(1-v*v)+.010f*stretch*v;
            float y=Y[i]*k*(1-.014f*Math.abs(stretch))+.008f*lag*u*v;
            float px=x*half,py=y*half;
            // The side closest to the centre is closer to the camera.
            float perspective=1/(1+px*sin/Math.max(1,size*1.65f));
            vertices[2*i]=x0+px*cos*perspective;
            vertices[2*i+1]=base+(py-half*(1+fish*.5f))*perspective;
        }
    }
    // Four corners of a rigid, softly elastic panel. The renderer rounds the
    // corners analytically so the silhouette is never a polygonal mesh.
    static void quad(float[] out,float relative,float cx,float cy,float areaWidth,float size,float strain,float bend,float lens){
        float a=Math.abs(relative),d=depth(relative),front=(float)Math.exp(-a*2);
        float s=size*(.43f+.57f*d),half=s*.5f;
        float yaw=(float)Math.toRadians(Math.copySign(48*(1-Math.exp(-a*1.6)),relative));
        float cos=(float)Math.cos(yaw),sin=(float)Math.sin(yaw);
        float x0=cx+position(relative,areaWidth),base=floor(relative,cy,size);
        float elastic=clamp(strain,-1,1)*front,lag=clamp(bend,-1,1)*front;
        float optical=clamp(lens,0,1)*.025f*front;
        for(int i=0;i<4;i++){float u=(i==0||i==3)?-1:1,v=i<2?-1:1;
            float x=half*(u*(1+optical+.018f*Math.abs(elastic))+.012f*v*lag);
            float y=half*v*(1+optical-.012f*Math.abs(elastic));
            float perspective=1/(1-x*sin/Math.max(1,size*1.7f));
            out[2*i]=x0+x*cos*perspective;
            out[2*i+1]=base+(y-half)*perspective;
        }
    }
    static float bottom(float[] v){float y=Float.NEGATIVE_INFINITY;for(int i=1;i<v.length;i+=2)y=Math.max(y,v[i]);return y;}
    static void reflection(float[] source,float[] dest,float cx,float floor,float scale){
        for(int i=0;i<source.length;i+=2){dest[i]=source[i];dest[i+1]=floor+(floor-source[i+1])*scale;}
    }
    /** Analytic underdamped spring, initial velocity in cards/s. */
    static float spring(float start,float end,float velocity,float t){
        double omega=13.42,damping=.62,b=omega*Math.sqrt(1-damping*damping),d=start-end;
        return (float)(end+Math.exp(-omega*damping*t)*(d*Math.cos(b*t)+(velocity+omega*damping*d)/b*Math.sin(b*t)));
    }
    static int target(float position,float velocity,int min,int max){
        float projected=position+clamp(velocity,-5,5)*.12f;
        if(Math.abs(projected)<.24f)return 0;
        int n=Math.round(projected);
        if(n==0&&Math.abs(projected)>=.29f)n=projected>0?1:-1;
        return Math.max(min,Math.min(max,n));
    }
}
