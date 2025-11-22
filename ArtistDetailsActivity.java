package com.alexa.alexa.activity;

import android.app.Activity;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.alexa.alexa.R;
import com.alexa.alexa.activityAdapters.ArtistsActivitySongsAdapter;
import com.alexa.alexa.library.SongLibrary;
import com.alexa.alexa.menu.AddMultipleToPlaylistDialog;
import com.alexa.alexa.models.ArtistItem;
import com.alexa.alexa.models.SongItem;
import com.alexa.alexa.service.AudioService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stable ArtistDetailsActivity with defensive intent processing and safe UI updates.
 */
public class ArtistDetailsActivity extends Activity {

    // UI Components
    private ImageView artistImage;
    private TextView artistName;
    private TextView songCount;
    private TextView albumCount;
    private TextView genreText;
    private TextView yearsText;
    private TextView songsCountText;
    private RecyclerView songsRecyclerView;
    private ProgressBar loadingProgress;
    private LinearLayout emptyState;
    private LinearLayout quickActionsBar;

    // Selection Header Components
    private View selectionHeader;
    private TextView selectionCountText;
    private TextView selectionDurationText;
    private ProgressBar selectionProgress;
    private Button btnPlayNext, btnAddToPlaylist, btnDelete, btnCloseSelection;

    // Buttons
    private Button btnPlayAll;
    private Button btnShuffle;
    private Button btnAddToQueue;

    // Adapter
    private ArtistsActivitySongsAdapter songsAdapter;

    // Data
    private ArtistItem artist;
    private List<SongItem> artistSongs = new ArrayList<SongItem>();

    // Intent extras keys
    public static final String EXTRA_ARTIST_ID = "artist_id";
    public static final String EXTRA_ARTIST_NAME = "artist_name";
    public static final String EXTRA_SONG_COUNT = "song_count";
    public static final String EXTRA_ALBUM_COUNT = "album_count";
    public static final String EXTRA_ARTIST_GENRE = "artist_genre";
    public static final String EXTRA_ARTIST_FIRST_YEAR = "artist_first_year";
    public static final String EXTRA_ARTIST_LAST_YEAR = "artist_last_year";

