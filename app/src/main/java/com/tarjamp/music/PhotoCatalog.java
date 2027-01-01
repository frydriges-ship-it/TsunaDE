package com.tarjamp.music;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.IOException;

/** Metadata layer: no image decoding while the catalogue is searched. */
final class PhotoCatalog {
    static final ExecutorService WORKERS=Executors.newFixedThreadPool(2);
    // Disk thumbnails never block an interactive image search.
    static final ExecutorService THUMBNAILS=new ThreadPoolExecutor(1,2,15,TimeUnit.SECONDS,new LinkedBlockingDeque<Runnable>(64),new ThreadPoolExecutor.DiscardOldestPolicy());
    static final ExecutorService AUTOMATIC=new ThreadPoolExecutor(1,1,15,TimeUnit.SECONDS,new LinkedBlockingDeque<Runnable>(5),new ThreadPoolExecutor.DiscardOldestPolicy());
    static android.graphics.Bitmap thumbnail(java.io.File file){
        android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;
        android.graphics.BitmapFactory.decodeFile(file.getPath(),o);int sample=1;
        while(Math.max(o.outWidth,o.outHeight)/sample>384)sample*=2;
        o.inSampleSize=sample;o.inJustDecodeBounds=false;
        return android.graphics.BitmapFactory.decodeFile(file.getPath(),o);
    }
    static android.graphics.Bitmap cachedThumbnail(Context c,String url){
        java.io.File file=new java.io.File(new java.io.File(c.getCacheDir(),"online-art"),UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8))+".jpg");
        return file.isFile()?thumbnail(file):null;
    }
    private static final Object MB_LOCK=new Object();
    static final long TTL=7L*24*60*60*1000;
    static final String COMMONS="https://commons.wikimedia.org/w/api.php?action=query&format=json&formatversion=2";
    static final String MB="https://musicbrainz.org/ws/2/";
    private static long lastMusicBrainz;
    static final class Photo {
        public final String title,thumb,url,source,credit;
        public final boolean verified;
        Photo(String title,String thumb,String url,String source,String credit,boolean verified){
            this.title=title;this.thumb=thumb;this.url=url;this.source=source;this.credit=credit;this.verified=verified;
        }
        JSONObject json() throws JSONException {return new JSONObject().put("title",title).put("thumb",thumb).put("url",url).put("source",source).put("credit",credit).put("verified",verified);}
        static Photo parse(JSONObject p){return new Photo(p.optString("title"),p.optString("thumb"),p.optString("url"),p.optString("source"),p.optString("credit"),p.optBoolean("verified"));}
    }
    static String enc(String s)throws Exception{return OnlineArt.encode(s);}
    static JSONObject json(String u)throws Exception{return OnlineArt.json(u);}
    static JSONObject mb(String path)throws Exception{
        synchronized(MB_LOCK){
            long wait=1100-(android.os.SystemClock.elapsedRealtime()-lastMusicBrainz);
            if(wait>0)Thread.sleep(wait);
            lastMusicBrainz=android.os.SystemClock.elapsedRealtime();
        }
        return json(MB+path);
    }
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("artist-photo-catalog",Context.MODE_PRIVATE);}
    static boolean https(String u){return u!=null&&u.startsWith("https://");}
    static void append(List<Photo> out,Photo photo){
        if(!https(photo.url)||!https(photo.thumb))return;
        for(Photo p:out)if(p.url.equals(photo.url))return;
        out.add(photo);
    }
    static List<Photo> readCache(Context c,String name,boolean checkAge){
        ArrayList<Photo> out=new ArrayList<>();
        if(checkAge&&System.currentTimeMillis()-prefs(c).getLong("time:"+name,0)>TTL)return out;
        try{JSONArray a=new JSONArray(prefs(c).getString("photos:"+name,"[]"));for(int i=0;i<a.length();i++)append(out,Photo.parse(a.getJSONObject(i)));}catch(Exception ignored){}
        return out;
    }
    static void cache(Context c,String name,List<Photo> photos){
        try{JSONArray a=new JSONArray();for(Photo p:photos)if(p.verified)a.put(p.json());if(a.length()>0)prefs(c).edit().putString("photos:"+name,a.toString()).putLong("time:"+name,System.currentTimeMillis()).apply();}catch(Exception ignored){}
    }
    static String exactId(String artist,String album)throws Exception{
        String direct=artist.trim().replaceFirst("^https?://musicbrainz\\.org/artist/","");if(direct.matches("[0-9a-fA-F-]{36}"))return direct.toLowerCase(Locale.ROOT);
        String escaped=artist.replace("\\","\\\\").replace("\"","\\\"");
        JSONArray a=mb("artist/?fmt=json&limit=12&query="+enc("artist:\""+escaped+"\"")).optJSONArray("artists");
        if(a==null)return "";
        ArrayList<String> exact=new ArrayList<>();
        for(int i=0;i<a.length();i++){
            JSONObject p=a.getJSONObject(i);String id=p.optString("id");
            boolean match=p.optString("name").equalsIgnoreCase(artist.trim());JSONArray aliases=p.optJSONArray("aliases");
            if(aliases!=null)for(int j=0;j<aliases.length();j++){JSONObject alias=aliases.optJSONObject(j);if(alias!=null&&alias.optString("name").equalsIgnoreCase(artist.trim()))match=true;}
            if(match&&id.matches("[0-9a-f-]{36}")&&!exact.contains(id))exact.add(id);
        }
        if(exact.size()==1)return exact.get(0);
        // Same named artists must be resolved from the local album, not guessed.
        if(exact.size()>1&&album!=null&&!album.trim().isEmpty()){
            JSONArray releases=mb("release-group/?fmt=json&limit=20&query="+enc("releasegroup:\""+album.replace("\"","\\\"")+"\" AND artist:\""+escaped+"\"")).optJSONArray("release-groups");
            HashSet<String> matches=new HashSet<>();
            if(releases!=null)for(int i=0;i<releases.length();i++){
                JSONObject p=releases.getJSONObject(i);if(!p.optString("title").equalsIgnoreCase(album.trim()))continue;
                JSONArray credits=p.optJSONArray("artist-credit");if(credits==null)continue;
                for(int j=0;j<credits.length();j++){JSONObject person=credits.optJSONObject(j);JSONObject item=person==null?null:person.optJSONObject("artist");if(item!=null&&exact.contains(item.optString("id")))matches.add(item.optString("id"));}
            }
            if(matches.size()==1)return matches.iterator().next();
        }
        return "";
    }
    static String wikidataId(String mbid)throws Exception{
        JSONArray links=mb("artist/"+mbid+"?fmt=json&inc=url-rels").optJSONArray("relations");if(links==null)return "";
        for(int i=0;i<links.length();i++){
            JSONObject rel=links.getJSONObject(i),url=rel.optJSONObject("url");
            String u=url==null?"":url.optString("resource");
            if("wikidata".equals(rel.optString("type"))&&u.matches("https?://www\\.wikidata\\.org/wiki/Q[0-9]+"))return u.substring(u.lastIndexOf('/')+1);
        }return "";
    }
    static void commons(List<Photo> out,String params,boolean verified,int page)throws Exception{
        JSONObject root=json(COMMONS+params+"&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=640&iilimit=1");
        JSONObject q=root.optJSONObject("query");JSONArray pages=q==null?null:q.optJSONArray("pages");if(pages==null)return;
        for(int i=0;i<pages.length();i++){
            JSONObject p=pages.getJSONObject(i);JSONArray a=p.optJSONArray("imageinfo");if(a==null||a.length()==0)continue;
            JSONObject img=a.getJSONObject(0),meta=img.optJSONObject("extmetadata");String url=img.optString("url"),thumb=img.optString("thumburl",url);
            if(!url.startsWith("https://upload.wikimedia.org/")||!thumb.startsWith("https://upload.wikimedia.org/"))continue;
            String credit=meta==null?"Wikimedia Commons":OnlineArt.meta(meta,"Artist")+" · "+OnlineArt.meta(meta,"LicenseShortName");
            append(out,new Photo(p.optString("title").replaceFirst("^File:",""),thumb,url,img.optString("descriptionurl"),credit,verified));
        }
    }
    static void fanart(Context c,List<Photo> out,String artist,String mbid)throws Exception{
        String key=prefs(c).getString("fanart-key","").trim();
        if(key.isEmpty()||mbid.isEmpty())return;
        JSONObject data=json("https://webservice.fanart.tv/v3/music/"+mbid+"?api_key="+enc(key));
        for(String type:new String[]{"artistthumb","artistbackground"}){
            JSONArray images=data.optJSONArray(type);if(images==null)continue;
            for(int i=0;i<Math.min(8,images.length());i++){
                String url=images.getJSONObject(i).optString("url").replaceFirst("^http://","https://");
                append(out,new Photo(artist,url,url,"https://fanart.tv/artist/"+mbid,"Fanart.tv",true));
            }
        }
    }
    static List<Photo> verified(Context c,String artist,String album)throws Exception{
        List<Photo> cached=readCache(c,artist,true);if(!cached.isEmpty())return cached;
        if(System.currentTimeMillis()-prefs(c).getLong("empty:"+artist,0)<15*60*1000)return cached;
        ArrayList<Photo> out=new ArrayList<>();
        String mbid=exactId(artist,album);if(mbid.isEmpty()){prefs(c).edit().putLong("empty:"+artist,System.currentTimeMillis()).apply();return out;}
        try{fanart(c,out,artist,mbid);}catch(Exception ignored){}
        try{
            String qid=wikidataId(mbid);
            if(!qid.isEmpty()){
                JSONObject entity=json("https://www.wikidata.org/wiki/Special:EntityData/"+qid+".json").optJSONObject("entities");
                JSONObject item=entity==null?null:entity.optJSONObject(qid);
                JSONObject claims=item==null?null:item.optJSONObject("claims");
                JSONArray images=claims==null?null:claims.optJSONArray("P18");
                if(images!=null){
                    for(int i=0;i<Math.min(4,images.length());i++){
                        JSONObject p=images.getJSONObject(i).optJSONObject("mainsnak");
                        JSONObject val=p==null?null:p.optJSONObject("datavalue");String file=val==null?"":val.optString("value");
                        if(!file.trim().isEmpty())try{commons(out,"&titles="+enc("File:"+file),true,0);}catch(Exception ignored){}
                    }
                }
                try{commons(out,"&generator=search&gsrnamespace=6&gsrlimit=18&gsrsearch="+enc("haswbstatement:P180="+qid+" filetype:bitmap"),true,0);}catch(Exception ignored){}
            }
        }catch(Exception e){if(out.isEmpty())throw e;}
        cache(c,artist,out);if(out.isEmpty())prefs(c).edit().putLong("empty:"+artist,System.currentTimeMillis()).apply();return out;
    }
    /** Automatic selection never uses fuzzy search hits or album artwork. */
    static String identity(String name){return ArtistPhotoPolicy.identity(name);}
    static List<Photo> exactPhotos(List<Photo> candidates,String artist){
        LinkedHashMap<String,List<Photo>> groups=new LinkedHashMap<>();
        for(Photo p:candidates)if(identity(p.title).equals(identity(artist))&&!p.source.isEmpty()&&!p.source.endsWith("/"))groups.computeIfAbsent(p.source,k->new ArrayList<>()).add(p);
        ArrayList<Photo> out=new ArrayList<>();if(groups.size()!=1)return out;
        for(Photo p:groups.values().iterator().next())append(out,new Photo(p.title,p.thumb,p.url,p.source,p.credit.replace(" · кандидат",""),true));return out;
    }
    static List<Photo> preferred(Context c,String artist,String album,boolean gallery)throws Exception{
        List<Photo> old=readCache(c,artist,false);ArrayList<Photo> out=new ArrayList<>();
        String[] providers=ArtistPhotoPolicy.providers(artist,gallery);
        for(String provider:providers){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            String mark="provider:"+provider+":"+artist;
            String domain=provider.equals("deezer")?"deezer.com":"music.yandex.ru";
            ArrayList<Photo> matches=new ArrayList<>();
            long last=prefs(c).getLong(mark,0);
            for(Photo p:old)if(p.verified&&p.source.contains(domain))append(matches,p);
            if(System.currentTimeMillis()-last>(matches.isEmpty()?15*60*1000:TTL)){
                try{List<Photo> found=exactPhotos(search(c,provider,artist,album,0),artist);if(!found.isEmpty())matches=new ArrayList<>(found);prefs(c).edit().putLong(mark,System.currentTimeMillis()).apply();}
                catch(Exception e){if(Thread.currentThread().isInterrupted())throw new InterruptedException();}
            }
            if(gallery&&provider.equals("yandexArtist"))expandYandexGallery(c,matches,artist);
            for(Photo p:matches)append(out,p);
            if(!gallery&&!out.isEmpty())break;
        }
        for(Photo p:old)if(p.verified)append(out,p);
        cache(c,artist,out);return out;
    }
    static void yandexPhoto(List<Photo> out,String pattern,String name,String source){
        String thumb=yandexImage(pattern,400),url=yandexImage(pattern,1000);if(!thumb.isEmpty()&&!url.isEmpty())append(out,new Photo(name,thumb,url,source,"Яндекс Музыка",false));
    }
    static void yandexImages(List<Photo> out,JSONObject item,String name,String source,boolean artist){
        for(String field:new String[]{"coverUri","cover_uri","ogImage","og_image"})yandexPhoto(out,item.optString(field),name,source);
        JSONObject cover=item.optJSONObject("cover");if(cover!=null){yandexPhoto(out,cover.optString("uri"),name,source);if(artist)yandexArray(out,cover.optJSONArray("itemsUri"),name,source);}
        if(artist)for(String field:new String[]{"photos","pictures","images","avatars","allCovers"})yandexArray(out,item.optJSONArray(field),name,source);
    }
    static void yandexArray(List<Photo> out,JSONArray images,String name,String source){
        if(images==null)return;for(int j=0;j<Math.min(16,images.length());j++){Object v=images.opt(j);String pattern=v instanceof JSONObject?((JSONObject)v).optString("uri",((JSONObject)v).optString("url",((JSONObject)v).optString("coverUri"))):v instanceof String?(String)v:"";yandexPhoto(out,pattern,name,source);}
    }
    static void expandYandexGallery(Context c,List<Photo> matches,String name){
        if(matches.isEmpty()||Thread.currentThread().isInterrupted())return;
        String source=matches.get(0).source,id=source.substring(source.lastIndexOf('/')+1);if(!id.matches("[0-9]+"))return;
        String key="galleryProvider:"+id;if(System.currentTimeMillis()-prefs(c).getLong(key,0)<TTL)return;
        try{
            JSONObject response=json("https://api.music.yandex.net/artists/"+id+"/brief-info").optJSONObject("result");
            JSONObject artist=response==null?null:response.optJSONObject("artist");
            if(artist==null||!identity(artist.optString("name")).equals(identity(name))||!id.equals(artist.optString("id")))return;
            ArrayList<Photo> expanded=new ArrayList<>();yandexImages(expanded,artist,name,source,true);
            for(String field:new String[]{"photos","pictures","images","avatars","allCovers"})yandexArray(expanded,response.optJSONArray(field),name,source);
            for(Photo p:expanded)append(matches,new Photo(p.title,p.thumb,p.url,p.source,p.credit,true));
            prefs(c).edit().putLong(key,System.currentTimeMillis()).apply();
        }catch(Exception ignored){}
    }
    static String yandexImage(String pattern,int size){
        try{
            if(pattern==null||pattern.isEmpty())return "";
            String u=pattern.startsWith("https://")?pattern:pattern.startsWith("//")?"https:"+pattern:"https://"+pattern;
            java.net.URI address=new java.net.URI(u.replace("%%",size+"x"+size));
            String host=address.getHost();
            if(!"https".equals(address.getScheme())||host==null||address.getUserInfo()!=null||!(host.equals("avatars.yandex.net")||host.equals("avatars.mds.yandex.net")))return "";
            return address.toASCIIString();
        }catch(Exception e){return "";}
    }
    static List<Photo> search(Context c,String provider,String q,String album,int page)throws Exception{
        ArrayList<Photo> out=new ArrayList<>();
        if(provider.equals("fanart")){
            if(page!=0)return out;
            if(prefs(c).getString("fanart-key","").trim().isEmpty())throw new IOException("Добавьте API-ключ Fanart.tv");
            String id=exactId(q,album);
            if(id.isEmpty())throw new IOException("Исполнитель не найден однозначно; укажите MusicBrainz ID");
            fanart(c,out,q,id);return out;
        }else if(provider.equals("artist")){
            if(page==0)try{for(Photo p:verified(c,q,album))append(out,p);}catch(Exception ignored){}
            try{commons(out,"&generator=search&gsrnamespace=6&gsrlimit=20&gsroffset="+(page*20)+"&gsrsearch="+enc(q+" filetype:bitmap"),false,page);}catch(Exception e){if(out.isEmpty())throw e;}
        }else if(provider.equals("openverse")){
            JSONArray arr=json("https://api.openverse.org/v1/images/?q="+enc(q)+"&page_size=20&page="+(page+1)+"&mature=false").optJSONArray("results");
            if(arr!=null)for(int i=0;i<arr.length();i++){
                JSONObject p=arr.getJSONObject(i);String url=p.optString("url"),thumb=p.optString("thumbnail",url);
                append(out,new Photo(p.optString("title"),thumb,url,p.optString("foreign_landing_url"),p.optString("creator")+" · "+p.optString("license"),false));
            }
        }else if(provider.equals("yandexArtist")||provider.equals("yandexAlbum")){
            boolean artist=provider.equals("yandexArtist");String kind=artist?"artist":"album";
            JSONObject envelope=json("https://api.music.yandex.net/search?text="+enc(q)+"&type="+kind+"&page="+page+"&nocorrect=true");
            JSONObject result=envelope.optJSONObject("result");if(result==null)throw new IOException("Яндекс не вернул каталог");
            JSONObject section=result.optJSONObject(artist?"artists":"albums");
            JSONArray items=section==null?null:section.optJSONArray("results");
            if(items!=null)for(int i=0;i<items.length();i++){
                JSONObject item=items.optJSONObject(i);if(item==null)continue;String name=item.optString(artist?"name":"title",q),id=item.optString("id","");
                if(id.isEmpty())continue;String source="https://music.yandex.ru/"+kind+"/"+id;
                yandexImages(out,item,name,source,artist);
            }
        }else if(provider.equals("deezerAlbum")){JSONArray a=json("https://api.deezer.com/search/album?q="+enc(q)+"&limit=20&index="+(page*20)).optJSONArray("data");if(a!=null)for(int i=0;i<a.length();i++){JSONObject p=a.getJSONObject(i);append(out,new Photo(p.optString("title"),p.optString("cover_medium"),p.optString("cover_xl"),p.optString("link"),"Deezer · альбом",false));}
        }else if(provider.equals("deezer")){
            JSONArray a=json("https://api.deezer.com/search/artist?q="+enc(q)+"&limit=20&index="+(page*20)).optJSONArray("data");
            if(a!=null)for(int i=0;i<a.length();i++){JSONObject p=a.getJSONObject(i);append(out,new Photo(p.optString("name"),p.optString("picture_medium"),p.optString("picture_xl"),p.optString("link"),"Deezer · кандидат",false));}
        }else{
            JSONArray a=mb("release-group/?fmt=json&limit=18&offset="+(page*18)+"&query="+enc(q)).optJSONArray("release-groups");
            if(a!=null)for(int i=0;i<a.length();i++){JSONObject p=a.getJSONObject(i);String id=p.optString("id");if(!id.matches("[0-9a-f-]{36}"))continue;String base="https://coverartarchive.org/release-group/"+id;append(out,new Photo(p.optString("title"),base+"/front-250",base+"/front-1200","https://musicbrainz.org/release-group/"+id,"Cover Art Archive",false));}
        }
        return out;
    }
    static final class Saved {
        final String title,path,source;
        Saved(String title,String path,String source){this.title=title;this.path=path;this.source=source;}
    }
    static synchronized List<Saved> saved(Context c,String artist){
        ArrayList<Saved> out=new ArrayList<>();
        try{JSONArray a=new JSONArray(prefs(c).getString("gallery:"+artist,"[]"));for(int i=0;i<a.length();i++){
            JSONObject p=a.getJSONObject(i);String path=p.optString("path");if(new java.io.File(path).isFile())out.add(new Saved(p.optString("title"),path,p.optString("source")));
        }}catch(Exception ignored){}return out;
    }
    static synchronized void writeSaved(Context c,String artist,List<Saved> items){
        try{JSONArray a=new JSONArray();for(Saved p:items)a.put(new JSONObject().put("title",p.title).put("path",p.path).put("source",p.source));prefs(c).edit().putString("gallery:"+artist,a.toString()).apply();}catch(Exception ignored){}
    }
    static synchronized void save(Context c,String artist,Photo photo,android.graphics.Bitmap bitmap)throws Exception{
        List<Saved> items=saved(c,artist);
        java.io.File dir=new java.io.File(c.getFilesDir(),"artist-gallery");dir.mkdirs();
        String id=UUID.nameUUIDFromBytes((artist+"\n"+photo.url).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        java.io.File f=new java.io.File(dir,id+".jpg");
        for(Saved item:items)if(item.path.equals(f.getPath()))return;
        if(items.size()>=24)throw new IOException("Gallery limit");
        android.util.AtomicFile af=new android.util.AtomicFile(f);java.io.FileOutputStream stream=af.startWrite();
        try{if(!bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,93,stream))throw new IOException();af.finishWrite(stream);}catch(Exception e){af.failWrite(stream);throw e;}
        items.add(new Saved(photo.title,f.getPath(),photo.source));writeSaved(c,artist,items);
    }
    static synchronized void move(Context c,String artist,int index,int delta){
        List<Saved> items=saved(c,artist);int to=index+delta;
        if(index<0||index>=items.size()||to<0||to>=items.size())return;
        Collections.swap(items,index,to);writeSaved(c,artist,items);
    }
    static synchronized void remove(Context c,String artist,int index){
        List<Saved> items=saved(c,artist);if(index<0||index>=items.size())return;
        Saved item=items.remove(index);writeSaved(c,artist,items);new java.io.File(item.path).delete();
    }
    static void settings(MainActivity h){
        EditText key=h.museField();key.setSingleLine(true);key.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setHint("Ключ API Fanart.tv (необязательно)");key.setText(prefs(h).getString("fanart-key",""));
        new MuseDialogs.Builder(h).setTitle("Источники фотографий").setMessage("MusicBrainz и Wikimedia работают без ключа. Для дополнительного каталога Fanart.tv укажите свой API-ключ.").setView(key)
            .setPositiveButton("Сохранить",(d,i)->{prefs(h).edit().putString("fanart-key",key.getText().toString().trim()).apply();Toast.makeText(h,"Источники сохранены",0).show();})
            .setNegativeButton("Отмена",null).show();
    }
}
