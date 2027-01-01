package com.tarjamp.music;
public final class ArtistPhotoPolicyTest {
    public static void main(String[] args){
        check(ArtistPhotoPolicy.providers("Брутто",false)[0].equals("yandexArtist"));
        check(ArtistPhotoPolicy.providers("Brutto",false)[0].equals("deezer"));
        check(ArtistPhotoPolicy.providers("Depeche Mode",true)[0].equals("yandexArtist"));
        check(ArtistPhotoPolicy.identity("  БРУТТО  ").equals(ArtistPhotoPolicy.identity("Брутто")));
        check(!ArtistPhotoPolicy.identity("Brutto").equals(ArtistPhotoPolicy.identity("Брутто")));
        check(ArtistPhotoPolicy.identity("A  B").equals("a b"));
        System.out.println("Artist source policy OK");
    }
    static void check(boolean yes){if(!yes)throw new AssertionError();}
}
