package com.tarjamp.music;

/** The projection and rubber surface are shared by art, rim and reflection. In
 * normalized card coordinates the mesh is warped before perspective projection. */
final class FlowGeometry {
    static final int GRID=18, N=(GRID+1)*(GRID+1);
    static float clamp(float v,float a,float b){return Math.max(a,Math.min(b,v));}
    static float smooth(float v){v=clamp(v,0,1);return v*v*(3-2*v);}
    static float position(float relative,float width){return Math.copySign(width*.515f*(1-(float)Math.exp(-Math.abs(relative)*.79f)),relative);}
    static float depth(float relative){return (float)Math.exp(-Math.abs(relative)*.68f);}
    static float side(float relative,float size){return size*(.53f+.47f*depth(relative));}
    static float centerY(float relative,float y,float size){return y-size*.055f*(1-depth(relative));}
    static void mesh(float[] vertices,float relative,float cx,float cy,float areaWidth,float size,float strain,float bend){
        float a=Math.abs(relative),front=(float)Math.exp(-a*1.35f),s=side(relative,size);
        float x0=cx+position(relative,areaWidth),y0=centerY(relative,cy,size);
        float angle=(float)Math.toRadians(Math.copySign(67*(1-Math.exp(-a*2.7)),relative));
        float cos=(float)Math.cos(angle),sin=(float)Math.sin(angle),half=s*.5f;
        float exponent=4.4f+1.6f*(1-front),shapeBulge=.035f*front;
        float stretch=clamp(strain,-1,1)*front,lag=clamp(bend,-1,1)*front;
        int n=0;
        for(int j=0;j<=GRID;j++){float v=2f*j/GRID-1;
            for(int i=0;i<=GRID;i++){float u=2f*i/GRID-1,m=Math.max(Math.abs(u),Math.abs(v));
                float radial=m==0?1:(float)Math.pow(Math.pow(Math.abs(u)/m,exponent)+Math.pow(Math.abs(v)/m,exponent),-1f/exponent);
                float x=u*radial*(1+shapeBulge*(1-v*v)),y=v*radial*(1+shapeBulge*(1-u*u));
                x=x*(1+.052f*Math.abs(stretch))+.045f*lag*(1-v*v)+.033f*stretch*v;
                y=y*(1-.038f*Math.abs(stretch))+.026f*lag*u*v;
                float px=x*half,py=y*half;
                float z=-px*sin;
                float perspective=1/(1+z/(Math.max(1,size)*1.95f));
                vertices[n++]=x0+px*cos*perspective;
                vertices[n++]=y0+py*perspective;
            }
        }
    }
    static float bottom(float[] v){float y=Float.NEGATIVE_INFINITY;for(int i=1;i<v.length;i+=2)y=Math.max(y,v[i]);return y;}
    static void reflection(float[] source,float[] dest,float cx,float floor,float scale){
        for(int i=0;i<source.length;i+=2){float d=Math.max(0,floor-source[i+1]);dest[i]=cx+(source[i]-cx)*(1+.15f*d/Math.max(1,floor));dest[i+1]=floor+d*scale;}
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
