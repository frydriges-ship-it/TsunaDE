package com.tarjamp.music;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Single low-priority, cancellable scan; never replaces a user's existing picture. */
final class ArtistPhotoScan {
    final MainActivity host;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    AtomicBoolean stop;
    Dialog dialog;
    ArtistPhotoScan(MainActivity h){host=h;}
    void open(){
        if(dialog!=null&&dialog.isShowing())return;
        if(stop!=null){Toast.makeText(host,"Сканирование ещё останавливается",Toast.LENGTH_SHORT).show();return;}
        LinkedHashMap<String,String> names=new LinkedHashMap<>();
        for(Track t:host.tracks)if(t.artist!=null&&!t.artist.trim().isEmpty())names.putIfAbsent(t.artist,t.album);
        if(names.isEmpty()){Toast.makeText(host,"Медиатека пуста",0).show();return;}
        Dialog d=new Dialog(host);dialog=d;LinearLayout c=host.vertical();c.setPadding(host.dp(20),host.dp(18),host.dp(20),host.dp(14));
        host.add(c,host.text("Фото артистов",23,host.fg));host.gap(c,8);
        host.add(c,host.text("Найти недостающие фото. Существующие изображения останутся без изменений.",13,host.muted));host.gap(c,14);
        ProgressBar progress=new ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(names.size());host.add(c,progress);
        TextView status=host.text("Подготовка…",15,host.fg);host.gap(c,8);host.add(c,status);
        TextView counts=host.text("",13,host.muted);host.add(c,counts);host.gap(c,12);
        AtomicBoolean token=new AtomicBoolean();stop=token;
        ViewButton button=new ViewButton(host,d,token);
        host.add(c,button.view);d.setCancelable(false);host.showStyledSheet(d,c);
        final Context app=host.getApplicationContext();
        worker.execute(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            int done=0,found=0,skipped=0,missing=0;
            for(Map.Entry<String,String> entry:names.entrySet()){
                if(token.get()||Thread.currentThread().isInterrupted())break;
                String name=entry.getKey();
                host.runOnUiThread(()->{if(!host.destroyed&&d.isShowing())status.setText(name);});
                try{
                    if(exists(app,name)){skipped++;}
                    else{
                        List<PhotoCatalog.Photo> photos=PhotoCatalog.preferred(app,name,entry.getValue(),false);
                        boolean saved=false;
                        for(PhotoCatalog.Photo photo:photos){
                            if(token.get())break;
                            Bitmap b=OnlineArt.cached(app,photo.thumb);
                            if(b==null)continue;
                            if(!token.get()&&!SessionArtwork.artistFile(app,name).isFile()&&PhotoCatalog.saved(app,name).isEmpty()){PhotoCatalog.save(app,name,photo,b);saved=true;}
                            break;
                        }
                        if(saved)found++;else if(!token.get())missing++;
                        if(!token.get())Thread.sleep(225);
                    }
                }catch(InterruptedException e){Thread.currentThread().interrupt();break;}catch(Exception e){if(!token.get())missing++;}
                if(token.get())break;
                final int n=++done,f=found,k=skipped,m=missing;
                host.runOnUiThread(()->{if(!host.destroyed&&d.isShowing()){progress.setProgress(n);counts.setText(n+" / "+names.size()+"  ·  Найдено: "+f+"\nУже есть: "+k+"  ·  Нет результата: "+m);}});
            }
            final int f=found,k=skipped,m=missing,n=done;host.runOnUiThread(()->{
                if(host.destroyed)return;stop=null;status.setText(token.get()?"Сканирование остановлено":"Сканирование завершено");counts.setText(n+" / "+names.size()+"  ·  Найдено: "+f+"\nУже есть: "+k+"  ·  Нет результата: "+m);button.finished=true;button.view.setText("Готово");
                if(f>0){host.invalidateArtistPhotos();if(host.libraryList!=null)host.libraryList.refreshPhotos();host.refresh();}
            });
        });
    }
    static boolean exists(Context c,String name){
        if(SessionArtwork.artistFile(c,name).isFile()||!PhotoCatalog.saved(c,name).isEmpty())return true;
        for(PhotoCatalog.Photo p:PhotoCatalog.readCache(c,name,false))if(p.verified&&PhotoCatalog.cachedThumbnail(c,p.thumb)!=null)return true;
        String link=c.getSharedPreferences("artist-photo-links",0).getString(name,"");
        return !link.isEmpty()&&(SessionArtwork.artistFile(c,link).isFile()||!PhotoCatalog.saved(c,link).isEmpty());
    }
    void close(){if(stop!=null)stop.set(true);worker.shutdownNow();}
    static final class ViewButton{
        final TextView view;boolean finished;
        ViewButton(MainActivity h,Dialog dialog,AtomicBoolean stop){view=h.button("Остановить",()->{if(finished)dialog.dismiss();else{stop.set(true);viewText();}});}
        void viewText(){view.setText("Останавливается…");}
    }
}
