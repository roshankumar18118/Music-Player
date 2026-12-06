package com.example.musicplayer;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.speech.RecognizerIntent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class LibraryFragment extends Fragment {

    private static final int PERMISSION_REQUEST_CODE = 100;
    private static final int AUDIO_PERMISSION_REQUEST_CODE = 101;

    private RecyclerView recyclerView;
    private TextView tvEmptyState;
    private Button btnGrantPermission;
    private SearchView searchView;
    private MaterialButton btnVoiceSearch;
    private SongAdapter songAdapter;
    private final List<Song> songList = new ArrayList<>();
    private final List<Song> displayedSongList = new ArrayList<>();
    private ActivityResultLauncher<Intent> voiceSearchLauncher;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_library, container, false);
        recyclerView = view.findViewById(R.id.recyclerViewSongs);
        tvEmptyState = view.findViewById(R.id.tvEmptyState);
        btnGrantPermission = view.findViewById(R.id.btnGrantPermission);
        searchView = view.findViewById(R.id.searchView);
        btnVoiceSearch = view.findViewById(R.id.btnVoiceSearch);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        songAdapter = new SongAdapter(displayedSongList, new SongAdapter.OnSongClickListener() {
            @Override
            public void onSongClick(int position) {
                Song clickedSong = displayedSongList.get(position);
                int originalIndex = songList.indexOf(clickedSong);
                if (originalIndex != -1) {
                    MusicManager.getInstance().setPlaylist(songList, originalIndex);
                } else {
                    MusicManager.getInstance().setPlaylist(displayedSongList, position);
                }
                NavHostFragment.findNavController(LibraryFragment.this)
                        .navigate(R.id.action_LibraryFragment_to_NowPlayingFragment);
            }

            @Override
            public void onFavoriteClick(int position) {
                Song song = displayedSongList.get(position);
                song.setFavorite(!song.isFavorite());
                songAdapter.notifyItemChanged(position);
            }
        });
        recyclerView.setAdapter(songAdapter);

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                filterSongs(query);
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                filterSongs(newText);
                return true;
            }
        });

        voiceSearchLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        ArrayList<String> matches = result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                        if (matches != null && !matches.isEmpty()) {
                            String spokenText = matches.get(0).toLowerCase().trim();
                            handleVoiceCommand(spokenText);
                        }
                    }
                }
        );

        btnVoiceSearch.setOnClickListener(v -> checkAudioPermissionAndStartVoiceSearch());

        checkPermissionAndLoadSongs();

        btnGrantPermission.setOnClickListener(v -> requestMusicPermission());

        return view;
    }

    private void checkAudioPermissionAndStartVoiceSearch() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startVoiceSearch();
        } else {
            ActivityCompat.requestPermissions(requireActivity(), new String[]{Manifest.permission.RECORD_AUDIO}, AUDIO_PERMISSION_REQUEST_CODE);
        }
    }

    private void startVoiceSearch() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Say song name, 'pause', 'play', 'next', or 'previous'");
        try {
            voiceSearchLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(getContext(), "Speech recognition not available on this device", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleVoiceCommand(String command) {
        Toast.makeText(getContext(), "Voice: " + command, Toast.LENGTH_SHORT).show();
        if (command.contains("pause")) {
            MusicManager.getInstance().pause();
        } else if (command.contains("play") || command.contains("resume")) {
            if (MusicManager.getInstance().getCurrentSong() != null && !MusicManager.getInstance().isPlaying()) {
                MusicManager.getInstance().togglePlayPause();
            } else if (!songList.isEmpty()) {
                MusicManager.getInstance().setPlaylist(songList, 0);
                NavHostFragment.findNavController(LibraryFragment.this)
                        .navigate(R.id.action_LibraryFragment_to_NowPlayingFragment);
            }
        } else if (command.contains("next") || command.contains("skip")) {
            MusicManager.getInstance().skipNext();
        } else if (command.contains("previous") || command.contains("back")) {
            MusicManager.getInstance().skipPrevious();
        } else {
            // Search song by spoken text and play
            for (int i = 0; i < songList.size(); i++) {
                Song song = songList.get(i);
                if (song.getTitle().toLowerCase().contains(command) ||
                        song.getArtist().toLowerCase().contains(command)) {
                    MusicManager.getInstance().setPlaylist(songList, i);
                    NavHostFragment.findNavController(LibraryFragment.this)
                            .navigate(R.id.action_LibraryFragment_to_NowPlayingFragment);
                    return;
                }
            }
            Toast.makeText(getContext(), "Song not found for: " + command, Toast.LENGTH_SHORT).show();
        }
    }

    private void filterSongs(String query) {
        displayedSongList.clear();
        if (query == null || query.trim().isEmpty()) {
            displayedSongList.addAll(songList);
        } else {
            String lowerQuery = query.toLowerCase().trim();
            for (Song song : songList) {
                if (song.getTitle().toLowerCase().contains(lowerQuery) ||
                        song.getArtist().toLowerCase().contains(lowerQuery)) {
                    displayedSongList.add(song);
                }
            }
        }
        songAdapter.updateList(displayedSongList);
    }

    private void checkPermissionAndLoadSongs() {
        String permission;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permission = Manifest.permission.READ_MEDIA_AUDIO;
        } else {
            permission = Manifest.permission.READ_EXTERNAL_STORAGE;
        }

        if (ContextCompat.checkSelfPermission(requireContext(), permission) == PackageManager.PERMISSION_GRANTED) {
            loadSongsFromDevice();
        } else {
            tvEmptyState.setVisibility(View.VISIBLE);
            btnGrantPermission.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
            searchView.setVisibility(View.GONE);
            btnVoiceSearch.setVisibility(View.GONE);
        }
    }

    private void requestMusicPermission() {
        String permission;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permission = Manifest.permission.READ_MEDIA_AUDIO;
        } else {
            permission = Manifest.permission.READ_EXTERNAL_STORAGE;
        }
        ActivityCompat.requestPermissions(requireActivity(), new String[]{permission}, PERMISSION_REQUEST_CODE);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadSongsFromDevice();
            } else {
                tvEmptyState.setVisibility(View.VISIBLE);
                btnGrantPermission.setVisibility(View.VISIBLE);
                recyclerView.setVisibility(View.GONE);
                searchView.setVisibility(View.GONE);
                btnVoiceSearch.setVisibility(View.GONE);
            }
        } else if (requestCode == AUDIO_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceSearch();
            } else {
                Toast.makeText(getContext(), "Audio permission required for voice search", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void loadSongsFromDevice() {
        songList.clear();
        Uri uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.ALBUM_ID
        };

        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0";

        try (Cursor cursor = requireContext().getContentResolver().query(uri, projection, selection, null, MediaStore.Audio.Media.TITLE + " ASC")) {
            if (cursor != null && cursor.moveToFirst()) {
                int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                int titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
                int artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
                int albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM);
                int durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
                int albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID);

                do {
                    long id = cursor.getLong(idColumn);
                    long albumId = cursor.getLong(albumIdColumn);
                    String title = cursor.getString(titleColumn);
                    String artist = cursor.getString(artistColumn);
                    String album = cursor.getString(albumColumn);
                    long duration = cursor.getLong(durationColumn);

                    Uri songUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);

                    songList.add(new Song(id, albumId, title, artist, album, duration, songUri.toString()));
                } while (cursor.moveToNext());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (songList.isEmpty()) {
            tvEmptyState.setText("No music files found on device.");
            tvEmptyState.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
            btnGrantPermission.setVisibility(View.GONE);
            searchView.setVisibility(View.GONE);
            btnVoiceSearch.setVisibility(View.GONE);
        } else {
            tvEmptyState.setVisibility(View.GONE);
            btnGrantPermission.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
            searchView.setVisibility(View.VISIBLE);
            btnVoiceSearch.setVisibility(View.VISIBLE);
            displayedSongList.clear();
            displayedSongList.addAll(songList);
            songAdapter.updateList(displayedSongList);

            if (MusicManager.getInstance().getPlaylist().isEmpty()) {
                MusicManager.getInstance().loadPlaylist(songList);
            }
            checkAudioPermissionAndStartVoiceSearchSilent();
        }
    }

    private void checkAudioPermissionAndStartVoiceSearchSilent() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            MusicManager.getInstance().startContinuousListening();
        } else {
            ActivityCompat.requestPermissions(requireActivity(), new String[]{Manifest.permission.RECORD_AUDIO}, AUDIO_PERMISSION_REQUEST_CODE);
        }
    }
}
