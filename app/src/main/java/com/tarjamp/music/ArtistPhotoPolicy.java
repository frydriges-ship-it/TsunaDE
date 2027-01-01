package com.tarjamp.music;

import java.text.Normalizer;
import java.util.Locale;
final class ArtistPhotoPolicy {
    static String identity(String name){return Normalizer.normalize(name==null?"":name,Normalizer.Form.NFKC).trim().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);}
    static boolean cyrillic(String name){return name!=null&&name.codePoints().anyMatch(c->Character.UnicodeScript.of(c)==Character.UnicodeScript.CYRILLIC);}
    static String[] providers(String name,boolean gallery){return gallery||cyrillic(name)?new String[]{"yandexArtist","deezer"}:new String[]{"deezer","yandexArtist"};}
}
