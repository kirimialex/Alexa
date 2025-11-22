// PlaylistDetailsActivity.java
package com.alexa.alexa.activity;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.alexa.alexa.R;
import com.alexa.alexa.activityAdapters.PlaylistDetailsSongsAdapter;
import com.alexa.alexa.manager.PlaylistManager;
import com.alexa.alexa.models.Playlist;
import com.alexa.alexa.models.SongItem;
import com.alexa.alexa.service.AudioService;
import com.alexa.alexa.utils.ToastUtils;

import java.util.ArrayList;
import java.util.List;

public class PlaylistDetailsActivity extends BaseActivity implements 
PlaylistDetailsSongsAdapter.OnSelectionChangeListener {

    private static final String TAG = "PlaylistDetailsActivity";

    // UI Components
    private ImageView playlistImage;
    private TextView playlistName;
    private TextView songCount;
    private TextView albumCount;
    private TextView songsCountText;
    private ProgressBar loadingProgress;
    private LinearLayout emptyState;
    private RecyclerView songsRecyclerView;
    private LinearLayout quickActionsBar;
    private LinearLayout selectionHeader;
    private TextView selectionCountText;
    private Button btnPlayNextSelected, btnAddToQueueSelected, btnDeleteSelected, btnCloseSelection;

    // Buttons
    private Button btnPlayAll;
    private Button btnShuffle;
    private Button btnAddToQueue;

    // Data
    private String playlistNameStr;
    private ArrayList<SongItem> playlistSongs;
    private PlaylistDetailsSongsAdapter songsAdapter;

    // Multi-selection
    private boolean isMultiSelectMode = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_playlist_details);

        Log.d(TAG, "Activity created");
        init();
    }

    private void init() {
        // Initialize UI components
        initializeUIComponents();

        // Get and process intent data
        if (!processIntentExtras()) {
            ToastUtils.showError(this, "Failed to load playlist");
            finish();
            return;
        }

        // Setup RecyclerView
        setupRecyclerView();

        // Setup button listeners
        setupButtonListeners();

        // Update UI with playlist data
        updatePlaylistUI();

        Log.d(TAG, "Initialization completed for playlist: " + playlistNameStr);
    }

    private void initializeUIComponents() {
        // Header section
        playlistImage = findViewById(R.id.playlist_details_image);
        playlistName = findViewById(R.id.playlist_details_name);
        songCount = findViewById(R.id.playlist_details_song_count);
        albumCount = findViewById(R.id.playlist_details_album_count);

        // Quick actions
        quickActionsBar = findViewById(R.id.quick_actions_bar);
        btnPlayAll = findViewById(R.id.btn_play_all);
        btnShuffle = findViewById(R.id.btn_shuffle);
        btnAddToQueue = findViewById(R.id.btn_add_to_queue);

        // Selection header
        selectionHeader = findViewById(R.id.selection_header);
        selectionCountText = findViewById(R.id.selection_count_text);
        btnPlayNextSelected = findViewById(R.id.option_play_next);
        btnAddToQueueSelected = findViewById(R.id.option_add_to_queue);
        btnDeleteSelected = findViewById(R.id.option_delete);
        btnCloseSelection = findViewById(R.id.option_close_selection);

        // Songs section
        songsCountText = findViewById(R.id.songs_count_text);
        loadingProgress = findViewById(R.id.loading_progress);
        emptyState = findViewById(R.id.empty_state);
        songsRecyclerView = findViewById(R.id.playlist_details_recyclerview);

        // Hide selection header initially
        if (selectionHeader != null) {
            selectionHeader.setVisibility(View.GONE);
        }
    }

    private boolean processIntentExtras() {
        Intent intent = getIntent();
        if (intent == null) {
            Log.e(TAG, "Intent is null");
            return false;
        }

        // Get playlist name from intent
        playlistNameStr = intent.getStringExtra("PLAYLIST_NAME");
        if (playlistNameStr == null) {
            Log.e(TAG, "PLAYLIST_NAME extra is null");
            // Try alternative key names
            playlistNameStr = intent.getStringExtra("playlist_name");
            playlistNameStr = intent.getStringExtra("playlistName");
            playlistNameStr = intent.getStringExtra("name");
        }

        if (playlistNameStr == null) {
            Log.e(TAG, "Could not find playlist name in intent extras");
            return false;
        }

        Log.d(TAG, "Playlist name from intent: " + playlistNameStr);

        // Get songs from intent
        playlistSongs = intent.getParcelableArrayListExtra("PLAYLIST_SONGS");
        if (playlistSongs == null) {
            Log.d(TAG, "PLAYLIST_SONGS is null, trying alternative keys");
            playlistSongs = intent.getParcelableArrayListExtra("playlist_songs");
            if (playlistSongs == null) {
                playlistSongs = intent.getParcelableArrayListExtra("songs");
            }
            if (playlistSongs == null) {
                playlistSongs = intent.getParcelableArrayListExtra("songList");
            }
        }

        // If still no songs from intent, try to load from PlaylistManager
        if (playlistSongs == null) {
            Log.d(TAG, "No songs from intent, loading from PlaylistManager");
            Playlist playlist = PlaylistManager.getInstance().getPlaylistByName(playlistNameStr);
            if (playlist != null && playlist.getSongs() != null) {
                playlistSongs = new ArrayList<>(playlist.getSongs());
                Log.d(TAG, "Loaded " + playlistSongs.size() + " songs from PlaylistManager");
            } else {
                Log.w(TAG, "No songs found for playlist in PlaylistManager either");
                playlistSongs = new ArrayList<>();
            }
        } else {
            Log.d(TAG, "Loaded " + playlistSongs.size() + " songs from intent");
        }

        return true;
    }

    private void setupRecyclerView() {
        if (songsRecyclerView == null) {
            Log.e(TAG, "Cannot setup RecyclerView - songsRecyclerView is null");
            return;
        }

        if (playlistSongs == null) {
            playlistSongs = new ArrayList<>();
        }

        // Setup RecyclerView
        songsRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        songsAdapter = new PlaylistDetailsSongsAdapter(this, playlistSongs);
        songsAdapter.setPlaylistName(playlistNameStr);
        songsAdapter.setOnSelectionChangeListener(this);
        songsRecyclerView.setAdapter(songsAdapter);

        // Set song click listener
        songsAdapter.setOnSongClickListener(new PlaylistDetailsSongsAdapter.OnSongClickListener() {
				@Override
				public void onSongClick(SongItem song, int position) {
					if (isMultiSelectMode) {
						songsAdapter.toggleSelection(song);
					} else {
						playSong(position);
					}
				}
			});

        // Set song long click listener for multi-selection
        songsAdapter.setOnSongLongClickListener(new PlaylistDetailsSongsAdapter.OnSongLongClickListener() {
				@Override
				public void onSongLongClick(SongItem song, int position) {
					if (!isMultiSelectMode) {
						startMultiSelectMode();
					}
					songsAdapter.toggleSelection(song);
				}
			});

        // Set song menu click listener
        songsAdapter.setOnSongMenuClickListener(new PlaylistDetailsSongsAdapter.OnSongMenuClickListener() {
				@Override
				public void onSongMenuClick(SongItem song, int position, View view) {
					showSongOptionsMenu(song, position, view);
				}
			});
    }

    private void setupButtonListeners() {
        // Quick action buttons
        if (btnPlayAll != null) {
            btnPlayAll.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						playAllSongs();
					}
				});
        }

        if (btnShuffle != null) {
            btnShuffle.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						shuffleSongs();
					}
				});
        }

        if (btnAddToQueue != null) {
            btnAddToQueue.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						addAllToQueue();
					}
				});
        }

        // Selection header buttons
        if (btnPlayNextSelected != null) {
            btnPlayNextSelected.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						playSelectedSongsNext();
					}
				});
        }

        if (btnAddToQueueSelected != null) {
            btnAddToQueueSelected.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						addSelectedToQueue();
					}
				});
        }

        if (btnDeleteSelected != null) {
            btnDeleteSelected.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						deleteSelectedSongs();
					}
				});
        }

        if (btnCloseSelection != null) {
            btnCloseSelection.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						endMultiSelectMode();
					}
				});
        }
    }

    private void updatePlaylistUI() {
        // Update playlist name
        if (playlistName != null) {
            playlistName.setText(playlistNameStr);
        }

        // Update song count
        int totalSongs = playlistSongs != null ? playlistSongs.size() : 0;
        if (songCount != null) {
            songCount.setText(totalSongs + " songs");
        }

        // Update album count (show duration for playlists)
        if (albumCount != null) {
            long totalDuration = calculateTotalDuration();
            String durationText = formatDuration(totalDuration);
            albumCount.setText(durationText);
        }

        // Update songs count text
        if (songsCountText != null) {
            songsCountText.setText(String.valueOf(totalSongs));
        }

        // Show/hide empty state
        if (emptyState != null && songsRecyclerView != null) {
            if (totalSongs == 0) {
                emptyState.setVisibility(View.VISIBLE);
                songsRecyclerView.setVisibility(View.GONE);
                if (quickActionsBar != null) {
                    quickActionsBar.setVisibility(View.GONE);
                }
            } else {
                emptyState.setVisibility(View.GONE);
                songsRecyclerView.setVisibility(View.VISIBLE);
                if (quickActionsBar != null && !isMultiSelectMode) {
                    quickActionsBar.setVisibility(View.VISIBLE);
                }
            }
        }

        // Update adapter
        if (songsAdapter != null) {
            songsAdapter.updateSongs(playlistSongs);
        }
    }

    // Multi-selection methods - FIXED VERSION
    private void startMultiSelectMode() {
        isMultiSelectMode = true;
        if (songsAdapter != null) {
            songsAdapter.enableMultiSelectMode();
        }

        // Show selection header, hide quick actions
        if (selectionHeader != null) {
            selectionHeader.setVisibility(View.VISIBLE);
        }
        if (quickActionsBar != null) {
            quickActionsBar.setVisibility(View.GONE);
        }

        // Update selection count
        updateSelectionHeader(0, 0);
    }

    private void endMultiSelectMode() {
        isMultiSelectMode = false;
        if (songsAdapter != null) {
            songsAdapter.disableMultiSelectMode();
        }

        // Hide selection header, show quick actions
        if (selectionHeader != null) {
            selectionHeader.setVisibility(View.GONE);
        }
        if (quickActionsBar != null) {
            quickActionsBar.setVisibility(View.VISIBLE);
        }
    }

    // Selection change listener
    @Override
    public void onSelectionChanged(int selectedCount, long totalDuration, List<SongItem> selectedSongs) {
        updateSelectionHeader(selectedCount, totalDuration);
    }

    @Override
    public void onSelectionModeChanged(boolean isMultiSelectMode) {
        this.isMultiSelectMode = isMultiSelectMode;
    }

    private void updateSelectionHeader(int selectedCount, long totalDuration) {
        if (selectionCountText != null) {
            selectionCountText.setText(selectedCount + " selected");
        }

        // Enable/disable buttons based on selection
        boolean hasSelection = selectedCount > 0;
        if (btnPlayNextSelected != null) btnPlayNextSelected.setEnabled(hasSelection);
        if (btnAddToQueueSelected != null) btnAddToQueueSelected.setEnabled(hasSelection);
        if (btnDeleteSelected != null) btnDeleteSelected.setEnabled(hasSelection);
    }

    // Action methods for selected songs
    private void playSelectedSongsNext() {
        if (songsAdapter == null) return;

        List<SongItem> selectedSongs = songsAdapter.getSelectedSongs();
        if (selectedSongs.isEmpty()) {
            ToastUtils.showShort(this, "No songs selected");
            return;
        }

        AudioService audioService = AudioService.getInstance();
        if (audioService != null) {
            for (SongItem song : selectedSongs) {
                audioService.addToQueue(song);
            }
            ToastUtils.showShort(this, "Added " + selectedSongs.size() + " songs to play next");
            endMultiSelectMode();
        } else {
            ToastUtils.showError(this, "Audio service not available");
        }
    }

    private void addSelectedToQueue() {
        if (songsAdapter == null) return;

        List<SongItem> selectedSongs = songsAdapter.getSelectedSongs();
        if (selectedSongs.isEmpty()) {
            ToastUtils.showShort(this, "No songs selected");
            return;
        }

        AudioService audioService = AudioService.getInstance();
        if (audioService != null) {
            for (SongItem song : selectedSongs) {
                audioService.addToQueue(song);
            }
            ToastUtils.showShort(this, "Added " + selectedSongs.size() + " songs to queue");
            endMultiSelectMode();
        } else {
            ToastUtils.showError(this, "Audio service not available");
        }
    }

    private void deleteSelectedSongs() {
        if (songsAdapter == null) return;

        List<SongItem> selectedSongs = songsAdapter.getSelectedSongs();
        if (selectedSongs.isEmpty()) {
            ToastUtils.showShort(this, "No songs selected");
            return;
        }

        PlaylistManager playlistManager = PlaylistManager.getInstance();
        for (SongItem song : selectedSongs) {
            playlistManager.removeSongFromPlaylist(playlistNameStr, song);
        }

        playlistSongs.removeAll(selectedSongs);
        updatePlaylistUI();
        ToastUtils.showShort(this, "Deleted " + selectedSongs.size() + " songs from playlist");
        endMultiSelectMode();
    }

    // Existing methods
    private long calculateTotalDuration() {
        if (playlistSongs == null) return 0;
        long total = 0;
        for (SongItem song : playlistSongs) {
            total += song.duration;
        }
        return total;
    }

    private String formatDuration(long durationMs) {
        if (durationMs <= 0) return "0:00";
        long seconds = durationMs / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;
        if (hours > 0) {
            return String.format("%d:%02d:%02d", hours, minutes % 60, seconds % 60);
        } else {
            return String.format("%d:%02d", minutes, seconds % 60);
        }
    }

    private void playSong(int position) {
        if (position < 0 || position >= playlistSongs.size()) {
            ToastUtils.showError(this, "Invalid song position");
            return;
        }
        SongItem selectedSong = playlistSongs.get(position);
        AudioService audioService = AudioService.getInstance();
        if (audioService != null) {
            audioService.playSong(selectedSong);
            ToastUtils.showShort(this, "Playing: " + selectedSong.getTitle());
        } else {
            ToastUtils.showError(this, "Audio service not available");
        }
    }

    private void playAllSongs() {
        if (playlistSongs == null || playlistSongs.isEmpty()) {
            ToastUtils.showError(this, "No songs to play");
            return;
        }
        AudioService audioService = AudioService.getInstance();
        if (audioService != null) {
            audioService.playSong(playlistSongs.get(0));
            for (int i = 1; i < playlistSongs.size(); i++) {
                audioService.addToQueue(playlistSongs.get(i));
            }
            ToastUtils.showShort(this, "Playing all " + playlistSongs.size() + " songs");
        } else {
            ToastUtils.showError(this, "Audio service not available");
        }
    }

    private void shuffleSongs() {
        if (playlistSongs == null || playlistSongs.isEmpty()) {
            ToastUtils.showError(this, "No songs to shuffle");
            return;
        }
        ArrayList<SongItem> shuffledSongs = new ArrayList<>(playlistSongs);
        java.util.Collections.shuffle(shuffledSongs);
        AudioService audioService = AudioService.getInstance();
        if (audioService != null) {
            audioService.playSong(shuffledSongs.get(0));
            for (int i = 1; i < shuffledSongs.size(); i++) {
                audioService.addToQueue(shuffledSongs.get(i));
            }
            ToastUtils.showShort(this, "Shuffling " + shuffledSongs.size() + " songs");
        } else {
            ToastUtils.showError(this, "Audio service not available");
        }
    }

    private void addAllToQueue() {
        if (playlistSongs == null || playlistSongs.isEmpty()) {
            ToastUtils.showError(this, "No songs to add to queue");
            return;
        }
        AudioService audioService = AudioService.getInstance();
        if (audioService != null) {
            for (SongItem song : playlistSongs) {
                audioService.addToQueue(song);
            }
            ToastUtils.showShort(this, "Added " + playlistSongs.size() + " songs to queue");
        } else {
            ToastUtils.showError(this, "Audio service not available");
        }
    }

    private void showSongOptionsMenu(final SongItem song, final int position, View view) {
        android.widget.PopupMenu popupMenu = new android.widget.PopupMenu(this, view);
        popupMenu.inflate(R.menu.song_options_menu);

        popupMenu.setOnMenuItemClickListener(new android.widget.PopupMenu.OnMenuItemClickListener() {
				@Override
				public boolean onMenuItemClick(android.view.MenuItem item) {
					switch (item.getItemId()) {
						case R.id.menu_play_next:
							AudioService audioService = AudioService.getInstance();
							if (audioService != null) {
								audioService.addToQueue(song);
								ToastUtils.showShort(PlaylistDetailsActivity.this, "Playing next: " + song.getTitle());
							}
							return true;
						case R.id.menu_add_to_playlist:
							ToastUtils.showInfo(PlaylistDetailsActivity.this, "Add to other playlist");
							return true;
						case R.id.menu_multi_select:
							if (!isMultiSelectMode) {
								startMultiSelectMode();
							}
							songsAdapter.toggleSelection(song);
							return true;
						case R.id.menu_delete:
							deleteSongFromPlaylist(song, position);
							return true;
						default:
							return false;
					}
				}
			});

        popupMenu.show();
    }

    private void deleteSongFromPlaylist(SongItem song, int position) {
        boolean success = PlaylistManager.getInstance().removeSongFromPlaylist(playlistNameStr, song);
        if (success) {
            if (position >= 0 && position < playlistSongs.size()) {
                playlistSongs.remove(position);
                updatePlaylistUI();
                ToastUtils.showShort(this, song.getTitle() + " removed from playlist");
            }
        } else {
            ToastUtils.showError(this, "Failed to remove " + song.getTitle());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (songsAdapter != null) {
            songsAdapter.notifyDataSetChanged();
        }
    }

    @Override
    public void onBackPressed() {
        if (isMultiSelectMode) {
            endMultiSelectMode();
        } else {
            super.onBackPressed();
        }
    }
}
