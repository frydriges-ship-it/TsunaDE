package com.tarjamp.music;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.RemoteViews;
/** Standard Android app widgets, independent of the Activity. */
public class MuseWidget extends AppWidgetProvider{
 public static final class Square extends MuseWidget{}
 public static final class Wide extends MuseWidget{}
 static Bitmap art,portrait,widgetArt;static float[] widgetPeaks;static long widgetArtId=-2,widgetRequest;static String portraitKey="";static long portraitGeneration;static String title="Tsuna",artist="Выбери музыку";static boolean playing,favorite;static String quality="",next="",album="";static int position,duration;static long trackId=-1,lastProgress=0;static volatile long artGeneration;static final java.util.concurrent.ExecutorService artworkIO=java.util.concurrent.Executors.newSingleThreadExecutor();static String clock(int ms){int sec=Math.max(0,ms/1000);return String.format(java.util.Locale.ROOT,"%d:%02d",sec/60,sec%60);}
 static void refreshPortrait(Context context,String name,boolean force){
  if(name==null)name="";if(!force&&name.equals(portraitKey))return;portraitKey=name;portrait=null;final String wanted=name;final long generation=++portraitGeneration;Context app=context.getApplicationContext();
  artworkIO.execute(()->{Bitmap picture=SessionArtwork.artist(app,wanted);new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{if(generation!=portraitGeneration)return;portrait=picture;AppWidgetManager manager=AppWidgetManager.getInstance(app);update(app,manager,Square.class);update(app,manager,Wide.class);});});
 }
 static Bitmap displayArt(){return widgetArtId==trackId&&widgetArt!=null?widgetArt:art;}
 static boolean hasWidgets(Context c){AppWidgetManager m=AppWidgetManager.getInstance(c);return m.getAppWidgetIds(new ComponentName(c,Square.class)).length+m.getAppWidgetIds(new ComponentName(c,Wide.class)).length>0;}
 static void hd(Context c,Track t,boolean force){
  if(t==null){widgetRequest++;widgetArt=null;widgetPeaks=null;widgetArtId=-2;return;}
  if(!hasWidgets(c)||(!force&&widgetArtId==t.id))return;
  if(widgetArtId!=t.id){widgetArt=null;widgetPeaks=null;}widgetArtId=t.id;final long token=++widgetRequest;Context app=c.getApplicationContext();
  artworkIO.execute(()->{android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);Bitmap hd=null;float[] cachedPeaks=null;try{hd=SessionArtwork.loadWidget(app,t);cachedPeaks=WaveStore.read(app,t);}catch(RuntimeException ignored){}final Bitmap picture=hd;final float[] peaks=cachedPeaks;
   new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{if(token!=widgetRequest||trackId!=t.id)return;widgetArt=picture;if(peaks!=null)widgetPeaks=peaks;AppWidgetManager manager=AppWidgetManager.getInstance(app);update(app,manager,Square.class);update(app,manager,Wide.class);if(picture!=null)storeArt(app,picture,t.id);});});
 }
 static void offerPeaks(Context c,long id,float[] peaks){if(id!=trackId||peaks==null||!hasWidgets(c))return;widgetPeaks=peaks;AppWidgetManager manager=AppWidgetManager.getInstance(c);update(c,manager,Square.class);update(c,manager,Wide.class);}
 static void publish(Context context,Track t,Bitmap b,boolean p,String info,Track following,int pos,int total,boolean liked){
  String name=t==null?"Tsuna":t.title,sub=t==null?"Выбери музыку":t.artist;
  String q=t==null?"":info==null||info.isEmpty()?t.formatName():info,n=following==null?"":following.title+" · "+following.artist;long id=t==null?-1:t.id;int safeTotal=Math.max(0,total),safePos=Math.max(0,Math.min(safeTotal,pos));if(id==trackId&&widgetArtId!=id&&t!=null)hd(context,t,false);if(name.equals(title)&&sub.equals(artist)&&art==b&&playing==p&&id==trackId&&q.equals(quality)&&n.equals(next)&&duration==safeTotal&&position==safePos&&favorite==liked)return;
  boolean changedTrack=trackId!=id,changedArt=changedTrack||art!=b;refreshPortrait(context,t==null?"":t.artist,false);title=name;artist=sub;album=t==null?"":t.album;art=b;playing=p;favorite=liked;quality=q;next=n;trackId=id;position=safePos;duration=safeTotal;lastProgress=android.os.SystemClock.elapsedRealtime();
  context.getSharedPreferences("widget-muse",0).edit().putString("title",title).putString("artist",artist).putString("album",album).putString("quality",quality).putString("next",next).putInt("position",position).putInt("duration",duration).putLong("trackId",trackId).putBoolean("favorite",favorite).apply();if(changedArt){if(widgetArtId!=id||widgetArt==null)storeArt(context,b,id);hd(context,t,changedTrack);}
  AppWidgetManager manager=AppWidgetManager.getInstance(context);update(context,manager,Square.class);update(context,manager,Wide.class);
 }
 static java.io.File artworkFile(Context c){return new java.io.File(c.getFilesDir(),"widget-current-art.png");}
 static void storeArt(Context c,Bitmap bitmap,long id){Context app=c.getApplicationContext();long generation=++artGeneration;SharedPreferences prefs=app.getSharedPreferences("widget-muse",0);prefs.edit().putLong("artId",-1).apply();if(bitmap==null||id==-1)return;artworkIO.execute(()->{android.util.AtomicFile file=new android.util.AtomicFile(artworkFile(app));java.io.FileOutputStream out=null;try{if(generation!=artGeneration)return;out=file.startWrite();if(!bitmap.compress(Bitmap.CompressFormat.PNG,90,out))throw new java.io.IOException();file.finishWrite(out);out=null;if(generation==artGeneration)prefs.edit().putLong("artId",id).apply();}catch(Exception e){if(out!=null)file.failWrite(out);}});}
 static void progress(Context c,int pos,int total){long now=android.os.SystemClock.elapsedRealtime();if(!playing||now-lastProgress<15000)return;lastProgress=now;position=Math.max(0,Math.min(total,pos));duration=Math.max(0,total);if(android.os.Build.VERSION.SDK_INT<31)return;AppWidgetManager manager=AppWidgetManager.getInstance(c);for(Class<?> type:new Class<?>[]{Square.class,Wide.class})for(int id:manager.getAppWidgetIds(new ComponentName(c,type))){String raw=WidgetStudio.prefs(c).getString(WidgetStudio.key(id),null);if(WidgetCard.enabled(c,id)?new WidgetCard.Config(c,id).progress:raw!=null&&WidgetStudio.Config.decode(raw,200,200).parts[6].visible)render(c,manager,id,type==Square.class);}}
 static PendingIntent control(Context c,String action,int code){return PendingIntent.getService(c,code,new Intent(c,PlayerService.class).setAction(action),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
 static void update(Context c,AppWidgetManager manager,Class<?> type){int[] ids=manager.getAppWidgetIds(new ComponentName(c,type));for(int id:ids)render(c,manager,id,type==Square.class);}
 static void render(Context c,AppWidgetManager manager,int id,boolean square){
  if(android.os.Build.VERSION.SDK_INT>=31&&WidgetCard.enabled(c,id)){try{manager.updateAppWidget(id,WidgetCard.remote(c,manager,id,square));return;}catch(RuntimeException e){android.util.Log.w("WidgetCard","Using compatible widget",e);}}
  if(android.os.Build.VERSION.SDK_INT>=31&&WidgetStudio.configured(c,id)){try{manager.updateAppWidget(id,WidgetStudio.remote(c,manager,id,square));return;}catch(RuntimeException e){android.util.Log.w("WidgetStudio","Using compatible widget",e);}}
  RemoteViews v=new RemoteViews(c.getPackageName(),square?R.layout.muse_widget_square:R.layout.muse_widget_wide);
  v.setTextViewText(R.id.muse_widget_title,title);v.setTextViewText(R.id.muse_widget_artist,artist);
  if(art!=null)v.setImageViewBitmap(R.id.muse_widget_art,art);else v.setImageViewResource(R.id.muse_widget_art,R.mipmap.tm_launcher_0);
  v.setImageViewResource(R.id.muse_widget_play,playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play);
  v.setOnClickPendingIntent(R.id.muse_widget_play,control(c,PlayerService.TOGGLE,201));v.setOnClickPendingIntent(R.id.muse_widget_next,control(c,PlayerService.NEXT,202));
  PendingIntent open=PendingIntent.getActivity(c,203,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("notificationPage","player"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);v.setOnClickPendingIntent(R.id.muse_widget_root,open);manager.updateAppWidget(id,v);
 }
 @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager manager,int id,android.os.Bundle options){render(c,manager,id,this instanceof Square);}
 @Override public void onDeleted(Context c,int[] ids){for(int id:ids){WidgetStudio.remove(c,id);WidgetCard.remove(c,id);}}
 @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids){if(art==null&&title.equals("Tsuna")){SharedPreferences p=c.getSharedPreferences("widget-muse",0);title=p.getString("title",title);artist=p.getString("artist",artist);album=p.getString("album","");quality=p.getString("quality","");next=p.getString("next","");position=p.getInt("position",0);duration=p.getInt("duration",0);playing=false;favorite=p.getBoolean("favorite",false);trackId=p.getLong("trackId",-1);}refreshPortrait(c,trackId==-1?"":artist,false);for(int id:ids)render(c,manager,id,this instanceof Square);SharedPreferences prefs=c.getSharedPreferences("widget-muse",0);if(art==null&&trackId!=-1&&prefs.getLong("artId",-1)==trackId){final long wanted=trackId,generation=artGeneration;final Context app=c.getApplicationContext();final PendingResult pending=goAsync();artworkIO.execute(()->{try{Bitmap bitmap=android.graphics.BitmapFactory.decodeFile(artworkFile(app).getAbsolutePath());new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{try{if(bitmap!=null&&art==null&&trackId==wanted&&generation==artGeneration){art=bitmap;widgetArt=bitmap;widgetArtId=wanted;update(app,manager,Square.class);update(app,manager,Wide.class);}}finally{pending.finish();}});}catch(Exception e){pending.finish();}});}}
}
