package com.tarjamp.music;

import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.graphics.*;
import android.os.Build;
import android.text.TextUtils;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.util.*;

/** One responsive composition shared by the launcher and the editor. */
final class WidgetCard {
    private static final Map<Integer,CoverState> states=new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.concurrent.ExecutorService renderer=java.util.concurrent.Executors.newSingleThreadExecutor();
    private static final Map<Integer,Runnable> pending=new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.concurrent.atomic.AtomicBoolean draining=new java.util.concurrent.atomic.AtomicBoolean();
    private static final class CoverState {long id=Long.MIN_VALUE,changedAt;int side;Bitmap current,previous;}
    static final class Snapshot {
        final long id=MuseWidget.trackId; final Bitmap art=MuseWidget.displayArt(),portrait=MuseWidget.portrait;
        final String title=MuseWidget.title,artist=MuseWidget.artist,album=MuseWidget.album,quality=MuseWidget.quality;
        final boolean playing=MuseWidget.playing,favorite=MuseWidget.favorite;final int position=MuseWidget.position,duration=MuseWidget.duration;
        final float[] peaks=MuseWidget.widgetPeaks;
        final boolean resolved=MuseWidget.hdResolvedId==id;
    }
    static void enqueue(Context context,AppWidgetManager manager,int id,boolean square){
        Context c=context.getApplicationContext();Snapshot snap=new Snapshot();
        pending.put(id,()->{if(!enabled(c,id))return;try{manager.updateAppWidget(id,remote(c,manager,id,square,snap));}catch(RuntimeException e){android.util.Log.w("WidgetCard","Keeping previous widget frame",e);}});
        drain();
    }
    private static void drain(){if(!draining.compareAndSet(false,true))return;renderer.execute(()->{
        try{android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);while(!pending.isEmpty())for(int id:pending.keySet()){Runnable task=pending.remove(id);if(task!=null)task.run();}}
        finally{draining.set(false);if(!pending.isEmpty())drain();}
    });}
    static final int[] IDS={R.id.card_shuffle,R.id.card_previous,R.id.card_play,R.id.card_next,R.id.card_edit,R.id.card_heart,R.id.card_queue};
    static final String[] ICONS={"shuffle","prev","play","next","eq","heart","queue"};
    static final String[] ACTIONS={PlayerService.WIDGET_SHUFFLE,PlayerService.PREV,PlayerService.TOGGLE,PlayerService.NEXT};
    static final String[] LABELS={"Перемешать очередь заново","Предыдущий трек","Play / Pause","Следующий трек","Настроить виджет","Избранное","Очередь"};
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("widget-card",0);}
    static boolean enabled(Context c,int id){return prefs(c).getBoolean(id+":enabled",!WidgetStudio.configured(c,id));}
    static void useLegacy(Context c,int id){prefs(c).edit().putBoolean(id+":enabled",false).apply();}
    static void remove(Context c,int id){states.remove(id);pending.remove(id);SharedPreferences p=prefs(c);SharedPreferences.Editor e=p.edit();for(String k:p.getAll().keySet())if(k.startsWith(id+":"))e.remove(k);e.apply();}
    static int limit(int x,int a,int b){return Math.max(a,Math.min(b,x));}
    static final class Config {
        boolean accents=true,artist=true,cover=true,shuffle=true,progress=true,background=true,inherit=true,heart=true,quality=true,waveform=true,queue=true;
        int playShape=1,playRadius=22,avatarRadius=50;
        int radius=22,coverRadius=22,panelRadius=22,splitGap=4,gap=8,opacity=88,blur=75,text=100,play=100,buttons=100,avatar=100,controlRow=100,waveSize=100,information=100;boolean transitions=true;
        Config(Context c,int id){SharedPreferences p=prefs(c);String k=id+":";inherit=p.getBoolean(k+"inherit",true);heart=p.getBoolean(k+"heart",true);quality=p.getBoolean(k+"quality",true);waveform=p.getBoolean(k+"waveform",true);queue=p.getBoolean(k+"queue",true);playShape=limit(p.getInt(k+"playShape",1),0,3);playRadius=limit(p.getInt(k+"playRadius",22),0,42);avatarRadius=limit(p.getInt(k+"avatarRadius",50),0,50);accents=p.getBoolean(k+"accents",true);artist=p.getBoolean(k+"artist",true);cover=p.getBoolean(k+"cover",true);shuffle=p.getBoolean(k+"shuffle",true);progress=p.getBoolean(k+"progress",true);background=p.getBoolean(k+"background",true);radius=limit(p.getInt(k+"radius",22),0,40);coverRadius=limit(p.getInt(k+"coverRadius",radius),0,40);panelRadius=limit(p.getInt(k+"panelRadius",radius),0,40);splitGap=limit(p.getInt(k+"splitGap",4),0,16);gap=limit(p.getInt(k+"gap",8),2,18);opacity=limit(p.getInt(k+"opacity",88),35,100);blur=limit(p.getInt(k+"blur",75),0,100);text=limit(p.getInt(k+"text",100),60,150);play=limit(p.getInt(k+"play",100),55,140);buttons=limit(p.getInt(k+"buttons",100),60,140);avatar=limit(p.getInt(k+"avatar",100),60,140);controlRow=limit(p.getInt(k+"controlRow",100),75,135);waveSize=limit(p.getInt(k+"waveSize",100),50,140);information=limit(p.getInt(k+"information",100),65,150);transitions=p.getBoolean(k+"transitions",true);}
        void save(Context c,int id){String k=id+":";prefs(c).edit().putBoolean(k+"enabled",true).putBoolean(k+"inherit",inherit).putBoolean(k+"heart",heart).putBoolean(k+"quality",quality).putBoolean(k+"waveform",waveform).putBoolean(k+"queue",queue).putInt(k+"playShape",playShape).putInt(k+"playRadius",playRadius).putInt(k+"avatarRadius",avatarRadius).putBoolean(k+"accents",accents).putBoolean(k+"artist",artist).putBoolean(k+"cover",cover).putBoolean(k+"shuffle",shuffle).putBoolean(k+"progress",progress).putBoolean(k+"background",background).putInt(k+"radius",radius).putInt(k+"coverRadius",coverRadius).putInt(k+"panelRadius",panelRadius).putInt(k+"splitGap",splitGap).putInt(k+"gap",gap).putInt(k+"opacity",opacity).putInt(k+"blur",blur).putInt(k+"text",text).putInt(k+"play",play).putInt(k+"buttons",buttons).putInt(k+"avatar",avatar).putInt(k+"controlRow",controlRow).putInt(k+"waveSize",waveSize).putInt(k+"information",information).putBoolean(k+"transitions",transitions).apply();}
    }
    static final class Layout {
        final RectF cover=new RectF(),info=new RectF(),label=new RectF(),avatar=new RectF(),progress=new RectF(),times=new RectF(),quality=new RectF();
        final RectF[] touch={new RectF(),new RectF(),new RectF(),new RectF(),new RectF(),new RectF(),new RectF()};
        Layout(float w,float h,Config c){
            float g=Math.min(c.gap,Math.min(w,h)*.07f),l=g,t=g,r=w-g,b=h-g;
            float ww=r-l,hh=b-t;boolean tall=c.cover&&h>=132&&h>=w*.89f,wide=c.cover&&!tall&&ww>=176&&hh>=48;
            boolean rich=h>=240&&w>=180&&tall;
            if(tall){float gap=Math.min(c.splitGap,h*.05f);float preferred=Math.max(h-w-gap,h*(rich?.31f:.43f));float reserved=Math.max(rich?95:48,Math.min(h*.70f,preferred*c.information/100f));float side=Math.max(24,h-reserved-gap);cover.set(0,0,w,side);info.set(0,cover.bottom+gap,w,h);}
            else if(wide){float side=Math.min(h,w*.34f);cover.set(0,0,side,h);info.set(cover.right+Math.min(c.splitGap,w*.035f),0,w,h);}
            else info.set(0,0,w,h);
            float edit=Math.min(34,Math.min(ww*.36f,hh*.42f));
            if(!cover.isEmpty()){edit=Math.min(edit,cover.width()*.5f);touch[4].set(cover.right-edit,cover.top,cover.right,cover.top+edit);}
            else touch[4].set(info.right-edit,info.top,info.right,info.top+edit);
            float inset=Math.min(c.gap,info.width()*.07f);
            RectF body=new RectF(info);body.inset(inset,Math.min(3,info.height()*.025f));
            boolean labels=info.height()>=48&&info.width()>=100;
            float controls=Math.min((rich?58:42)*c.controlRow/100f,labels?Math.max(20,body.height()*.54f):body.height());
            float qualityH=rich&&c.quality&&body.height()>=120?13:0;
            if(qualityH>0)quality.set(body.left,body.bottom-qualityH,body.right,body.bottom);
            float rowBottom=body.bottom-qualityH,rowTop=Math.max(body.top,rowBottom-controls);
            float progressH=c.progress&&labels&&body.height()>=88?Math.min(body.height()*.32f,(rich?30:9)*c.waveSize/100f):0;
            float labelBottom=rowTop-progressH-3;
            if(cover.isEmpty()&&!labels)rowTop=Math.max(rowTop,touch[4].bottom);
            if(rowBottom-rowTop<12){rowTop=body.top;rowBottom=body.bottom;touch[4].setEmpty();}
            if(labels&&labelBottom>body.top+8){
                float labelRight=cover.isEmpty()?Math.min(body.right,touch[4].left-2):body.right;
                if(rich&&c.heart&&labelRight-body.left>=130){float hs=Math.min(38,(labelBottom-body.top));touch[5].set(labelRight-hs,body.top,labelRight,body.top+hs);labelRight-=hs+4;}
                label.set(body.left,body.top,Math.max(body.left,labelRight),labelBottom);
                if(c.artist&&label.width()>=104&&label.height()>=19){float size=Math.min((rich?48:32)*c.avatar/100f,Math.min(label.height()*.93f,label.width()*.32f));avatar.set(label.left,label.centerY()-size/2,label.left+size,label.centerY()+size/2);label.left=avatar.right+6;}
            }
            if(progressH>0){float yt=rowTop-progressH+1;boolean time=rich&&progressH>=24;progress.set(body.left,yt,body.right,time?rowTop-12:rowTop-2);if(time)times.set(body.left,rowTop-12,body.right,rowTop-1);}
            int[] visible=body.width()<92?new int[]{2}:body.width()<157||!c.shuffle?new int[]{1,2,3}:rich&&c.queue?new int[]{0,1,2,3,6}:new int[]{0,1,2,3};
            float cell=body.width()/visible.length;
            for(int i=0;i<visible.length;i++)touch[visible[i]].set(body.left+cell*i,rowTop,body.left+cell*(i+1),rowBottom);
        }
    }
    static int alpha(int c,int a){return(c&0xffffff)|(limit(a,0,255)<<24);}
    static void bitmap(Canvas cv,Bitmap b,RectF rect,float radius,Paint p,boolean crop){
        if(b==null||b.isRecycled()||rect.isEmpty())return;
        float scale=crop?Math.max(rect.width()/b.getWidth(),rect.height()/b.getHeight()):Math.min(rect.width()/b.getWidth(),rect.height()/b.getHeight());
        float w=b.getWidth()*scale,h=b.getHeight()*scale;RectF target=new RectF(rect.centerX()-w/2,rect.centerY()-h/2,rect.centerX()+w/2,rect.centerY()+h/2);
        Path path=new Path();path.addRoundRect(rect,radius,radius,Path.Direction.CW);int save=cv.save();cv.clipPath(path);cv.drawBitmap(b,null,target,p);cv.restoreToCount(save);
    }
    static ArtworkPalette palette(Bitmap art){if(art==null)return new ArtworkPalette(0xff171923,0xffeeeeee,true);Bitmap sample=Bitmap.createScaledBitmap(art,24,24,true);int[] px=new int[576];sample.getPixels(px,0,24,0,0,24,24);if(sample!=art)sample.recycle();return ArtworkPalette.from(px,0xff101219);}
    static void text(Canvas cv,Paint p,String value,RectF box,float baseline,float fs,int ink,Typeface font){if(box.width()<4)return;p.setColor(ink);p.setTextSize(fs);p.setTypeface(font);android.text.TextPaint measure=new android.text.TextPaint(p);String label=TextUtils.ellipsize(value,measure,box.width(),TextUtils.TruncateAt.END).toString();cv.drawText(label,box.left,baseline,p);}
    static void draw(Context c,Canvas cv,float w,float h,Config cfg,Layout layout,Bitmap art,Bitmap portrait){
        Snapshot snap=new Snapshot();drawCover(c,cv,layout.cover,cfg,art);drawInfo(c,cv,w,h,cfg,layout,art,portrait,snap);
    }
    static void drawCover(Context c,Canvas cv,RectF rect,Config cfg,Bitmap art){
        if(rect.isEmpty())return;Paint p=new Paint(3);p.setColor(0xff171923);cv.drawRoundRect(rect,cfg.coverRadius,cfg.coverRadius,p);
        if(art!=null)bitmap(cv,art,rect,cfg.coverRadius,p,true);else icon(cv,"album",0xffd5d9de,rect,Math.min(48,rect.width()*.35f),c.getSharedPreferences("design",0).getInt("iconPack",0));
    }
    static void drawInfo(Context c,Canvas cv,float w,float h,Config cfg,Layout layout,Bitmap art,Bitmap portrait,Snapshot snap){
        FontCatalog.init(c);SharedPreferences design=c.getSharedPreferences("design",0);int font=design.getInt("fontStyle",14),pack=design.getInt("iconPack",0),control=design.getBoolean("separateControlPack",false)?design.getInt("controlPack",pack):pack;
        ArtworkPalette pal=palette(art);int dominant=cfg.accents?pal.dominant:0xff171923,base=ArtworkPalette.surface(0xff0b0d12,dominant),accent=cfg.accents?ArtworkPalette.ensureContrast(pal.contrast,base,4.5):0xffe6e2dc;
        Paint p=new Paint(3);float radius=cfg.radius;RectF info=layout.info;
        int playerAccent=cfg.inherit&&!design.getBoolean("artButtonTint",true)?design.getInt("accent",0xffe6e2dc):accent;
        int titleInk=cfg.accents&&cfg.inherit&&design.getBoolean("artTextTint",false)?ArtworkPalette.ensureContrast(accent,base,4.5):ArtworkPalette.ensureContrast(design.getInt("skinText",0xfffafafa),base,4.5);
        if(!cfg.accents)playerAccent=0xffe6e2dc;
        Path panel=new Path();panel.addRoundRect(info,cfg.panelRadius,cfg.panelRadius,Path.Direction.CW);int frameSave=cv.save();cv.clipPath(panel);int save=cv.save();
        p.setColor(alpha(base,Math.min(255,cfg.opacity*220/100)));cv.drawRect(info,p);
        if(cfg.background&&art!=null){int sample=Math.max(3,28-cfg.blur/4);Bitmap tiny=Bitmap.createScaledBitmap(art,sample,sample,true);p.setAlpha(110);bitmap(cv,tiny,info,0,p,true);p.setAlpha(255);if(tiny!=art)tiny.recycle();}
        p.setShader(new LinearGradient(info.left,info.top,info.right,info.bottom,new int[]{alpha(base,Math.max(190,cfg.opacity*255/100)),alpha(ArtworkPalette.mix(base,0xff040506,.45f),Math.max(210,cfg.opacity*255/100))},null,Shader.TileMode.CLAMP));cv.drawRect(info,p);p.setShader(null);cv.restoreToCount(save);
        if(!layout.avatar.isEmpty()){float ar=layout.avatar.width()*(cfg.inherit?limit(design.getInt("avatarRadius",50),0,50):cfg.avatarRadius)/100f;p.setColor(ArtworkPalette.mix(base,accent,.13f));cv.drawRoundRect(layout.avatar,ar,ar,p);if(portrait!=null)bitmap(cv,portrait,layout.avatar,ar,p,true);else icon(cv,"artist",0xffeeeeee,layout.avatar,layout.avatar.width()*.63f,pack);}
        RectF label=layout.label;if(!label.isEmpty()){float fs=Math.min(17*cfg.text/100f,label.height()*.50f);float y=label.centerY()-fs*.16f; text(cv,p,snap.title,label,y,fs,titleInk,FontCatalog.face(font,650,false));text(cv,p,snap.artist+(snap.album.isEmpty()?"":" · "+snap.album),label,y+Math.min(fs*.95f,label.height()-fs),Math.min(Math.max(6,fs*.74f),Math.max(6,label.height()-fs)),0xffd5d9de,FontCatalog.face(font,400,false));}
        float fraction=snap.duration<=0?0:Math.min(1,snap.position/(float)snap.duration);
        if(!layout.progress.isEmpty()){
            RectF r=layout.progress;int waveInk=cfg.accents&&(!cfg.inherit||design.getBoolean("artWaveTint",true))?accent:0xffe6e2dc;
            float[] peaks=snap.peaks;boolean wave=cfg.waveform&&r.height()>10&&peaks!=null&&peaks.length>0;
            if(wave){int bars=Math.max(12,Math.min(100,Math.round(r.width()/3.5f)));float dx=r.width()/bars;for(int i=0;i<bars;i++){int first=i*peaks.length/bars,last=Math.min(peaks.length,Math.max(first+1,(i+1)*peaks.length/bars));float peak=0;for(int j=first;j<last;j++)peak=Math.max(peak,Math.abs(peaks[j]));float height=Math.max(2,Math.min(1,peak)*r.height()*.47f);float x=r.left+dx*(i+.5f);float cy=r.centerY();p.setColor(i/(float)bars<=fraction?waveInk:alpha(waveInk,88));cv.drawRoundRect(x-dx*.31f,cy-height,x+dx*.31f,cy+height,2,2,p);}}
            else{float cy=r.centerY();p.setColor(alpha(waveInk,75));cv.drawRoundRect(r.left,cy-2,r.right,cy+2,3,3,p);p.setColor(waveInk);cv.drawRoundRect(r.left,cy-2,r.left+r.width()*fraction,cy+2,3,3,p);}
            if(!layout.times.isEmpty()){p.setTypeface(FontCatalog.face(font,400,false));p.setTextSize(10);p.setColor(0xffd5d9de);cv.drawText(MuseWidget.clock(snap.position),layout.times.left,layout.times.bottom,p);String total=MuseWidget.clock(snap.duration);cv.drawText(total,layout.times.right-p.measureText(total),layout.times.bottom,p);}
        }
        if(!layout.quality.isEmpty()){p.setTextSize(10);p.setTypeface(FontCatalog.face(font,400,false));p.setColor(0xffc6c8ce);String q=TextUtils.ellipsize(snap.quality,new android.text.TextPaint(p),layout.quality.width(),TextUtils.TruncateAt.END).toString();cv.drawText(q,layout.quality.centerX()-p.measureText(q)/2,layout.quality.bottom-2,p);}
        for(int i=0;i<layout.touch.length;i++){RectF r=layout.touch[i];if(r.isEmpty()||i==4)continue;boolean main=i==2;float size=Math.min(r.width(),r.height())*(main?.70f:Math.min(.96f,.60f*cfg.buttons/100f));int plate=cfg.inherit?limit(design.getInt("playPlateStyle",1),0,3):cfg.playShape;int ink=playerAccent;
            if(main){size=Math.min(Math.min(r.width(),r.height())*.96f,size*cfg.play/100f);float half=size*.5f,round=Math.min(half,(cfg.inherit?limit(design.getInt("playPlateRadius",22),0,42):cfg.playRadius)*size/54f);RectF b=new RectF(r.centerX()-half,r.centerY()-half,r.centerX()+half,r.centerY()+half);
                if(plate==1||plate==3){p.setColor(plate==1?playerAccent:ArtworkPalette.mix(base,playerAccent,.16f));cv.drawRoundRect(b,round,round,p);ink=plate==1?ArtworkPalette.ink(playerAccent):playerAccent;}
                else if(plate==2){p.setColor(playerAccent);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.3f);cv.drawRoundRect(b,round,round,p);p.setStyle(Paint.Style.FILL);}
            }else if(i==4){p.setColor(0x94101219);cv.drawCircle(r.centerX(),r.centerY(),size*.61f,p);ink=Color.WHITE;}else if(i==5)ink=snap.favorite?accent:0xffd5d9de;
            else if(cfg.inherit&&(i==1||i==3)){int side=design.getInt("secondaryStyle",2);float half=size*.56f,round=Math.min(half,design.getInt("secondaryRadius",20)*size/44f);RectF b=new RectF(r.centerX()-half,r.centerY()-half,r.centerX()+half,r.centerY()+half);if(side==0){p.setColor(ArtworkPalette.mix(base,playerAccent,.13f));cv.drawRoundRect(b,round,round,p);}else if(side==1||side==3){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(alpha(playerAccent,120));cv.drawRoundRect(b,round,round,p);p.setStyle(Paint.Style.FILL);}}
            String icon=main&&snap.playing?"pause":i==5&&snap.favorite?"heartFill":ICONS[i];icon(cv,icon,ink,r,size*(main?.68f:.78f),i>=4?pack:control);
        }
        cv.restoreToCount(frameSave);
    }
    static void icon(Canvas cv,String id,int ink,RectF box,float sz,int pack){if(sz<2)return;int n=Math.max(2,Math.round(sz));PlayerIcon icon=new PlayerIcon(id,ink,n,pack);int x=Math.round(box.centerX()-n/2f),y=Math.round(box.centerY()-n/2f);icon.setBounds(x,y,x+n,y+n);icon.draw(cv);}
    static Bitmap coverLayer(Context c,Config cfg,RectF r,Bitmap art,float scale){
        Bitmap b=Bitmap.createBitmap(Math.max(1,Math.round(r.width()*scale)),Math.max(1,Math.round(r.height()*scale)),Bitmap.Config.ARGB_8888);
        Canvas cv=new Canvas(b);cv.scale(scale,scale);drawCover(c,cv,new RectF(0,0,r.width(),r.height()),cfg,art);return b;
    }
    static void place(RemoteViews v,int id,RectF r){
        v.setViewVisibility(id,r.isEmpty()?View.GONE:View.VISIBLE);
        if(r.isEmpty())return;v.setViewLayoutWidth(id,r.width(),TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutHeight(id,r.height(),TypedValue.COMPLEX_UNIT_DIP);
        v.setViewLayoutMargin(id,RemoteViews.MARGIN_LEFT,r.left,TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutMargin(id,RemoteViews.MARGIN_TOP,r.top,TypedValue.COMPLEX_UNIT_DIP);
    }
    static RemoteViews remote(Context c,AppWidgetManager manager,int id,boolean square,Snapshot snap){
        ArrayList<SizeF> sizes=WidgetStudio.sizes(manager,id,square);Config cfg=new Config(c,id);
        CoverState state=states.computeIfAbsent(id,k->new CoverState());long now=android.os.SystemClock.uptimeMillis();
        boolean changed=false;
        if(snap.art!=null||snap.resolved||snap.id<0){
            if(state.id!=snap.id){changed=cfg.transitions&&state.current!=null&&snap.art!=null;state.previous=changed?state.current:null;state.current=snap.art;state.id=snap.id;if(changed){state.side=1-state.side;state.changedAt=now;}}
            else if(snap.art!=null)state.current=snap.art;
        }
        boolean inFlight=cfg.transitions&&state.previous!=null&&now-state.changedAt<260;
        if(!inFlight)state.previous=null;
        if(changed){new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{if(states.get(id)==state)enqueue(c,manager,id,square);},280);}
        Bitmap current=state.current,prior=inFlight?state.previous:current;
        Map<SizeF,RemoteViews> result=new LinkedHashMap<>();
        android.util.DisplayMetrics dm=c.getResources().getDisplayMetrics();double area=0;
        for(SizeF size:sizes){float w=Math.max(40,Math.min(900,size.getWidth())),h=Math.max(40,Math.min(900,size.getHeight()));Layout l=new Layout(w,h,cfg);area+=l.info.width()*l.info.height()+(inFlight?2:1)*l.cover.width()*l.cover.height();}
        float budgetScale=(float)Math.sqrt(Math.max(100000,dm.widthPixels*(double)dm.heightPixels*1.28)/Math.max(1,area));
        for(SizeF size:sizes){float w=Math.max(40,Math.min(900,size.getWidth())),h=Math.max(40,Math.min(900,size.getHeight()));float scale=Math.min(Math.min(dm.density,budgetScale),1800/Math.max(w,h));Layout layout=new Layout(w,h,cfg);
            Bitmap info=Bitmap.createBitmap(Math.max(1,Math.round(layout.info.width()*scale)),Math.max(1,Math.round(layout.info.height()*scale)),Bitmap.Config.ARGB_8888);Canvas cv=new Canvas(info);cv.scale(scale,scale);cv.translate(-layout.info.left,-layout.info.top);drawInfo(c,cv,w,h,cfg,layout,current,snap.portrait,snap);
            RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.muse_widget_card);
            place(v,R.id.card_info,layout.info);v.setImageViewBitmap(R.id.card_info,info);place(v,R.id.card_image,layout.cover);
            if(!layout.cover.isEmpty()){Bitmap fresh=coverLayer(c,cfg,layout.cover,current,scale),old=prior==current?fresh:coverLayer(c,cfg,layout.cover,prior,scale);
                v.setImageViewBitmap(R.id.card_image_a,state.side==0?fresh:old);v.setImageViewBitmap(R.id.card_image_b,state.side==1?fresh:old);
                if(changed)v.setDisplayedChild(R.id.card_image,state.side);
            }
            v.setContentDescription(R.id.card_image,snap.title+" · "+snap.artist);v.setContentDescription(R.id.card_info,snap.title+" · "+snap.artist);
            Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("notificationPage","player");PendingIntent openPi=PendingIntent.getActivity(c,203,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);v.setOnClickPendingIntent(R.id.card_image,openPi);v.setOnClickPendingIntent(R.id.card_info,openPi);
            for(int i=0;i<IDS.length;i++){int button=IDS[i];RectF r=layout.touch[i];v.setViewVisibility(button,r.isEmpty()?View.GONE:View.VISIBLE);if(r.isEmpty())continue;v.setViewLayoutWidth(button,r.width(),TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutHeight(button,r.height(),TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutMargin(button,RemoteViews.MARGIN_LEFT,r.left,TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutMargin(button,RemoteViews.MARGIN_TOP,r.top,TypedValue.COMPLEX_UNIT_DIP);v.setContentDescription(button,LABELS[i]);PendingIntent pi=i==4?PendingIntent.getActivity(c,30000+id,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("widgetEditId",id),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT):i==5?MuseWidget.control(c,PlayerService.FAVORITE,405):i==6?PendingIntent.getActivity(c,406,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("notificationPage","queue"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT):MuseWidget.control(c,ACTIONS[i],400+i);v.setOnClickPendingIntent(button,pi);}
            result.put(size,v);
        }return result.size()==1?result.values().iterator().next():new RemoteViews(result);
    }
    static void fromIntent(MainActivity h,int id){if(Build.VERSION.SDK_INT<31)return;AppWidgetManager manager=AppWidgetManager.getInstance(h);for(Class<?> type:new Class<?>[]{MuseWidget.Square.class,MuseWidget.Wide.class})for(int widget:manager.getAppWidgetIds(new ComponentName(h,type)))if(widget==id){edit(h,manager,id,type==MuseWidget.Square.class);return;}}
    static void edit(MainActivity h,AppWidgetManager manager,int id,boolean square){
        Config cfg=new Config(h,id);Dialog d=new Dialog(h);LinearLayout root=h.vertical();root.setPadding(h.dp(16),h.dp(12),h.dp(16),h.dp(12));root.setBackgroundColor(h.skin.sceneBase);
        h.add(root,h.text("Виджет Tsuna",23,h.fg));h.gap(root,10);SizeF actual=WidgetStudio.sizes(manager,id,square).get(0);
        View preview=new View(h){@Override protected void onDraw(Canvas canvas){float w=Math.max(40,actual.getWidth()),height=Math.max(40,actual.getHeight()),scale=Math.min(getWidth()/w,getHeight()/height);int save=canvas.save();canvas.translate((getWidth()-scale*w)/2,(getHeight()-scale*height)/2);canvas.scale(scale,scale);WidgetCard.draw(h,canvas,w,height,cfg,new Layout(w,height,cfg),MuseWidget.displayArt(),MuseWidget.portrait);canvas.restoreToCount(save);}};
        root.addView(preview,new LinearLayout.LayoutParams(-1,Math.min(h.dp(232),Math.round(h.getResources().getDisplayMetrics().heightPixels*.30f))));h.gap(root,10);
        ScrollView scroll=new ScrollView(h);LinearLayout settings=h.vertical();scroll.addView(settings);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        toggle(h,settings,"Стиль основного плеера (иконки, формы и цвета)",cfg.inherit,v->{cfg.inherit=v;preview.invalidate();});toggle(h,settings,"Избранное",cfg.heart,v->{cfg.heart=v;preview.invalidate();});toggle(h,settings,"Очередь",cfg.queue,v->{cfg.queue=v;preview.invalidate();});toggle(h,settings,"Формат и качество",cfg.quality,v->{cfg.quality=v;preview.invalidate();});toggle(h,settings,"Реальная волна вместо линии",cfg.waveform,v->{cfg.waveform=v;preview.invalidate();});
        toggle(h,settings,"Акцентные цвета",cfg.accents,v->{cfg.accents=v;preview.invalidate();});toggle(h,settings,"Размытая обложка под информацией",cfg.background,v->{cfg.background=v;preview.invalidate();});toggle(h,settings,"Обложка",cfg.cover,v->{cfg.cover=v;preview.invalidate();});toggle(h,settings,"Фото артиста",cfg.artist,v->{cfg.artist=v;preview.invalidate();});toggle(h,settings,"Перемешивание",cfg.shuffle,v->{cfg.shuffle=v;preview.invalidate();});toggle(h,settings,"Прогресс",cfg.progress,v->{cfg.progress=v;preview.invalidate();});
        slider(h,settings,"Скругление обложки",0,40,cfg.coverRadius,v->{cfg.coverRadius=v;preview.invalidate();});slider(h,settings,"Скругление информации",0,40,cfg.panelRadius,v->{cfg.panelRadius=v;preview.invalidate();});slider(h,settings,"Зазор между блоками",0,16,cfg.splitGap,v->{cfg.splitGap=v;preview.invalidate();});slider(h,settings,"Отступы",2,18,cfg.gap,v->{cfg.gap=v;preview.invalidate();});slider(h,settings,"Плотность подложки",35,100,cfg.opacity,v->{cfg.opacity=v;preview.invalidate();});slider(h,settings,"Рассеивание",0,100,cfg.blur,v->{cfg.blur=v;preview.invalidate();});slider(h,settings,"Размер текста",60,150,cfg.text,v->{cfg.text=v;preview.invalidate();});slider(h,settings,"Размер Play",55,140,cfg.play,v->{cfg.play=v;preview.invalidate();});
        slider(h,settings,"Форма Play (если свой стиль)",0,3,cfg.playShape,v->{cfg.playShape=v;preview.invalidate();});slider(h,settings,"Углы Play (если свой стиль)",0,42,cfg.playRadius,v->{cfg.playRadius=v;preview.invalidate();});slider(h,settings,"Скругление фото (если свой стиль)",0,50,cfg.avatarRadius,v->{cfg.avatarRadius=v;preview.invalidate();});
        toggle(h,settings,"Анимация смены трека",cfg.transitions,v->{cfg.transitions=v;preview.invalidate();});
        slider(h,settings,"Размер боковых кнопок",60,140,cfg.buttons,v->{cfg.buttons=v;preview.invalidate();});
        slider(h,settings,"Размер фото артиста",60,140,cfg.avatar,v->{cfg.avatar=v;preview.invalidate();});
        slider(h,settings,"Высота управления",75,135,cfg.controlRow,v->{cfg.controlRow=v;preview.invalidate();});
        slider(h,settings,"Высота прогресса",50,140,cfg.waveSize,v->{cfg.waveSize=v;preview.invalidate();});
        slider(h,settings,"Высота блока информации",65,150,cfg.information,v->{cfg.information=v;preview.invalidate();});
        h.add(settings,h.button("Свободный конструктор",()->{d.dismiss();new WidgetStudio.Editor(h,manager,id,square).show();}));h.gap(root,8);
        LinearLayout row=h.horizontal();h.weighted(row,h.button("Отмена",d::dismiss));h.gap(row,10);TextView save=h.button("Применить",()->{cfg.save(h,id);MuseWidget.render(h,manager,id,square);d.dismiss();});save.setBackground(h.shape(h.skin.sceneAccent,16));save.setTextColor(ArtworkPalette.ink(h.skin.sceneAccent));h.weighted(row,save);h.add(root,row);d.setContentView(root);d.show();if(d.getWindow()!=null){d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(h.skin.sceneBase));d.getWindow().setLayout(-1,-1);}
    }
    interface Bool{void set(boolean v);}interface IntValue{void set(int v);}
    static void toggle(MainActivity h,LinearLayout target,String label,boolean checked,Bool listener){Switch s=h.museSwitch();s.setText(label);s.setTextColor(h.fg);s.setMinHeight(h.dp(46));s.setChecked(checked);s.setOnCheckedChangeListener((b,v)->listener.set(v));h.add(target,s);}
    static void slider(MainActivity h,LinearLayout target,String name,int min,int max,int value,IntValue listener){TextView label=h.text(name+" · "+value,14,h.fg);h.add(target,label);SeekBar bar=new SeekBar(h);bar.setMax(max-min);bar.setProgress(value-min);bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int n,boolean user){if(user){label.setText(name+" · "+(n+min));listener.set(n+min);}}});h.add(target,bar);}
}
