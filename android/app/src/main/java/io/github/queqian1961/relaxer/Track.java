package io.github.queqian1961.relaxer;

import android.net.Uri;

/** A lightweight library snapshot. Duration and lastPlayed are milliseconds. */
public final class Track {
    public final long id, duration, lastPlayed;
    public final String title, artist, album;
    public final Uri uri;
    public final boolean favorite;

    Track(long id, Uri uri, String title, String artist, String album,
          long duration, boolean favorite, long lastPlayed) {
        this.id = id;
        this.uri = uri;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.duration = duration;
        this.favorite = favorite;
        this.lastPlayed = lastPlayed;
    }
}