    // New safe data transfer extras
    public static final String EXTRA_SONG_IDS = "song_ids";
    public static final String EXTRA_SONG_TITLES = "song_titles";
    public static final String EXTRA_SONG_ARTISTS = "song_artists";
    public static final String EXTRA_SONG_ALBUMS = "song_albums";
    public static final String EXTRA_SONG_DURATIONS = "song_durations";
    public static final String EXTRA_SONG_PATHS = "song_paths";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_artist_details);

        initializeViews();
        setupSelectionHeader();
        setupRecyclerView();
        setupClickListeners();
        processIntentData();
        loadArtistData();
    }

    private void initializeViews() {
        artistImage = findViewById(R.id.artist_details_image);
        artistName = findViewById(R.id.artist_details_name);
        songCount = findViewById(R.id.artist_details_song_count);
        albumCount = findViewById(R.id.artist_details_album_count);
        genreText = findViewById(R.id.artist_details_genre);
        yearsText = findViewById(R.id.artist_details_years);
        songsCountText = findViewById(R.id.songs_count_text);
        songsRecyclerView = findViewById(R.id.artist_details_recyclerview);
        loadingProgress = findViewById(R.id.loading_progress);
        emptyState = findViewById(R.id.empty_state);
        quickActionsBar = findViewById(R.id.quick_actions_bar);

        btnPlayAll = findViewById(R.id.btn_play_all);
        btnShuffle = findViewById(R.id.btn_shuffle);
        btnAddToQueue = findViewById(R.id.btn_add_to_queue);
    }

    private void setupSelectionHeader() {
        // Initialize selection header components
        selectionHeader = findViewById(R.id.selection_header);
        selectionCountText = findViewById(R.id.selection_count_text);
        selectionDurationText = findViewById(R.id.selection_duration_text);
        selectionProgress = findViewById(R.id.selection_progress);

        btnPlayNext = findViewById(R.id.option_play_next);
        btnAddToPlaylist = findViewById(R.id.option_add_to_playlist);
        btnDelete = findViewById(R.id.option_delete);
        btnCloseSelection = findViewById(R.id.option_close_selection);

        // Set up selection action listeners
        if (btnPlayNext != null) {
            btnPlayNext.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						if (songsAdapter != null) {
							songsAdapter.addSelectedToQueue();
						}
					}
				});
        }

        if (btnAddToPlaylist != null) {
            btnAddToPlaylist.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						if (songsAdapter != null) {
							songsAdapter.addSelectedToPlaylist();
						}
					}
				});
        }

        if (btnDelete != null) {
            btnDelete.setOnClickListener(new View.OnClickListener() {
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
						if (songsAdapter != null) {
							songsAdapter.disableMultiSelectMode();
						}
					}
				});
        }

        // Ensure selection header is hidden by default
        hideSelectionHeader();
    }

    private void setupRecyclerView() {
        songsAdapter = new ArtistsActivitySongsAdapter(LayoutInflater.from(this));
        songsRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        songsRecyclerView.setAdapter(songsAdapter);

        songsAdapter.setOnItemClickListener(new ArtistsActivitySongsAdapter.OnItemClickListener() {
				@Override
				public void onItemClick(SongItem song, int position) {
					playSong(song);
				}

				@Override
				public void onItemLongClick(SongItem song, int position) {
					// Long press handled by adapter
				}
			});

        // Set up selection change listener
        songsAdapter.setOnSelectionChangeListener(new ArtistsActivitySongsAdapter.OnSelectionChangeListener() {
				@Override
				public void onSelectionChanged(int selectedCount, long totalDuration, List<SongItem> selectedSongs) {
					updateSelectionHeader(selectedCount, totalDuration);
				}

				@Override
				public void onSelectionModeChanged(boolean isMultiSelectMode) {
					if (isMultiSelectMode) {
						showSelectionHeader();
					} else {
						hideSelectionHeader();
					}
				}
			});
    }

    private void setupClickListeners() {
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

        if (artistImage != null) {
            artistImage.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						onBackPressed();
					}
				});
        }
    }

    private void processIntentData() {
        Bundle extras = getIntent() != null ? getIntent().getExtras() : null;
        if (extras == null) {
            showError("No artist data provided");
            return;
        }

        artist = new ArtistItem();
        artist.setId(extras.getInt(EXTRA_ARTIST_ID, -1));
        artist.setName(extras.getString(EXTRA_ARTIST_NAME, "Unknown Artist"));

        artist.setSongCount(extras.getInt(EXTRA_SONG_COUNT, 0));
        artist.setAlbumCount(extras.getInt(EXTRA_ALBUM_COUNT, 0));

        if (extras.containsKey(EXTRA_ARTIST_GENRE)) {
            artist.setGenre(extras.getString(EXTRA_ARTIST_GENRE));
        }
        if (extras.containsKey(EXTRA_ARTIST_FIRST_YEAR)) {
            artist.setFirstYear(extras.getInt(EXTRA_ARTIST_FIRST_YEAR, 0));
        }
        if (extras.containsKey(EXTRA_ARTIST_LAST_YEAR)) {
            artist.setLastYear(extras.getInt(EXTRA_ARTIST_LAST_YEAR, 0));
        }

        // Load songs from safe data transfer format
        loadSongsFromIntent(extras);
        updateArtistHeader();
    }

    private void loadSongsFromIntent(Bundle extras) {
        ArrayList<String> songIds = extras.getStringArrayList(EXTRA_SONG_IDS);
        ArrayList<String> songTitles = extras.getStringArrayList(EXTRA_SONG_TITLES);
        ArrayList<String> songArtists = extras.getStringArrayList(EXTRA_SONG_ARTISTS);
        ArrayList<String> songAlbums = extras.getStringArrayList(EXTRA_SONG_ALBUMS);
        ArrayList<String> songPaths = extras.getStringArrayList(EXTRA_SONG_PATHS);
        long[] songDurationsArray = extras.getLongArray(EXTRA_SONG_DURATIONS);

        if (songIds == null || songTitles == null) {
            return; // No songs provided or invalid data
        }

        artistSongs.clear();
        for (int i = 0; i < songIds.size(); i++) {
            SongItem song = new SongItem();
            song.setId(String.valueOf(songIds.get(i)));
            song.setTitle(i < songTitles.size() ? songTitles.get(i) : "Unknown");
            song.setArtist(i < songArtists.size() ? songArtists.get(i) : "Unknown");
            song.setAlbum(i < songAlbums.size() ? songAlbums.get(i) : "Unknown");
            song.setPath(i < songPaths.size() ? songPaths.get(i) : "");

            if (songDurationsArray != null && i < songDurationsArray.length) {
                song.setDuration(songDurationsArray[i]);
            }

            artistSongs.add(song);
        }

        artist.setSongList(artistSongs);
        updateSongsList();
    }

    private void updateArtistHeader() {
        if (artist == null) return;

        if (artistName != null) artistName.setText(artist.getName());

        if (songCount != null) songCount.setText(artist.getSongCount() + " songs");
        if (albumCount != null) albumCount.setText(artist.getAlbumCount() + " albums");

        if (genreText != null) {
            if (artist.getGenre() != null && !artist.getGenre().isEmpty()) {
                genreText.setText(artist.getGenre());
                genreText.setVisibility(View.VISIBLE);
            } else {
                genreText.setVisibility(View.GONE);
            }
        }

        String yearRange = getYearRange();
        if (yearsText != null) {
            if (!yearRange.isEmpty()) {
                yearsText.setText(yearRange);
                yearsText.setVisibility(View.VISIBLE);
            } else {
                yearsText.setVisibility(View.GONE);
            }
        }

        if (artistImage != null) {
            // Load thumbnail asynchronously to avoid memory issues
            loadArtistThumbnail();
        }
    }

    private void loadArtistThumbnail() {
        // Load thumbnail asynchronously to avoid blocking UI
        new Thread(new Runnable() {
				@Override
				public void run() {
					try {
						// Simulate loading artist thumbnail
						// In real implementation, load from storage or cache
						Thread.sleep(100);

						runOnUiThread(new Runnable() {
								@Override
								public void run() {
									artistImage.setImageResource(R.drawable.ic_artist_placeholder);
								}
							});
					} catch (InterruptedException e) {
						e.printStackTrace();
					}
				}
			}).start();
    }

    private String getYearRange() {
        if (artist == null) return "";
        if (artist.getFirstYear() > 0 && artist.getLastYear() > 0) {
            if (artist.getFirstYear() == artist.getLastYear()) {
                return String.valueOf(artist.getFirstYear());
            } else {
                return artist.getFirstYear() + " - " + artist.getLastYear();
            }
        } else if (artist.getFirstYear() > 0) {
            return String.valueOf(artist.getFirstYear());
        }
        return "";
    }

    private void loadArtistData() {
        // If we already have songs from intent, still try to refresh in background but do not block UI.
        if (artist == null || artist.getId() <= 0) {
            showError("Invalid artist");
            return;
        }

        // If songs already provided, try to refresh silently
        if (!artistSongs.isEmpty()) {
            return;
        }

        showLoading(true);

        SongLibrary.getInstance().getSongsByArtist(artist.getId(), new SongLibrary.ResultCallback<List<SongItem>>() {
				@Override
				public void onResult(final List<SongItem> songs) {
					runOnUiThread(new Runnable() {
							@Override
							public void run() {
								showLoading(false);

								if (songs != null && !songs.isEmpty()) {
									artistSongs = songs;
									artist.setSongList(songs);
									artist.setSongCount(songs.size());
									updateSongsList();
									updateArtistHeader();
								} else {
									showEmptyState(true);
								}
							}
						});
				}
			});
    }

    private void updateSongsList() {
        if (artistSongs == null || artistSongs.isEmpty()) {
            showEmptyState(true);
            return;
        }

        if (songsAdapter != null) {
            songsAdapter.update(artistSongs);
        }

        if (songsCountText != null) songsCountText.setText(String.valueOf(artistSongs.size()));

        if (songsRecyclerView != null) songsRecyclerView.setVisibility(View.VISIBLE);
        if (emptyState != null) emptyState.setVisibility(View.GONE);
        if (quickActionsBar != null) quickActionsBar.setVisibility(View.VISIBLE);
    }

    private void showLoading(boolean show) {
        if (loadingProgress != null) loadingProgress.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            if (songsRecyclerView != null) songsRecyclerView.setVisibility(View.GONE);
            if (emptyState != null) emptyState.setVisibility(View.GONE);
        }
    }

    private void showEmptyState(boolean show) {
        if (emptyState != null) emptyState.setVisibility(show ? View.VISIBLE : View.GONE);
        if (songsRecyclerView != null) songsRecyclerView.setVisibility(show ? View.GONE : View.VISIBLE);
        if (quickActionsBar != null) quickActionsBar.setVisibility(show ? View.GONE : View.VISIBLE);
    }

    private void showError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        finish();
    }

    // ===== Selection Header Methods =====
    private void showSelectionHeader() {
        if (selectionHeader != null) {
            selectionHeader.setVisibility(View.VISIBLE);
        }
        // Hide quick actions bar when in selection mode
        if (quickActionsBar != null) {
            quickActionsBar.setVisibility(View.GONE);
        }
        // Update selection header state
        updateSelectionHeader(songsAdapter != null ? songsAdapter.getSelectedCount() : 0, 0);
    }

    private void hideSelectionHeader() {
        if (selectionHeader != null) {
            selectionHeader.setVisibility(View.GONE);
        }
        // Show quick actions bar when not in selection mode (if we have songs)
        if (quickActionsBar != null && artistSongs != null && !artistSongs.isEmpty()) {
            quickActionsBar.setVisibility(View.VISIBLE);
        }
        // Reset selection header state
        resetSelectionHeader();
    }

    private void updateSelectionHeader(int selectedCount, long totalDuration) {
        if (selectionCountText != null) {
            selectionCountText.setText(selectedCount + " selected");
        }

        if (selectionDurationText != null) {
            selectionDurationText.setText(formatDuration(totalDuration));
        }

        // Enable/disable action buttons based on selection
        boolean hasSelection = selectedCount > 0;
        if (btnPlayNext != null) btnPlayNext.setEnabled(hasSelection);
        if (btnAddToPlaylist != null) btnAddToPlaylist.setEnabled(hasSelection);
        if (btnDelete != null) btnDelete.setEnabled(hasSelection);

        // Update button alpha/visibility based on selection state
        updateButtonStates(hasSelection);
    }

    private void resetSelectionHeader() {
        if (selectionCountText != null) {
            selectionCountText.setText("0 selected");
        }

        if (selectionDurationText != null) {
            selectionDurationText.setText("0:00");
        }

        // Reset all buttons to disabled state
        if (btnPlayNext != null) btnPlayNext.setEnabled(false);
        if (btnAddToPlaylist != null) btnAddToPlaylist.setEnabled(false);
        if (btnDelete != null) btnDelete.setEnabled(false);

        updateButtonStates(false);
    }

    private void updateButtonStates(boolean hasSelection) {
        float alpha = hasSelection ? 1.0f : 0.5f;

        if (btnPlayNext != null) {
            btnPlayNext.setAlpha(alpha);
        }
        if (btnAddToPlaylist != null) {
            btnAddToPlaylist.setAlpha(alpha);
        }
        if (btnDelete != null) {
            btnDelete.setAlpha(alpha);
        }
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

    // ===== Action Methods =====
    private void playSong(SongItem song) {
        if (song == null) return;
        AudioService.getInstance().playSong(song);
        showToast("Playing: " + (song.getTitle() != null ? song.getTitle() : "Unknown"));
    }

    private void playAllSongs() {
        if (artistSongs == null || artistSongs.isEmpty()) {
            showToast("No songs to play");
            return;
        }

        // AudioService.getInstance().playNow(artistSongs);
        showToast("Playing all songs by " + (artist != null ? artist.getName() : "artist"));
    }

    private void shuffleSongs() {
        if (artistSongs == null || artistSongs.isEmpty()) {
            showToast("No songs to shuffle");
            return;
        }

        List<SongItem> shuffledSongs = new ArrayList<SongItem>(artistSongs);
        Collections.shuffle(shuffledSongs);
        // AudioService.getInstance().playNow(shuffledSongs);
        showToast("Shuffling songs by " + (artist != null ? artist.getName() : "artist"));
    }

    private void addAllToQueue() {
        if (artistSongs == null || artistSongs.isEmpty()) {
            showToast("No songs to add to queue");
            return;
        }

        for (SongItem song : artistSongs) {
            if (song != null) AudioService.getInstance().addToQueue(song);
        }
        showToast("Added " + artistSongs.size() + " songs to queue");
    }

    private void addAllToPlaylist() {
        if (artistSongs == null || artistSongs.isEmpty()) {
            showToast("No songs to add to playlist");
            return;
        }

        AddMultipleToPlaylistDialog dialog = new AddMultipleToPlaylistDialog(this, artistSongs);
        dialog.show();
    }

    private void deleteSelectedSongs() {
        if (songsAdapter != null) {
            int selectedCount = songsAdapter.getSelectedCount();
            if (selectedCount > 0) {
                showDeleteConfirmationDialog(selectedCount);
            } else {
                showToast("No songs selected");
            }
        }
    }

    private void showDeleteConfirmationDialog(int selectedCount) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Delete Songs")
			.setMessage("Are you sure you want to delete " + selectedCount + " selected songs?")
			.setPositiveButton("Delete", new DialogInterface.OnClickListener() {
				@Override
				public void onClick(DialogInterface dialog, int which) {
					performDeleteSelectedSongs();
				}
			})
			.setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
				@Override
				public void onClick(DialogInterface dialog, int which) {
					dialog.dismiss();
				}
			})
			.show();
    }

    private void performDeleteSelectedSongs() {
        if (songsAdapter != null) {
            List<SongItem> selectedSongs = songsAdapter.getSelectedSongsList();
            // Implement your delete logic here
            // For now, just show a toast
            Toast.makeText(this, "Delete functionality for " + selectedSongs.size() + " songs", Toast.LENGTH_SHORT).show();
            songsAdapter.disableMultiSelectMode();
        }
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        // If in selection mode, exit selection mode first
        if (songsAdapter != null && songsAdapter.isMultiSelectMode()) {
            songsAdapter.disableMultiSelectMode();
            return; // Don't exit activity, just exit selection mode
        }
        super.onBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Ensure selection header is in correct state when returning to activity
        if (songsAdapter != null && songsAdapter.isMultiSelectMode()) {
            showSelectionHeader();
        } else {
            hideSelectionHeader();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Clear references to prevent memory leaks
        if (songsAdapter != null) {
            songsAdapter.cleanup();
        }
    }

    // ===== Public methods for external control =====
    public void enableMultiSelectMode() {
        if (songsAdapter != null) {
            songsAdapter.enableMultiSelectMode();
        }
    }

    public void disableMultiSelectMode() {
        if (songsAdapter != null) {
            songsAdapter.disableMultiSelectMode();
        }
    }

    public boolean isMultiSelectMode() {
        return songsAdapter != null && songsAdapter.isMultiSelectMode();
    }

    public void selectAllSongs() {
        if (songsAdapter != null) {
            songsAdapter.selectAll();
        }
    }

    public void clearSongSelection() {
        if (songsAdapter != null) {
            songsAdapter.clearSelection();
        }
    }

    public int getSelectedSongCount() {
        return songsAdapter != null ? songsAdapter.getSelectedCount() : 0;
    }
}
