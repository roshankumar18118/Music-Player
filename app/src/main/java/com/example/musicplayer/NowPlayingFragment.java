package com.example.musicplayer;

import android.app.AlertDialog;
import android.content.Context;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class NowPlayingFragment extends Fragment implements MusicManager.PlaybackListener {

    private ImageView ivPlayerAlbumArt;
    private TextView tvPlayerTitle, tvPlayerArtist, tvCurrentTime, tvTotalDuration;
    private SeekBar seekBar, seekBarVolume;
    private ImageButton btnShuffle, btnPrevious, btnPlayPause, btnNext, btnRepeat;
    private Button btnEqualizer, btnSleepTimer;

    private boolean isUserSeeking = false;
    private Handler sleepTimerHandler = new Handler(Looper.getMainLooper());
    private Runnable sleepTimerRunnable;
    private AudioManager audioManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_now_playing, container, false);

        ivPlayerAlbumArt = view.findViewById(R.id.ivPlayerAlbumArt);
        tvPlayerTitle = view.findViewById(R.id.tvPlayerTitle);
        tvPlayerArtist = view.findViewById(R.id.tvPlayerArtist);
        tvCurrentTime = view.findViewById(R.id.tvCurrentTime);
        tvTotalDuration = view.findViewById(R.id.tvTotalDuration);
        seekBar = view.findViewById(R.id.seekBar);
        seekBarVolume = view.findViewById(R.id.seekBarVolume);
        btnShuffle = view.findViewById(R.id.btnShuffle);
        btnPrevious = view.findViewById(R.id.btnPrevious);
        btnPlayPause = view.findViewById(R.id.btnPlayPause);
        btnNext = view.findViewById(R.id.btnNext);
        btnRepeat = view.findViewById(R.id.btnRepeat);
        btnEqualizer = view.findViewById(R.id.btnEqualizer);
        btnSleepTimer = view.findViewById(R.id.btnSleepTimer);

        audioManager = (AudioManager) requireContext().getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            seekBarVolume.setMax(maxVol);
            seekBarVolume.setProgress(currentVol);
        }

        MusicManager.getInstance().addPlaybackListener(this);

        setupListeners();
        updateUI(MusicManager.getInstance().getCurrentSong());

        return view;
    }

    private void setupListeners() {
        btnPlayPause.setOnClickListener(v -> MusicManager.getInstance().togglePlayPause());
        btnNext.setOnClickListener(v -> MusicManager.getInstance().skipNext());
        btnPrevious.setOnClickListener(v -> MusicManager.getInstance().skipPrevious());

        btnShuffle.setOnClickListener(v -> {
            MusicManager.getInstance().toggleShuffle();
            updateShuffleButton();
            Toast.makeText(getContext(), MusicManager.getInstance().isShuffle() ? "Shuffle On" : "Shuffle Off", Toast.LENGTH_SHORT).show();
        });

        btnRepeat.setOnClickListener(v -> {
            MusicManager.getInstance().cycleRepeatMode();
            updateRepeatButton();
            int mode = MusicManager.getInstance().getRepeatMode();
            String msg = mode == 0 ? "Repeat Off" : (mode == 1 ? "Repeat All" : "Repeat One");
            Toast.makeText(getContext(), msg, Toast.LENGTH_SHORT).show();
        });

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    tvCurrentTime.setText(formatDuration(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                isUserSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                isUserSeeking = false;
                MusicManager.getInstance().seekTo(seekBar.getProgress());
            }
        });

        seekBarVolume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && audioManager != null) {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnEqualizer.setOnClickListener(v -> showEqualizerDialog());
        btnSleepTimer.setOnClickListener(v -> showSleepTimerDialog());
    }

    private void updateUI(Song song) {
        if (song != null) {
            tvPlayerTitle.setText(song.getTitle());
            tvPlayerArtist.setText(song.getArtist());
            try {
                ivPlayerAlbumArt.setImageURI(song.getAlbumArtUri());
                if (ivPlayerAlbumArt.getDrawable() == null) {
                    ivPlayerAlbumArt.setImageResource(android.R.drawable.ic_menu_gallery);
                }
            } catch (Exception e) {
                ivPlayerAlbumArt.setImageResource(android.R.drawable.ic_menu_gallery);
            }
        }
        boolean isPlaying = MusicManager.getInstance().isPlaying();
        btnPlayPause.setImageResource(isPlaying ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
        updateShuffleButton();
        updateRepeatButton();
    }

    private void updateShuffleButton() {
        if (MusicManager.getInstance().isShuffle()) {
            btnShuffle.setAlpha(1.0f);
        } else {
            btnShuffle.setAlpha(0.5f);
        }
    }

    private void updateRepeatButton() {
        int mode = MusicManager.getInstance().getRepeatMode();
        if (mode == 0) {
            btnRepeat.setAlpha(0.5f);
        } else {
            btnRepeat.setAlpha(1.0f);
        }
    }

    private void showEqualizerDialog() {
        android.media.audiofx.Equalizer eq = MusicManager.getInstance().getEqualizer();
        if (eq == null) {
            Toast.makeText(getContext(), "Equalizer not available", Toast.LENGTH_SHORT).show();
            return;
        }

        short numPresets = eq.getNumberOfPresets();
        String[] presets = new String[numPresets];
        for (short i = 0; i < numPresets; i++) {
            presets[i] = eq.getPresetName(i);
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("Select Equalizer Preset")
                .setItems(presets, (dialog, which) -> {
                    try {
                        eq.usePreset((short) which);
                        Toast.makeText(getContext(), "Preset: " + presets[which], Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                })
                .show();
    }

    private void showSleepTimerDialog() {
        String[] options = {"Off", "15 minutes", "30 minutes", "45 minutes", "60 minutes"};
        int[] minutes = {0, 15, 30, 45, 60};

        new AlertDialog.Builder(requireContext())
                .setTitle("Sleep Timer")
                .setItems(options, (dialog, which) -> {
                    int mins = minutes[which];
                    if (mins == 0) {
                        if (sleepTimerRunnable != null) {
                            sleepTimerHandler.removeCallbacks(sleepTimerRunnable);
                        }
                        Toast.makeText(getContext(), "Sleep timer cancelled", Toast.LENGTH_SHORT).show();
                    } else {
                        if (sleepTimerRunnable != null) {
                            sleepTimerHandler.removeCallbacks(sleepTimerRunnable);
                        }
                        long millis = TimeUnit.MINUTES.toMillis(mins);
                        sleepTimerRunnable = () -> {
                            MusicManager.getInstance().pause();
                            Toast.makeText(getContext(), "Sleep timer: playback paused", Toast.LENGTH_SHORT).show();
                        };
                        sleepTimerHandler.postDelayed(sleepTimerRunnable, millis);
                        Toast.makeText(getContext(), "Sleep timer set for " + mins + " mins", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    @Override
    public void onSongChanged(Song song) {
        if (getActivity() != null) {
            getActivity().runOnUiThread(() -> updateUI(song));
        }
    }

    @Override
    public void onPlaybackStateChanged(boolean isPlaying) {
        if (getActivity() != null) {
            getActivity().runOnUiThread(() -> btnPlayPause.setImageResource(
                    isPlaying ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play
            ));
        }
    }

    @Override
    public void onProgressChanged(int currentPosition, int duration) {
        if (getActivity() != null && !isUserSeeking) {
            getActivity().runOnUiThread(() -> {
                seekBar.setMax(duration);
                seekBar.setProgress(currentPosition);
                tvCurrentTime.setText(formatDuration(currentPosition));
                tvTotalDuration.setText(formatDuration(duration));
            });
        }
    }

    private String formatDuration(long millis) {
        long minutes = TimeUnit.MILLISECONDS.toMinutes(millis);
        long seconds = TimeUnit.MILLISECONDS.toSeconds(millis) -
                TimeUnit.MINUTES.toSeconds(TimeUnit.MILLISECONDS.toMinutes(millis));
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        MusicManager.getInstance().removePlaybackListener(this);
    }
}
