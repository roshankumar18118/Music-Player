package com.example.musicplayer;

import android.Manifest;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.media.audiofx.Equalizer;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;
import androidx.core.content.ContextCompat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MusicManager {
    private static MusicManager instance;

    private MediaPlayer mediaPlayer;
    private List<Song> playlist = new ArrayList<>();
    private List<Song> originalPlaylist = new ArrayList<>();
    private int currentIndex = 0;
    private boolean isPlaying = false;
    private boolean isShuffle = false;
    private int repeatMode = 0; // 0: Off, 1: Repeat All, 2: Repeat One

    private Equalizer equalizer;
    private final List<PlaybackListener> listeners = new ArrayList<>();
    private Handler progressHandler = new Handler(Looper.getMainLooper());
    private Runnable progressRunnable;
    private MediaSessionCompat mediaSession;

    private SpeechRecognizer speechRecognizer;
    private Intent speechIntent;
    private boolean isListening = false;

    public interface PlaybackListener {
        void onSongChanged(Song song);
        void onPlaybackStateChanged(boolean isPlaying);
        void onProgressChanged(int currentPosition, int duration);
    }

    private MusicManager() {
        initMediaSession();
        initVoiceRecognizer();
    }

    public static synchronized MusicManager getInstance() {
        if (instance == null) {
            instance = new MusicManager();
        }
        return instance;
    }

    public void addPlaybackListener(PlaybackListener listener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removePlaybackListener(PlaybackListener listener) {
        listeners.remove(listener);
    }

    private void notifySongChanged(Song song) {
        for (PlaybackListener l : new ArrayList<>(listeners)) {
            l.onSongChanged(song);
        }
    }

    private void notifyPlaybackStateChanged(boolean isPlaying) {
        for (PlaybackListener l : new ArrayList<>(listeners)) {
            l.onPlaybackStateChanged(isPlaying);
        }
    }

    private void notifyProgressChanged(int current, int duration) {
        for (PlaybackListener l : new ArrayList<>(listeners)) {
            l.onProgressChanged(current, duration);
        }
    }

    private void initMediaSession() {
        try {
            Context context = App.getContext();
            Intent mediaButtonIntent = new Intent(Intent.ACTION_MEDIA_BUTTON);
            mediaButtonIntent.setClass(context, androidx.media.session.MediaButtonReceiver.class);
            PendingIntent mbrIntent = PendingIntent.getBroadcast(context, 0, mediaButtonIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

            mediaSession = new MediaSessionCompat(context, "MusicPlayerMediaSession", null, mbrIntent);
            mediaSession.setCallback(new MediaSessionCompat.Callback() {
                @Override
                public void onPlay() {
                    if (mediaPlayer != null && !mediaPlayer.isPlaying()) {
                        mediaPlayer.start();
                        isPlaying = true;
                        startProgressTracker();
                        requestAudioFocus();
                        startContinuousListening();
                        notifyPlaybackStateChanged(true);
                        updatePlaybackState();
                    } else if (mediaPlayer == null && !playlist.isEmpty()) {
                        playCurrentSong();
                    }
                }

                @Override
                public void onPause() {
                    pause();
                    updatePlaybackState();
                }

                @Override
                public void onSkipToNext() {
                    skipNext();
                }

                @Override
                public void onSkipToPrevious() {
                    skipPrevious();
                }

                @Override
                public void onStop() {
                    pause();
                    updatePlaybackState();
                }

                @Override
                public void onSeekTo(long pos) {
                    seekTo((int) pos);
                }
            });
            mediaSession.setActive(true);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void initVoiceRecognizer() {
        try {
            Context context = App.getContext();
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                new Handler(Looper.getMainLooper()).post(() -> {
                    try {
                        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context);
                        speechRecognizer.setRecognitionListener(new RecognitionListener() {
                            @Override
                            public void onReadyForSpeech(Bundle params) {}
                            @Override
                            public void onBeginningOfSpeech() {}
                            @Override
                            public void onRmsChanged(float rmsdB) {}
                            @Override
                            public void onBufferReceived(byte[] buffer) {}
                            @Override
                            public void onEndOfSpeech() {}
                            @Override
                            public void onError(int error) {
                                isListening = false;
                                progressHandler.postDelayed(() -> {
                                    if (isPlaying) {
                                        startContinuousListening();
                                    }
                                }, 2000);
                            }
                            @Override
                            public void onResults(Bundle results) {
                                isListening = false;
                                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                                if (matches != null && !matches.isEmpty()) {
                                    String command = matches.get(0).toLowerCase().trim();
                                    processVoiceCommand(command);
                                }
                                progressHandler.postDelayed(() -> {
                                    if (isPlaying) {
                                        startContinuousListening();
                                    }
                                }, 1000);
                            }
                            @Override
                            public void onPartialResults(Bundle partialResults) {}
                            @Override
                            public void onEvent(int eventType, Bundle params) {}
                        });

                        speechIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                        speechIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                        speechIntent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.getPackageName());
                        speechIntent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void startContinuousListening() {
        if (speechRecognizer != null && !isListening) {
            try {
                if (ContextCompat.checkSelfPermission(App.getContext(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    isListening = true;
                    new Handler(Looper.getMainLooper()).post(() -> {
                        try {
                            speechRecognizer.startListening(speechIntent);
                        } catch (Exception e) {
                            isListening = false;
                        }
                    });
                }
            } catch (Exception e) {
                isListening = false;
            }
        }
    }

    private void processVoiceCommand(String command) {
        if (command.contains("pause") || command.contains("stop")) {
            pause();
        } else if (command.contains("play") || command.contains("resume")) {
            if (mediaPlayer != null && !mediaPlayer.isPlaying()) {
                togglePlayPause();
            } else if (mediaPlayer == null && !playlist.isEmpty()) {
                playCurrentSong();
            }
        } else if (command.contains("next") || command.contains("skip")) {
            skipNext();
        } else if (command.contains("previous") || command.contains("back")) {
            skipPrevious();
        } else if (command.contains("volume up") || command.contains("louder") || command.contains("increase")) {
            adjustVolume(true);
        } else if (command.contains("volume down") || command.contains("quieter") || command.contains("decrease")) {
            adjustVolume(false);
        } else {
            for (int i = 0; i < playlist.size(); i++) {
                Song song = playlist.get(i);
                if (song.getTitle().toLowerCase().contains(command) ||
                        song.getArtist().toLowerCase().contains(command)) {
                    currentIndex = i;
                    playCurrentSong();
                    break;
                }
            }
        }
    }

    private void adjustVolume(boolean increase) {
        try {
            AudioManager am = (AudioManager) App.getContext().getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                        increase ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void requestAudioFocus() {
        try {
            AudioManager audioManager = (AudioManager) App.getContext().getSystemService(Context.AUDIO_SERVICE);
            if (audioManager != null) {
                audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void updatePlaybackState() {
        if (mediaSession != null) {
            int state = isPlaying ? PlaybackStateCompat.STATE_PLAYING : PlaybackStateCompat.STATE_PAUSED;
            long position = mediaPlayer != null ? mediaPlayer.getCurrentPosition() : 0;
            PlaybackStateCompat playbackState = new PlaybackStateCompat.Builder()
                    .setActions(PlaybackStateCompat.ACTION_PLAY | PlaybackStateCompat.ACTION_PAUSE |
                                PlaybackStateCompat.ACTION_PLAY_PAUSE | PlaybackStateCompat.ACTION_SKIP_TO_NEXT |
                                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS | PlaybackStateCompat.ACTION_STOP |
                                PlaybackStateCompat.ACTION_SEEK_TO)
                    .setState(state, position, 1.0f)
                    .build();
            mediaSession.setPlaybackState(playbackState);
        }
    }

    public void loadPlaylist(List<Song> songs) {
        this.originalPlaylist = new ArrayList<>(songs);
        this.playlist = new ArrayList<>(songs);
        this.currentIndex = 0;
        if (mediaSession != null) {
            updatePlaybackState();
        }
    }

    public void setPlaylist(List<Song> songs, int startIndex) {
        this.originalPlaylist = new ArrayList<>(songs);
        this.playlist = new ArrayList<>(songs);
        this.currentIndex = startIndex;
        if (isShuffle) {
            Song currentSong = playlist.get(currentIndex);
            Collections.shuffle(playlist);
            playlist.remove(currentSong);
            playlist.add(0, currentSong);
            currentIndex = 0;
        }
        playCurrentSong();
    }

    public void playCurrentSong() {
        if (playlist.isEmpty() || currentIndex < 0 || currentIndex >= playlist.size()) return;
        Song song = playlist.get(currentIndex);

        if (mediaSession != null) {
            MediaMetadataCompat metadata = new MediaMetadataCompat.Builder()
                    .putString(MediaMetadataCompat.METADATA_KEY_TITLE, song.getTitle())
                    .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, song.getArtist())
                    .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, song.getAlbum())
                    .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, song.getDuration())
                    .build();
            mediaSession.setMetadata(metadata);
        }

        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }

        try {
            requestAudioFocus();
            mediaPlayer = MediaPlayer.create(App.getContext(), Uri.parse(song.getUriString()));
            if (mediaPlayer != null) {
                // Initialize Equalizer
                try {
                    equalizer = new Equalizer(0, mediaPlayer.getAudioSessionId());
                    equalizer.setEnabled(true);
                } catch (Exception e) {
                    e.printStackTrace();
                }

                mediaPlayer.setOnCompletionListener(mp -> {
                    if (repeatMode == 2) {
                        // Repeat One
                        playCurrentSong();
                    } else {
                        skipNext();
                    }
                });
                mediaPlayer.start();
                isPlaying = true;
                startProgressTracker();
                startContinuousListening();
                updatePlaybackState();

                notifySongChanged(song);
                notifyPlaybackStateChanged(true);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void togglePlayPause() {
        if (mediaPlayer == null) {
            if (!playlist.isEmpty()) {
                playCurrentSong();
            }
            return;
        }

        if (mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            isPlaying = false;
            stopProgressTracker();
        } else {
            requestAudioFocus();
            mediaPlayer.start();
            isPlaying = true;
            startProgressTracker();
            startContinuousListening();
        }

        updatePlaybackState();
        notifyPlaybackStateChanged(isPlaying);
    }

    public void skipNext() {
        if (playlist.isEmpty()) return;
        if (repeatMode == 2) {
            playCurrentSong();
            return;
        }
        currentIndex++;
        if (currentIndex >= playlist.size()) {
            if (repeatMode == 1) {
                currentIndex = 0;
            } else {
                currentIndex = playlist.size() - 1;
                pause();
                return;
            }
        }
        playCurrentSong();
    }

    public void skipPrevious() {
        if (playlist.isEmpty()) return;
        if (mediaPlayer != null && mediaPlayer.getCurrentPosition() > 3000) {
            mediaPlayer.seekTo(0);
            updatePlaybackState();
            return;
        }
        currentIndex--;
        if (currentIndex < 0) {
            currentIndex = playlist.size() - 1;
        }
        playCurrentSong();
    }

    public void pause() {
        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            isPlaying = false;
            stopProgressTracker();
            updatePlaybackState();
            notifyPlaybackStateChanged(false);
        }
    }

    public void seekTo(int position) {
        if (mediaPlayer != null) {
            mediaPlayer.seekTo(position);
            updatePlaybackState();
        }
    }

    public boolean isPlaying() {
        return isPlaying;
    }

    public Song getCurrentSong() {
        if (playlist.isEmpty() || currentIndex < 0 || currentIndex >= playlist.size()) return null;
        return playlist.get(currentIndex);
    }

    public List<Song> getPlaylist() {
        return playlist;
    }

    public int getCurrentIndex() {
        return currentIndex;
    }

    public void toggleShuffle() {
        isShuffle = !isShuffle;
        Song current = getCurrentSong();
        if (isShuffle) {
            Collections.shuffle(playlist);
            if (current != null) {
                playlist.remove(current);
                playlist.add(0, current);
                currentIndex = 0;
            }
        } else {
            playlist = new ArrayList<>(originalPlaylist);
            if (current != null) {
                currentIndex = playlist.indexOf(current);
            }
        }
    }

    public boolean isShuffle() { return isShuffle; }

    public int getRepeatMode() { return repeatMode; }

    public void cycleRepeatMode() {
        repeatMode = (repeatMode + 1) % 3; // 0 -> 1 -> 2 -> 0
    }

    public Equalizer getEqualizer() {
        return equalizer;
    }

    public MediaSessionCompat getMediaSession() {
        return mediaSession;
    }

    private void startProgressTracker() {
        stopProgressTracker();
        progressRunnable = new Runnable() {
            @Override
            public void run() {
                if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                    notifyProgressChanged(mediaPlayer.getCurrentPosition(), mediaPlayer.getDuration());
                    progressHandler.postDelayed(this, 1000);
                }
            }
        };
        progressHandler.post(progressRunnable);
    }

    private void stopProgressTracker() {
        if (progressRunnable != null) {
            progressHandler.removeCallbacks(progressRunnable);
        }
    }
}
