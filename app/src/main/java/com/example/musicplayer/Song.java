package com.example.musicplayer;

import android.content.ContentUris;
import android.net.Uri;

import java.io.Serializable;

public class Song implements Serializable {
    private long id;
    private long albumId;
    private String title;
    private String artist;
    private String album;
    private long duration;
    private String uriString;
    private boolean isFavorite;

    public Song(long id, long albumId, String title, String artist, String album, long duration, String uriString) {
        this.id = id;
        this.albumId = albumId;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.duration = duration;
        this.uriString = uriString;
        this.isFavorite = false;
    }

    public long getId() { return id; }
    public long getAlbumId() { return albumId; }
    public String getTitle() { return title; }
    public String getArtist() { return artist; }
    public String getAlbum() { return album; }
    public long getDuration() { return duration; }
    public String getUriString() { return uriString; }
    public boolean isFavorite() { return isFavorite; }
    public void setFavorite(boolean favorite) { isFavorite = favorite; }

    public Uri getAlbumArtUri() {
        return ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId);
    }
}
