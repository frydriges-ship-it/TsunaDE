package com.tarjamp.music;
import android.graphics.*;
import android.graphics.drawable.Drawable;
/** An opaque atmospheric field cached as a compact texture. A palette transition
 * updates a few thousand pixels, not four full-screen blended GPU surfaces. */
final class AmbientGradient extends Drawable {
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Paint fieldPaint=new Paint(3);
    int base,dominant,secondary,alpha=255;
    Bitmap texture,source,sample,previousSource,previousSample;float mix=1;Canvas field;boolean dirty=true;
    AmbientGradient(int b,int d,int s){setColors(b,d,s);}
    void setColors(int b,int d,int s){if(base==b&&dominant==d&&secondary==s&&!dirty)return;base=b;dominant=d;secondary=s;dirty=true;invalidateSelf();}
    void setArtwork(Bitmap art){if(source==art)return;source=art;sample=art==null||art.isRecycled()?null:Bitmap.createScaledBitmap(art,10,10,true);dirty=true;invalidateSelf();}
    void setScene(Bitmap from,Bitmap to,float p){
        if(previousSource!=from){previousSource=from;previousSample=from==null||from.isRecycled()?null:Bitmap.createScaledBitmap(from,10,10,true);dirty=true;}
        setArtwork(to);p=Math.max(0,Math.min(1,p));if(mix!=p){mix=p;dirty=true;invalidateSelf();}
    }
    @Override protected void onBoundsChange(Rect b){dirty=true;}
    private int rgbAlpha(int c,int a){return(c&0xffffff)|(a<<24);}
    private void rebuild(){
        int bw=getBounds().width(),bh=getBounds().height();if(bw<=0||bh<=0)return;
        float ratio=144f/Math.max(bw,bh);int w=Math.max(24,Math.round(bw*ratio)),h=Math.max(24,Math.round(bh*ratio));
        if(texture==null||texture.getWidth()!=w||texture.getHeight()!=h){texture=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);field=new Canvas(texture);}
        int main=ArtworkPalette.relative(base)<.32&&ArtworkPalette.relative(dominant)<=.078?dominant:ArtworkPalette.surface(base,dominant),sub=ArtworkPalette.surface(base,ArtworkPalette.mix(dominant,secondary,.34f));
        field.drawColor(base);fieldPaint.setShader(null);Rect area=new Rect(0,0,w,h);
        if(previousSample!=null&&mix<1){fieldPaint.setAlpha(Math.round(38*(1-mix)));field.drawBitmap(previousSample,null,area,fieldPaint);}
        if(sample!=null){fieldPaint.setAlpha(Math.round(38*mix));field.drawBitmap(sample,null,area,fieldPaint);}fieldPaint.setAlpha(255);
        float extent=Math.max(w,h);
        Shader upper=new RadialGradient(w*.69f,-h*.08f,extent*.85f,new int[]{rgbAlpha(main,255),rgbAlpha(main,220),rgbAlpha(main,76),rgbAlpha(main,0)},new float[]{0,.32f,.70f,1},Shader.TileMode.CLAMP);
        Shader side=new RadialGradient(-w*.10f,h*.40f,extent*.68f,new int[]{rgbAlpha(sub,180),rgbAlpha(sub,72),rgbAlpha(sub,0)},new float[]{0,.46f,1},Shader.TileMode.CLAMP);
        Shader lower=new RadialGradient(w*.95f,h*.72f,extent*.57f,new int[]{rgbAlpha(sub,65),rgbAlpha(sub,18),rgbAlpha(sub,0)},new float[]{0,.58f,1},Shader.TileMode.CLAMP);
        Shader shade=new LinearGradient(0,0,w*.24f,h,new int[]{rgbAlpha(base,0),rgbAlpha(base,5),rgbAlpha(base,105),base},new float[]{0,.44f,.83f,1},Shader.TileMode.CLAMP);
        for(Shader shader:new Shader[]{upper,side,lower,shade}){fieldPaint.setShader(shader);field.drawRect(0,0,w,h,fieldPaint);}
        fieldPaint.setShader(null);dirty=false;
    }
    @Override public void draw(Canvas c){if(dirty)rebuild();if(texture==null)return;paint.setAlpha(alpha);c.drawBitmap(texture,null,getBounds(),paint);}
    @Override public void setAlpha(int a){if(alpha==a)return;alpha=a;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return alpha==255?PixelFormat.OPAQUE:PixelFormat.TRANSLUCENT;}
}
