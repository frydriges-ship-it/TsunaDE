package com.tarjamp.music;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
/** System metadata artwork is independent of the Activity and bounded for Binder. */
final class SessionArtwork {
 static File custom(Context c,Track t){return new File(c.getFilesDir(),"art-"+UUID.nameUUIDFromBytes(AlbumArtKey.key(t).getBytes(StandardCharsets.UTF_8))+".jpg");}
 static File artistFile(Context c,String name){return new File(c.getFilesDir(),"art-"+UUID.nameUUIDFromBytes(("artist:"+name).getBytes(StandardCharsets.UTF_8))+".jpg");}
 static Bitmap artist(Context c,String name){
   if(name==null||name.isEmpty())return null;
   String linked=c.getSharedPreferences("artist-photo-links",0).getString(name,"");
   for(String n:new String[]{name,linked}){if(n.isEmpty())continue;File f=artistFile(c,n);if(f.isFile()){Bitmap b=PhotoCatalog.thumbnail(f);if(b!=null)return b;}for(PhotoCatalog.Saved item:PhotoCatalog.saved(c,n)){Bitmap b=PhotoCatalog.thumbnail(new File(item.path));if(b!=null)return b;}for(PhotoCatalog.Photo photo:PhotoCatalog.readCache(c,n,false))if(photo.verified){Bitmap b=PhotoCatalog.cachedThumbnail(c,photo.thumb);if(b!=null)return b;}}
   return null;
 }
 static Bitmap load(Context c,Track t){return load(c,t,384);}
 static Bitmap loadWidget(Context c,Track t){return load(c,t,1440);}
 static Bitmap load(Context c,Track t,int cap){
  File f=custom(c,t);Bitmap b=null;
  try{if(f.isFile()){BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getPath(),o);o.inJustDecodeBounds=false;o.inSampleSize=sample(o,cap);b=BitmapFactory.decodeFile(f.getPath(),o);}}catch(Exception ignored){}
  if(b==null){MediaMetadataRetriever r=new MediaMetadataRetriever();try{r.setDataSource(c,t.uri);byte[] bytes=r.getEmbeddedPicture();if(bytes!=null){BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);o.inJustDecodeBounds=false;o.inSampleSize=sample(o,cap);b=BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);}}catch(Exception ignored){}finally{try{r.release();}catch(Exception ignored){}}}
  if(b==null)return null;int max=Math.max(b.getWidth(),b.getHeight());if(max<=cap)return b;float scale=cap/(float)max;return Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*scale)),Math.max(1,Math.round(b.getHeight()*scale)),true);
 }
 static int sample(BitmapFactory.Options o,int cap){int n=1;while(Math.max(o.outWidth,o.outHeight)/n>cap*2)n*=2;return n;}
}
