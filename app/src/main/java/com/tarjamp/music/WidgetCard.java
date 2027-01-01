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
    static final int[] IDS={R.id.card_shuffle,R.id.card_previous,R.id.card_play,R.id.card_next,R.id.card_edit};
    static final String[] ICONS={"shuffle","prev","play","next","eq"};
    static final String[] ACTIONS={PlayerService.WIDGET_SHUFFLE,PlayerService.PREV,PlayerService.TOGGLE,PlayerService.NEXT};
    static final String[] LABELS={"Перемешать очередь заново","Предыдущий трек","Play / Pause","Следующий трек","Настроить виджет"};
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("widget-card",0);}
    static boolean enabled(Context c,int id){return prefs(c).getBoolean(id+":enabled",!WidgetStudio.configured(c,id));}
    static void useLegacy(Context c,int id){prefs(c).edit().putBoolean(id+":enabled",false).apply();}
    static void remove(Context c,int id){SharedPreferences p=prefs(c);SharedPreferences.Editor e=p.edit();for(String k:p.getAll().keySet())if(k.startsWith(id+":"))e.remove(k);e.apply();}
    static int limit(int x,int a,int b){return Math.max(a,Math.min(b,x));}
    static final class Config {
        boolean accents=true,artist=true,cover=true,shuffle=true,progress=true,background=true;
        int radius=22,gap=8,opacity=88,blur=75,text=100,play=100;
        Config(Context c,int id){SharedPreferences p=prefs(c);String k=id+":";accents=p.getBoolean(k+"accents",true);artist=p.getBoolean(k+"artist",true);cover=p.getBoolean(k+"cover",true);shuffle=p.getBoolean(k+"shuffle",true);progress=p.getBoolean(k+"progress",true);background=p.getBoolean(k+"background",true);radius=limit(p.getInt(k+"radius",22),0,40);gap=limit(p.getInt(k+"gap",8),2,18);opacity=limit(p.getInt(k+"opacity",88),35,100);blur=limit(p.getInt(k+"blur",75),0,100);text=limit(p.getInt(k+"text",100),80,130);play=limit(p.getInt(k+"play",100),75,120);}
        void save(Context c,int id){String k=id+":";prefs(c).edit().putBoolean(k+"enabled",true).putBoolean(k+"accents",accents).putBoolean(k+"artist",artist).putBoolean(k+"cover",cover).putBoolean(k+"shuffle",shuffle).putBoolean(k+"progress",progress).putBoolean(k+"background",background).putInt(k+"radius",radius).putInt(k+"gap",gap).putInt(k+"opacity",opacity).putInt(k+"blur",blur).putInt(k+"text",text).putInt(k+"play",play).apply();}
    }
    static final class Layout {
        final RectF cover=new RectF(),info=new RectF(),label=new RectF(),avatar=new RectF(),progress=new RectF();
        final RectF[] touch={new RectF(),new RectF(),new RectF(),new RectF(),new RectF()};
        Layout(float w,float h,Config c){
            float g=Math.min(c.gap,Math.min(w,h)*.07f),l=g,t=g,r=w-g,b=h-g;
            float ww=r-l,hh=b-t;boolean tall=c.cover&&h>=132&&h>=w*.89f,wide=c.cover&&!tall&&ww>=176&&hh>=48;
            if(tall){float reserved=hh>=200?100:Math.max(63,hh*.52f);float coverSize=Math.max(24,Math.min(ww,hh-reserved-g));cover.set((w-coverSize)/2,t,(w+coverSize)/2,t+coverSize);info.set(l,cover.bottom+g,r,b);}
            else if(wide){float side=Math.min(hh,ww*.33f);cover.set(l,t,l+side,t+side);info.set(cover.right+g,t,r,b);}
            else info.set(l,t,r,b);
            float edit=Math.min(36,Math.min(ww*.36f,hh*.42f));
            if(!cover.isEmpty()){edit=Math.min(edit,cover.width()*.5f);touch[4].set(cover.right-edit,cover.top,cover.right,cover.top+edit);}
            else touch[4].set(info.right-edit,info.top,info.right,info.top+edit);
            float inset=Math.min(10,info.width()*.055f);
            RectF body=new RectF(info);body.inset(inset,Math.min(inset,info.height()*.07f));
            boolean labels=info.height()>=48&&info.width()>=100;
            float controls=Math.min(48,labels?Math.max(20,body.height()*.46f):body.height());
            float progressH=c.progress&&labels&&body.height()>=88?10:0;
            float rowBottom=body.bottom-progressH,rowTop=Math.max(body.top,rowBottom-controls);
            if(cover.isEmpty()&&!labels)rowTop=Math.max(rowTop,touch[4].bottom);
            if(rowBottom-rowTop<12){rowTop=body.top;rowBottom=body.bottom;touch[4].setEmpty();}
            if(labels){float labelRight=(cover.isEmpty()?Math.min(body.right,touch[4].left-2):body.right);label.set(body.left,body.top,Math.max(body.left,labelRight),rowTop-2);
                if(c.artist&&label.width()>=104&&label.height()>=19){float size=Math.min(34,label.height()*.93f);avatar.set(label.left,label.centerY()-size/2,label.left+size,label.centerY()+size/2);label.left=avatar.right+6;}
            }
            if(progressH>0)progress.set(body.left,body.bottom-5,body.right,body.bottom-2);
            int[] visible=body.width()<92?new int[]{2}:body.width()<157||!c.shuffle?new int[]{1,2,3}:new int[]{0,1,2,3};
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
        FontCatalog.init(c);SharedPreferences design=c.getSharedPreferences("design",0);int font=design.getInt("fontStyle",14),pack=design.getInt("iconPack",0),control=design.getBoolean("separateControlPack",false)?design.getInt("controlPack",pack):pack;
        ArtworkPalette pal=palette(art);int dominant=cfg.accents?pal.dominant:0xff171923,base=ArtworkPalette.surface(0xff0b0d12,dominant),accent=cfg.accents?ArtworkPalette.ensureContrast(pal.contrast,base,4.5):0xffe6e2dc;
        Paint p=new Paint(3);float radius=cfg.radius;RectF info=layout.info;
        if(!layout.cover.isEmpty()){p.setColor(base);cv.drawRoundRect(layout.cover,radius,radius,p);if(art!=null)bitmap(cv,art,layout.cover,radius,p,false);else icon(cv,"album",accent,layout.cover,Math.min(50,layout.cover.width()*.4f),pack);}
        Path panel=new Path();panel.addRoundRect(info,radius,radius,Path.Direction.CW);int save=cv.save();cv.clipPath(panel);
        p.setColor(alpha(base,cfg.opacity*255/100));cv.drawRect(info,p);
        if(cfg.background&&art!=null){int sample=Math.max(3,28-cfg.blur/4);Bitmap tiny=Bitmap.createScaledBitmap(art,sample,sample,true);p.setAlpha(110);bitmap(cv,tiny,info,0,p,true);p.setAlpha(255);if(tiny!=art)tiny.recycle();}
        p.setShader(new LinearGradient(info.left,info.top,info.right,info.bottom,new int[]{alpha(base,Math.max(190,cfg.opacity*255/100)),alpha(ArtworkPalette.mix(base,0xff040506,.45f),Math.max(210,cfg.opacity*255/100))},null,Shader.TileMode.CLAMP));cv.drawRect(info,p);p.setShader(null);cv.restoreToCount(save);
        if(!layout.avatar.isEmpty()){p.setColor(ArtworkPalette.mix(base,accent,.13f));cv.drawOval(layout.avatar,p);if(portrait!=null)bitmap(cv,portrait,layout.avatar,layout.avatar.width()/2,p,true);else icon(cv,"artist",0xffeeeeee,layout.avatar,layout.avatar.width()*.63f,pack);}
        RectF label=layout.label;if(!label.isEmpty()){float fs=Math.min(20*cfg.text/100f,label.height()*.47f);float y=label.top+fs; text(cv,p,MuseWidget.title,label,y,fs,0xfffafafa,FontCatalog.face(font,650,false));text(cv,p,MuseWidget.artist,label,y+Math.min(fs*.95f,label.height()-fs),Math.min(Math.max(6,fs*.74f),Math.max(6,label.height()-fs)),0xffd5d9de,FontCatalog.face(font,400,false));}
        if(!layout.progress.isEmpty()){p.setColor(alpha(accent,75));cv.drawRoundRect(layout.progress,3,3,p);RectF filled=new RectF(layout.progress);filled.right=filled.left+filled.width()*(MuseWidget.duration<=0?0:Math.min(1,MuseWidget.position/(float)MuseWidget.duration));p.setColor(accent);cv.drawRoundRect(filled,3,3,p);}
        for(int i=0;i<layout.touch.length;i++){RectF r=layout.touch[i];if(r.isEmpty())continue;boolean main=i==2;float size=Math.min(r.width(),r.height())*(main?.8f: .62f);if(main){size=Math.min(Math.min(r.width(),r.height())*.93f,size*cfg.play/100f);p.setColor(accent);float half=size*.5f;cv.drawRoundRect(r.centerX()-half,r.centerY()-half,r.centerX()+half,r.centerY()+half,Math.min(radius*.7f,half),Math.min(radius*.7f,half),p);}else if(i==4){p.setColor(0xa6101219);cv.drawCircle(r.centerX(),r.centerY(),size*.62f,p);}
            icon(cv,main&&MuseWidget.playing?"pause":ICONS[i],main?ArtworkPalette.ink(accent):i==4?Color.WHITE:accent,r,size*(main?.64f:.78f),i==4?pack:control);}
    }
    static void icon(Canvas cv,String id,int ink,RectF box,float sz,int pack){if(sz<2)return;int n=Math.max(2,Math.round(sz));PlayerIcon icon=new PlayerIcon(id,ink,n,pack);int x=Math.round(box.centerX()-n/2f),y=Math.round(box.centerY()-n/2f);icon.setBounds(x,y,x+n,y+n);icon.draw(cv);}
    static RemoteViews remote(Context c,AppWidgetManager manager,int id,boolean square){
        ArrayList<SizeF> sizes=WidgetStudio.sizes(manager,id,square);Config cfg=new Config(c,id);Map<SizeF,RemoteViews> result=new LinkedHashMap<>();
        for(SizeF size:sizes){float w=Math.max(40,Math.min(900,size.getWidth())),h=Math.max(40,Math.min(900,size.getHeight()));float scale=Math.min(c.getResources().getDisplayMetrics().density,(sizes.size()==1?640:420)/Math.max(w,h));Bitmap b=Bitmap.createBitmap(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),Bitmap.Config.ARGB_8888);Canvas cv=new Canvas(b);cv.scale(scale,scale);Layout layout=new Layout(w,h,cfg);draw(c,cv,w,h,cfg,layout,MuseWidget.art,MuseWidget.portrait);
            RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.muse_widget_card);v.setImageViewBitmap(R.id.card_image,b);v.setContentDescription(R.id.card_image,MuseWidget.title+" · "+MuseWidget.artist);
            Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("notificationPage","player");v.setOnClickPendingIntent(R.id.card_image,PendingIntent.getActivity(c,203,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
            for(int i=0;i<IDS.length;i++){int button=IDS[i];RectF r=layout.touch[i];v.setViewVisibility(button,r.isEmpty()?View.GONE:View.VISIBLE);if(r.isEmpty())continue;v.setViewLayoutWidth(button,r.width(),TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutHeight(button,r.height(),TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutMargin(button,RemoteViews.MARGIN_LEFT,r.left,TypedValue.COMPLEX_UNIT_DIP);v.setViewLayoutMargin(button,RemoteViews.MARGIN_TOP,r.top,TypedValue.COMPLEX_UNIT_DIP);v.setContentDescription(button,LABELS[i]);PendingIntent pi=i==4?PendingIntent.getActivity(c,30000+id,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("widgetEditId",id),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT):MuseWidget.control(c,ACTIONS[i],400+i);v.setOnClickPendingIntent(button,pi);}
            result.put(size,v);
        }return result.size()==1?result.values().iterator().next():new RemoteViews(result);
    }
    static void fromIntent(MainActivity h,int id){if(Build.VERSION.SDK_INT<31)return;AppWidgetManager manager=AppWidgetManager.getInstance(h);for(Class<?> type:new Class<?>[]{MuseWidget.Square.class,MuseWidget.Wide.class})for(int widget:manager.getAppWidgetIds(new ComponentName(h,type)))if(widget==id){edit(h,manager,id,type==MuseWidget.Square.class);return;}}
    static void edit(MainActivity h,AppWidgetManager manager,int id,boolean square){
        Config cfg=new Config(h,id);Dialog d=new Dialog(h);LinearLayout root=h.vertical();root.setPadding(h.dp(16),h.dp(12),h.dp(16),h.dp(12));root.setBackgroundColor(h.skin.sceneBase);
        h.add(root,h.text("Виджет Tsuna",23,h.fg));h.gap(root,10);SizeF actual=WidgetStudio.sizes(manager,id,square).get(0);
        View preview=new View(h){@Override protected void onDraw(Canvas canvas){float w=Math.max(40,actual.getWidth()),height=Math.max(40,actual.getHeight()),scale=Math.min(getWidth()/w,getHeight()/height);int save=canvas.save();canvas.translate((getWidth()-scale*w)/2,(getHeight()-scale*height)/2);canvas.scale(scale,scale);WidgetCard.draw(h,canvas,w,height,cfg,new Layout(w,height,cfg),MuseWidget.art,MuseWidget.portrait);canvas.restoreToCount(save);}};
        root.addView(preview,new LinearLayout.LayoutParams(-1,Math.min(h.dp(232),Math.round(h.getResources().getDisplayMetrics().heightPixels*.30f))));h.gap(root,10);
        ScrollView scroll=new ScrollView(h);LinearLayout settings=h.vertical();scroll.addView(settings);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        toggle(h,settings,"Акцентные цвета",cfg.accents,v->{cfg.accents=v;preview.invalidate();});toggle(h,settings,"Размытая обложка под информацией",cfg.background,v->{cfg.background=v;preview.invalidate();});toggle(h,settings,"Обложка",cfg.cover,v->{cfg.cover=v;preview.invalidate();});toggle(h,settings,"Фото артиста",cfg.artist,v->{cfg.artist=v;preview.invalidate();});toggle(h,settings,"Перемешивание",cfg.shuffle,v->{cfg.shuffle=v;preview.invalidate();});toggle(h,settings,"Прогресс",cfg.progress,v->{cfg.progress=v;preview.invalidate();});
        slider(h,settings,"Скругление",0,40,cfg.radius,v->{cfg.radius=v;preview.invalidate();});slider(h,settings,"Отступы",2,18,cfg.gap,v->{cfg.gap=v;preview.invalidate();});slider(h,settings,"Плотность подложки",35,100,cfg.opacity,v->{cfg.opacity=v;preview.invalidate();});slider(h,settings,"Рассеивание",0,100,cfg.blur,v->{cfg.blur=v;preview.invalidate();});slider(h,settings,"Размер текста",80,130,cfg.text,v->{cfg.text=v;preview.invalidate();});slider(h,settings,"Размер Play",75,120,cfg.play,v->{cfg.play=v;preview.invalidate();});
        h.add(settings,h.button("Свободный конструктор",()->{d.dismiss();new WidgetStudio.Editor(h,manager,id,square).show();}));h.gap(root,8);
        LinearLayout row=h.horizontal();h.weighted(row,h.button("Отмена",d::dismiss));h.gap(row,10);TextView save=h.button("Применить",()->{cfg.save(h,id);MuseWidget.render(h,manager,id,square);d.dismiss();});save.setBackground(h.shape(h.skin.sceneAccent,16));save.setTextColor(ArtworkPalette.ink(h.skin.sceneAccent));h.weighted(row,save);h.add(root,row);d.setContentView(root);d.show();if(d.getWindow()!=null){d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(h.skin.sceneBase));d.getWindow().setLayout(-1,-1);}
    }
    interface Bool{void set(boolean v);}interface IntValue{void set(int v);}
    static void toggle(MainActivity h,LinearLayout target,String label,boolean checked,Bool listener){Switch s=h.museSwitch();s.setText(label);s.setTextColor(h.fg);s.setMinHeight(h.dp(46));s.setChecked(checked);s.setOnCheckedChangeListener((b,v)->listener.set(v));h.add(target,s);}
    static void slider(MainActivity h,LinearLayout target,String name,int min,int max,int value,IntValue listener){TextView label=h.text(name+" · "+value,14,h.fg);h.add(target,label);SeekBar bar=new SeekBar(h);bar.setMax(max-min);bar.setProgress(value-min);bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int n,boolean user){if(user){label.setText(name+" · "+(n+min));listener.set(n+min);}}});h.add(target,bar);}
}
