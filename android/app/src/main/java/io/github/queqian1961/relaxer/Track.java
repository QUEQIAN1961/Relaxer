package io.github.queqian1961.relaxer;

import android.net.Uri;

/** A lightweight library snapshot. Duration and lastPlayed are milliseconds. */
public final class Track {
    public final long id, duration, lastPlayed;
    public final String title, artist, album;
    public final Uri uri;
    public final boolean favorite;
    final long cloudId;
    final String artworkUrl;
    final boolean midi;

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
        this.artworkUrl = "";
    }

    // Keep online IDs separate from SQLite row IDs and never store playback URLs here.
    Track(long cloudId, String title, String artist, String album, long duration, String artworkUrl) {
        this.midi = false;
        this.id = 1_000_000_000_000L + cloudId;
        this.cloudId = cloudId;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.duration = duration;
        this.artworkUrl = artworkUrl;
        this.uri = null;
        this.favorite = false;
        this.lastPlayed = 0;
    }
}
