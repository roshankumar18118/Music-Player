package com.example.musicplayer;

import android.os.Bundle;
import android.support.v4.media.MediaBrowserCompat.MediaItem;
import android.support.v4.media.MediaDescriptionCompat;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media.MediaBrowserServiceCompat;
import android.support.v4.media.session.MediaSessionCompat;

import java.util.ArrayList;
import java.util.List;

public class MusicBrowserService extends MediaBrowserServiceCompat {

    private static final String ROOT_ID = "root_id";

    @Override
    public void onCreate() {
        super.onCreate();
        MediaSessionCompat session = MusicManager.getInstance().getMediaSession();
        if (session != null) {
            setSessionToken(session.getSessionToken());
        }
    }

    @Nullable
    @Override
    public BrowserRoot onGetRoot(@NonNull String clientPackageName, int clientUid, @Nullable Bundle rootHints) {
        return new BrowserRoot(ROOT_ID, null);
    }

    @Override
    public void onLoadChildren(@NonNull String parentId, @NonNull Result<List<MediaItem>> result) {
        List<MediaItem> mediaItems = new ArrayList<>();
        List<Song> songs = MusicManager.getInstance().getPlaylist();
        for (Song song : songs) {
            MediaDescriptionCompat desc = new MediaDescriptionCompat.Builder()
                    .setMediaId(String.valueOf(song.getId()))
                    .setTitle(song.getTitle())
                    .setSubtitle(song.getArtist())
                    .setDescription(song.getAlbum())
                    .setIconUri(song.getAlbumArtUri())
                    .build();
            mediaItems.add(new MediaItem(desc, MediaItem.FLAG_PLAYABLE));
        }
        result.sendResult(mediaItems);
    }

    @Override
    public void onSearch(@NonNull String query, @Nullable Bundle extras, @NonNull Result<List<MediaItem>> result) {
        List<MediaItem> mediaItems = new ArrayList<>();
        List<Song> songs = MusicManager.getInstance().getPlaylist();
        String lowerQuery = query.toLowerCase().trim();
        for (Song song : songs) {
            if (song.getTitle().toLowerCase().contains(lowerQuery) ||
                    song.getArtist().toLowerCase().contains(lowerQuery)) {
                MediaDescriptionCompat desc = new MediaDescriptionCompat.Builder()
                        .setMediaId(String.valueOf(song.getId()))
                        .setTitle(song.getTitle())
                        .setSubtitle(song.getArtist())
                        .setDescription(song.getAlbum())
                        .setIconUri(song.getAlbumArtUri())
                        .build();
                mediaItems.add(new MediaItem(desc, MediaItem.FLAG_PLAYABLE));
            }
        }
        result.sendResult(mediaItems);
    }
}
