package io.github.queqian1961.relaxer;

import android.net.Uri;

/** A lightweight library snapshot. Duration and lastPlayed are milliseconds. */
public final class Track {
    public final long id, duration, lastPlayed;
    public final String title, artist, album;
    public final Uri uri;
    public final boolean favorite;
    final long cloudId;
    final MusicPlatform platform;
    final String mid,mediaMid;
    final int songType;
    final String artworkUrl;
    String cachedThumbnail="";
    final boolean midi;
    boolean video,vip,preview;
    // Catalog hint only. A song with an audition window may still resolve to a full stream.
    long previewStartMs;
    Track preview(boolean value){preview=value;return this;}
    Track membership(boolean value){vip=value;return this;}
    int playCount;
    // Optional catalog links travel with the live song. Persisted/local rows can
    // still resolve credits by name without storing another copy of the catalog.
    CatalogItem release;
    java.util.List<CatalogItem> performers=java.util.Collections.emptyList();
    int year;
    Track credits(CatalogItem record,java.util.List<CatalogItem> names,String date){
        release=record;performers=names;year=CatalogItem.year(date);return this;
    }
    long sourceId;
    boolean hasPicture(){return isBili() || video;}
    boolean isBili(){return platform==MusicPlatform.BILIBILI;}

    Track(long id, Uri uri, String title, String artist, String album,
          long duration, boolean favorite, long lastPlayed, boolean midi) {
        this.midi = midi;
        this.id = id;
        this.uri = uri;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.duration = duration;
        this.favorite = favorite;
        this.lastPlayed = lastPlayed;
        this.cloudId = 0;
        this.platform = null;
        this.mid = this.mediaMid = "";
        this.songType = 0;
        this.artworkUrl = "";
    }

    // Keep online IDs separate from SQLite row IDs and never store playback URLs here.
    Track(long cloudId, String title, String artist, String album, long duration, String artworkUrl) {
        this(MusicPlatform.NETEASE,cloudId,title,artist,album,duration,artworkUrl,"","",0);
    }
    Track(MusicPlatform platform,long cloudId,String title,String artist,String album,long duration,
          String artworkUrl,String mid,String mediaMid,int songType) {
        this(platform,cloudId,title,artist,album,duration,artworkUrl,mid,mediaMid,songType,false,0);
    }
    Track(MusicPlatform platform,long cloudId,String title,String artist,String album,long duration,
          String artworkUrl,String mid,String mediaMid,int songType,boolean liked,long played) {
        this.midi = false;
        this.platform=platform;
        this.id=platform.trackId(cloudId);
        this.mid=mid == null ? "" : mid;
        this.mediaMid=mediaMid == null ? "" : mediaMid;
        this.songType=songType;
        this.cloudId = cloudId;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.duration = duration;
        this.artworkUrl = artworkUrl == null ? "" : artworkUrl;
        this.uri = null;
        this.favorite = liked;
        this.lastPlayed = played;
    }
}
