package com.example.musicplayer;

import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.example.musicplayer.databinding.ActivityMainBinding;
import com.google.android.material.snackbar.Snackbar;

public class MainActivity extends AppCompatActivity implements MusicManager.PlaybackListener {

    private AppBarConfiguration appBarConfiguration;
    private ActivityMainBinding binding;
    private NavController navController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        setSupportActionBar(binding.toolbar);

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment_content_main);

        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            appBarConfiguration = new AppBarConfiguration.Builder(navController.getGraph()).build();
            NavigationUI.setupActionBarWithNavController(this, navController, appBarConfiguration);
            navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
                if (destination.getId() == R.id.NowPlayingFragment) {
                    binding.includeMiniPlayer.getRoot().setVisibility(View.GONE);
                } else {
                    updateMiniPlayerUI(MusicManager.getInstance().getCurrentSong());
                }
            });
        }

        binding.fab.setOnClickListener(
                view -> Snackbar.make(view, "Replace with your own action", Snackbar.LENGTH_LONG)
                        .setAnchorView(R.id.fab)
                        .setAction("Action", null).show()
        );

        MusicManager.getInstance().addPlaybackListener(this);
        setupMiniPlayer();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        MusicManager.getInstance().removePlaybackListener(this);
    }

    private void setupMiniPlayer() {
        View miniPlayer = binding.includeMiniPlayer.getRoot();
        miniPlayer.setOnClickListener(v -> {
            if (navController != null && navController.getCurrentDestination() != null) {
                if (navController.getCurrentDestination().getId() == R.id.LibraryFragment) {
                    navController.navigate(R.id.action_LibraryFragment_to_NowPlayingFragment);
                }
            }
        });

        binding.includeMiniPlayer.btnMiniPlayPause.setOnClickListener(v -> {
            MusicManager.getInstance().togglePlayPause();
        });

        binding.includeMiniPlayer.btnMiniNext.setOnClickListener(v -> {
            MusicManager.getInstance().skipNext();
        });

        updateMiniPlayerUI(MusicManager.getInstance().getCurrentSong());
    }

    private void updateMiniPlayerUI(Song song) {
        View miniPlayer = binding.includeMiniPlayer.getRoot();
        if (navController != null && navController.getCurrentDestination() != null &&
                navController.getCurrentDestination().getId() == R.id.NowPlayingFragment) {
            miniPlayer.setVisibility(View.GONE);
            return;
        }

        if (song != null) {
            miniPlayer.setVisibility(View.VISIBLE);
            binding.includeMiniPlayer.tvMiniTitle.setText(song.getTitle());
            binding.includeMiniPlayer.tvMiniArtist.setText(song.getArtist());
            try {
                binding.includeMiniPlayer.ivMiniAlbumArt.setImageURI(song.getAlbumArtUri());
                if (binding.includeMiniPlayer.ivMiniAlbumArt.getDrawable() == null) {
                    binding.includeMiniPlayer.ivMiniAlbumArt.setImageResource(android.R.drawable.ic_menu_gallery);
                }
            } catch (Exception e) {
                binding.includeMiniPlayer.ivMiniAlbumArt.setImageResource(android.R.drawable.ic_menu_gallery);
            }
            boolean isPlaying = MusicManager.getInstance().isPlaying();
            binding.includeMiniPlayer.btnMiniPlayPause.setImageResource(
                    isPlaying ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play
            );
        } else {
            miniPlayer.setVisibility(View.GONE);
        }
    }

    @Override
    public void onSongChanged(Song song) {
        runOnUiThread(() -> updateMiniPlayerUI(song));
    }

    @Override
    public void onPlaybackStateChanged(boolean isPlaying) {
        runOnUiThread(() -> {
            Song song = MusicManager.getInstance().getCurrentSong();
            updateMiniPlayerUI(song);
        });
    }

    @Override
    public void onProgressChanged(int currentPosition, int duration) {
        // Handled in NowPlayingFragment
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_settings) {
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public boolean onSupportNavigateUp() {
        boolean handled = false;
        if (navController != null) {
            handled = NavigationUI.navigateUp(navController, appBarConfiguration);
        }
        return handled || super.onSupportNavigateUp();
    }
}