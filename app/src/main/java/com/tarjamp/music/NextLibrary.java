package com.tarjamp.music;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.widget.*;
import android.view.*;
import android.media.MediaPlayer;
import android.provider.OpenableColumns;
import android.database.Cursor;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;

/** User-initiated file removal and a conservative metadata duplicate finder. */
final class NextLibrary {
    static final int DELETE_REQUEST=1761,DELETE_RETRY=1762;
    final MainActivity host;
    Track pending;
    Dialog results; BaseAdapter resultAdapter; ArrayList<ArrayList<Track>> shown=new ArrayList<>();
    final Map<Uri,Long> sizes=new HashMap<>(); final ArrayList<Object> flatRows=new ArrayList<>();
    MediaPlayer preview; Track previewTrack,priorTrack; boolean resumePrior; PlayerService priorService;
    NextLibrary(MainActivity host){this.host=host;}
    void confirm(Track t){
        if(t==null||MurglarFeed.remote(t)){Toast.makeText(host,"Удаление доступно только для локального файла",0).show();return;}
        new MuseDialogs.Builder(host).setTitle("Удалить аудиофайл?").setMessage(t.title+"\n"+t.artist+"\n"+t.folder+"/"+t.fileName+"\n\nФайл будет удалён с устройства, не только из очереди.").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,i)->delete(t,true)).show();
    }
    void delete(Track t,boolean ask){
        if(pending!=null){Toast.makeText(host,"Завершите предыдущее удаление",0).show();return;}
        Uri uri=t.uri;pending=t;
        if(Build.VERSION.SDK_INT>=30&&"media".equals(uri.getAuthority())&&ask){
            try{PendingIntent intent=MediaStore.createDeleteRequest(host.getContentResolver(),Collections.singletonList(uri));host.startIntentSenderForResult(intent.getIntentSender(),DELETE_REQUEST,null,0,0,0);return;}
            catch(Exception ignored){} // Owned files and document providers can support direct deletion.
        }
        try{
            boolean deleted;
            if(DocumentsContract.isDocumentUri(host,uri))deleted=DocumentsContract.deleteDocument(host.getContentResolver(),uri);
            else if("file".equals(uri.getScheme()))deleted=new java.io.File(uri.getPath()).delete();
            else deleted=host.getContentResolver().delete(uri,null,null)>0;
            finish(deleted);
        }catch(SecurityException ex){
            if(Build.VERSION.SDK_INT>=29&&ask&&ex instanceof RecoverableSecurityException){
                try{host.startIntentSenderForResult(((RecoverableSecurityException)ex).getUserAction().getActionIntent().getIntentSender(),DELETE_RETRY,null,0,0,0);return;}catch(Exception ignored){}
            }
            finish(false);
        }catch(Exception e){finish(false);}
    }
    boolean result(int request,int result){
        if(request!=DELETE_REQUEST&&request!=DELETE_RETRY)return false;
        Track t=pending;if(t==null)return true;
        if(result!=Activity.RESULT_OK){pending=null;return true;}
        if(request==DELETE_RETRY){pending=null;delete(t,false);}else finish(true);
        return true;
    }
    void finish(boolean deleted){
        Track t=pending;pending=null;if(t==null)return;
        if(!deleted){Toast.makeText(host,"Файл не удалён: доступ к хранилищу ограничен",Toast.LENGTH_LONG).show();return;}
        if(previewTrack!=null&&previewTrack.uri.equals(t.uri))stopPreview();
        host.tracks.removeIf(x->x.uri.equals(t.uri));
        for(ArrayList<Track> group:shown)group.removeIf(x->x.uri.equals(t.uri));shown.removeIf(group->group.size()<2);rebuildRows();if(resultAdapter!=null)resultAdapter.notifyDataSetChanged();
        if(host.service!=null)host.service.removeFile(t);
        host.parkedFolders.clear();host.renderLibrary();host.updateCollectionCounts();host.refresh();host.requestLibrary();
        Toast.makeText(host,"Файл удалён",Toast.LENGTH_SHORT).show();
    }
    void duplicates(){scan(false);}
    long size(Track t){
        if("file".equals(t.uri.getScheme()))return new File(t.uri.getPath()).length();
        try(Cursor c=host.getContentResolver().query(t.uri,new String[]{OpenableColumns.SIZE},null,null,null)){
            if(c!=null&&c.moveToFirst()&&!c.isNull(0))return c.getLong(0);
        }catch(Exception ignored){}
        return -1;
    }
    String digest(Track t)throws Exception{
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        try(InputStream in=host.getContentResolver().openInputStream(t.uri)){
            if(in==null)throw new IOException();byte[] buffer=new byte[128*1024];int n;
            while((n=in.read(buffer))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedException();sha.update(buffer,0,n);}
        }
        return android.util.Base64.encodeToString(sha.digest(),android.util.Base64.NO_WRAP);
    }
    void scan(boolean exact){
        if(results!=null)results.dismiss();
        ArrayList<Track> snapshot=new ArrayList<>(host.tracks);snapshot.removeIf(MurglarFeed::remote);
        ProgressDialog status=new ProgressDialog(host);status.setMessage(exact?"Сравнение содержимого одинаковых по размеру файлов…":"Сравнение названий, исполнителей и длительности…");status.setCancelable(true);status.show();
        Thread worker=new Thread(()->{
            LinkedHashMap<String,ArrayList<Track>> buckets=new LinkedHashMap<>();Map<Uri,Long> foundSizes=new HashMap<>();
            for(Track t:snapshot){
                if(Thread.currentThread().isInterrupted())return;
                String key;
                if(exact){long length=size(t);foundSizes.put(t.uri,length);key=length>0?Long.toString(length):"";}
                else key=DuplicatePolicy.key(t.artist,t.title);
                if(!key.isEmpty())buckets.computeIfAbsent(key,k->new ArrayList<>()).add(t);
            }
            ArrayList<ArrayList<Track>> groups=new ArrayList<>();
            for(ArrayList<Track> b:buckets.values()){
                if(Thread.currentThread().isInterrupted())return;if(b.size()<2)continue;
                if(exact){
                    LinkedHashMap<String,ArrayList<Track>> hashes=new LinkedHashMap<>();
                    for(Track t:b)try{String hash=digest(t);ArrayList<Track> g=hashes.computeIfAbsent(hash,k->new ArrayList<>());if(g.stream().noneMatch(x->x.uri.equals(t.uri)))g.add(t);}catch(InterruptedException e){return;}catch(Exception ignored){}
                    for(ArrayList<Track> g:hashes.values())if(g.size()>1)groups.add(g);
                }else{
                    b.sort(Comparator.comparingLong(t->t.duration));ArrayList<Track> group=new ArrayList<>();
                    for(Track t:b){if(!group.isEmpty()&&!DuplicatePolicy.similar(group.get(0).duration,t.duration)){if(group.size()>1)groups.add(group);group=new ArrayList<>();}if(group.stream().noneMatch(x->x.uri.equals(t.uri)))group.add(t);}
                    if(group.size()>1)groups.add(group);
                }
            }
            groups.sort(Comparator.comparing(g->g.get(0).artist+" "+g.get(0).title,String.CASE_INSENSITIVE_ORDER));
            for(ArrayList<Track> g:groups)for(Track t:g){if(Thread.currentThread().isInterrupted())return;if(!foundSizes.containsKey(t.uri))foundSizes.put(t.uri,size(t));}
            host.runOnUiThread(()->{if(host.destroyed||!status.isShowing())return;status.dismiss();sizes.clear();sizes.putAll(foundSizes);showDuplicates(groups,exact);});
        },"tsuna-duplicates");status.setOnCancelListener(d->worker.interrupt());worker.setDaemon(true);worker.start();
    }
    String sizeLabel(Track t){long n=sizes.getOrDefault(t.uri,-1L);return n<0?"":String.format(Locale.getDefault()," · %.1f МБ",n/1048576.0);}
    void stopPreview(){
        MediaPlayer p=preview;preview=null;previewTrack=null;if(p!=null)try{p.release();}catch(Exception ignored){}
        if(resultAdapter!=null)resultAdapter.notifyDataSetChanged();
    }
    void audition(Track t){
        if(previewTrack!=null&&previewTrack.uri.equals(t.uri)){stopPreview();return;}stopPreview();
        if(priorService==null&&host.service!=null){priorService=host.service;priorTrack=priorService.current();resumePrior=priorService.isPlaying();if(resumePrior)priorService.toggle();}
        MediaPlayer p=new MediaPlayer();preview=p;previewTrack=t;
        try{
            p.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build());
            p.setDataSource(host,t.uri);p.setOnPreparedListener(mp->{if(preview==mp)mp.start();});
            p.setOnCompletionListener(mp->{if(preview==mp)stopPreview();});
            p.setOnErrorListener((mp,what,extra)->{if(preview==mp){stopPreview();Toast.makeText(host,"Не удалось прослушать файл",0).show();}return true;});
            p.prepareAsync();if(resultAdapter!=null)resultAdapter.notifyDataSetChanged();
        }catch(Exception e){stopPreview();Toast.makeText(host,"Не удалось открыть файл",0).show();}
    }
    void rebuildRows(){flatRows.clear();for(ArrayList<Track> group:shown){flatRows.add(group);flatRows.addAll(group);}}
    void close(){resumePrior=false;if(results!=null)results.dismiss();else stopPreview();}
    void showDuplicates(ArrayList<ArrayList<Track>> groups,boolean exact){
        shown=groups;rebuildRows();Dialog dialog=new Dialog(host);results=dialog;
        LinearLayout content=host.vertical();content.setPadding(host.dp(16),host.dp(13),host.dp(16),host.dp(16));content.setBackground(new AmbientGradient(host.bg,host.ambient==0?host.bg:host.ambient,host.accent));
        LinearLayout top=host.horizontal();top.setGravity(Gravity.CENTER_VERTICAL);top.addView(host.glyph("back",host.fg,23,dialog::dismiss),new LinearLayout.LayoutParams(host.dp(44),host.dp(48)));host.weighted(top,host.text("Дубликаты",23,host.fg));host.add(content,top);
        LinearLayout modes=host.horizontal();host.weighted(modes,host.button("По тегам",()->scan(false)));host.gap(modes,8);host.weighted(modes,host.button("Точные копии",()->scan(true)));host.add(content,modes);host.gap(content,8);
        host.add(content,host.text(exact?"Совпадение содержимого файла (SHA-256)":"Совпадение тегов и длительности. Возможны разные записи одной песни.",12,host.muted));
        ListView list=new ListView(host);list.setDividerHeight(0);list.setSelector(android.R.color.transparent);list.setClipToPadding(false);list.setPadding(0,host.dp(8),0,host.dp(16));content.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        resultAdapter=new BaseAdapter(){
            public int getCount(){return flatRows.size();}
            public Object getItem(int i){return flatRows.get(i);}public long getItemId(int i){return i;}
            public boolean isEnabled(int i){return getItem(i) instanceof Track;}public View getView(int i,View old,ViewGroup parent){
                Object item=getItem(i);
                if(item instanceof List){List<?> group=(List<?>)item;Track t=(Track)group.get(0);TextView title=host.text(t.title+" · "+group.size()+" файла",16,host.fg);title.setTypeface(FontCatalog.medium(host.fontStyle));title.setPadding(host.dp(4),host.dp(16),0,host.dp(6));return title;}
                Track t=(Track)item;LinearLayout row=host.horizontal();row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,host.dp(7),0,host.dp(7));
                ImageView art=new ImageView(host);art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setBackground(host.shape(host.panel,12));art.setClipToOutline(true);host.loadThumb(art,t);row.addView(art,new LinearLayout.LayoutParams(host.dp(62),host.dp(62)));host.gap(row,10);
                LinearLayout info=host.vertical();TextView name=host.text(t.title,14,host.fg);name.setMaxLines(2);host.add(info,name);host.add(info,host.text(t.artist+" · "+t.formatName()+" · "+host.format(t.duration)+sizeLabel(t),11,host.muted));TextView path=host.text(t.folder+"/"+t.fileName,10,host.muted);path.setMaxLines(2);path.setEllipsize(android.text.TextUtils.TruncateAt.END);host.add(info,path);host.weighted(row,info);
                boolean playing=previewTrack!=null&&previewTrack.uri.equals(t.uri);TextView play=host.glyph(playing?"pause":"play",host.fg,20,()->audition(t));play.setContentDescription("Прослушать "+t.title);row.addView(play,new LinearLayout.LayoutParams(host.dp(44),host.dp(48)));
                TextView trash=host.glyph("trash",0xffee8e8a,20,()->confirm(t));trash.setContentDescription("Удалить "+t.fileName);row.addView(trash,new LinearLayout.LayoutParams(host.dp(44),host.dp(48)));return row;
            }
        };
        list.setAdapter(resultAdapter);TextView empty=host.text("Дубликаты не найдены",17,host.fg);empty.setGravity(Gravity.CENTER);content.addView(empty,new LinearLayout.LayoutParams(-1,0,1));list.setEmptyView(empty);
        dialog.setOnDismissListener(d->{stopPreview();if(resumePrior&&priorService==host.service&&priorService!=null&&priorService.current()==priorTrack&&!priorService.isPlaying())priorService.toggle();priorService=null;priorTrack=null;resumePrior=false;results=null;resultAdapter=null;});
        dialog.setContentView(content);dialog.show();Window window=dialog.getWindow();if(window!=null){window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(host.bg));window.setLayout(-1,-1);}
    }
}
