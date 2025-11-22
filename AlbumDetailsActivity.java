package com.alexa.alexa.activity;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.alexa.alexa.R;
import com.alexa.alexa.activityAdapters.AlbumDetailsSongsAdapter;
import com.alexa.alexa.library.SongLibrary;
import com.alexa.alexa.menu.AddMultipleToPlaylistDialog;
import com.alexa.alexa.models.AlbumItem;
import com.alexa.alexa.models.SongItem;
import com.alexa.alexa.service.AudioService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stable AlbumDetailsActivity with multi-selection support and safe data handling
 */
public class AlbumDetailsActivity extends Activity {

    // UI Components
    private ImageView albumImage;
    private TextView albumName;
    private TextView songCount;
    private TextView albumCount;
    private TextView artistCount;
    private TextView songsCountText;
    private RecyclerView songsRecyclerView;
    private ProgressBar loadingProgress;
    private LinearLayout emptyState;
    private LinearLayout quickActionsBar;

    // Buttons
    private Button btnPlayAll;
    private Button btnShuffle;
    private Button btnAddToQueue;

    // Adapter
    private AlbumDetailsSongsAdapter songsAdapter;

    // Data
    private AlbumItem album;
    private List<SongItem> albumSongs = new ArrayList<SongItem>();

    // Intent extras keys
    public static final String EXTRA_ALBUM_NAME = "albumName";
    public static final String EXTRA_SONG_COUNT = "song_count";
    public static final String EXTRA_ALBUM_COUNT = "album_count";
    public static final String EXTRA_ARTIST_COUNT = "artist_count";
    public static final String EXTRA_SONG_LIST = "songList";

    // Safe data transfer extras
    public static final String EXTRA_SONG_IDS = "song_ids";
    public static final String EXTRA_SONG_TITLES = "song_titles";
    public static final String EXTRA_SONG_ARTISTS = "song_artists";
    public static final String EXTRA_SONG_ALBUMS = "song_albums";
    public static final String EXTRA_SONG_DURATIONS = "song_durations";
    public static final String EXTRA_SONG_PATHS = "song_paths";

    // Handler for UI updates
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_album_details);

        initializeViews();
        setupRecyclerView();
        setupClickListeners();
        processIntentData();
        loadAlbumData();
    }

    private void initializeViews() {
        albumImage = findViewById(R.id.album_details_image);
        albumName = findViewById(R.id.album_details_name);
        songCount = findViewById(R.id.album_details_song_count);
        albumCount = findViewById(R.id.album_details_album_count);
        artistCount = findViewById(R.id.album_details_artist_count);
        songsCountText = findViewById(R.id.songs_count_text);
        songsRecyclerView = findViewById(R.id.album_details_recyclerview);
        loadingProgress = findViewById(R.id.loading_progress);
        emptyState = findViewById(R.id.empty_state);
        quickActionsBar = findViewById(R.id.quick_actions_bar);

        btnPlayAll = findViewById(R.id.btn_play_all);
        btnShuffle = findViewById(R.id.btn_shuffle);
        btnAddToQueue = findViewById(R.id.btn_add_to_queue);
    }

    private void setupRecyclerView() {
        songsAdapter = new AlbumDetailsSongsAdapter(LayoutInflater.from(this));
        songsRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        songsRecyclerView.setAdapter(songsAdapter);

        songsAdapter.setOnItemClickListener(new AlbumDetailsSongsAdapter.OnItemClickListener() {
				@Override
				public void onItemClick(SongItem song, int position) {
					playSong(song);
				}

				@Override
				public void onItemLongClick(SongItem song, int position) {
					// Long press handled by adapter
				}
			});

        // Set up multi-selection listener
        songsAdapter.setOnSelectionChangeListener(new AlbumDetailsSongsAdapter.OnSelectionChangeListener() {
				@Override
				public void onSelectionChanged(int selectedCount, long totalDuration, List<SongItem> selectedSongs) {
					updateSelectionUI(selectedCount, totalDuration);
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

        if (albumImage != null) {
            albumImage.setOnClickListener(new View.OnClickListener() {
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
            showError("No album data provided");
            return;
        }

        album = new AlbumItem(
            extras.getString(EXTRA_ALBUM_NAME, "Unknown Album"),
            new ArrayList<SongItem>(),
            R.drawable.cover_f
        );

        album.setSongCount(extras.getInt(EXTRA_SONG_COUNT, 0));
        album.setAlbumCount(extras.getInt(EXTRA_ALBUM_COUNT, 1));
        album.setArtistCount(extras.getInt(EXTRA_ARTIST_COUNT, 0));

        // Load songs from safe data transfer format first
        if (!loadSongsFromSafeIntent(extras)) {
            // Fallback to parcelable list
            loadSongsFromParcelable(extras);
        }

        updateAlbumHeader();
    }

    private boolean loadSongsFromSafeIntent(Bundle extras) {
        ArrayList<String> songIds = extras.getStringArrayList(EXTRA_SONG_IDS);
        ArrayList<String> songTitles = extras.getStringArrayList(EXTRA_SONG_TITLES);

        if (songIds == null || songTitles == null) {
            return false;
        }

        albumSongs.clear();
        ArrayList<String> songArtists = extras.getStringArrayList(EXTRA_SONG_ARTISTS);
        ArrayList<String> songAlbums = extras.getStringArrayList(EXTRA_SONG_ALBUMS);
        ArrayList<String> songPaths = extras.getStringArrayList(EXTRA_SONG_PATHS);
        long[] songDurationsArray = extras.getLongArray(EXTRA_SONG_DURATIONS);

        for (int i = 0; i < songIds.size(); i++) {
            SongItem song = new SongItem();
            song.setId(Long.parseLong(songIds.get(i)));
            song.setTitle(i < songTitles.size() ? songTitles.get(i) : "Unknown");
            song.setArtist(i < songArtists.size() ? songArtists.get(i) : "Unknown");
            song.setAlbum(i < songAlbums.size() ? songAlbums.get(i) : "Unknown");
            song.setPath(i < songPaths.size() ? songPaths.get(i) : "");

            if (songDurationsArray != null && i < songDurationsArray.length) {
                song.setDuration(songDurationsArray[i]);
            }

            albumSongs.add(song);
        }

        album.setSongList(albumSongs);
        updateSongsList();
        return true;
    }

    private void loadSongsFromParcelable(Bundle extras) {
        ArrayList<SongItem> songsFromIntent = extras.getParcelableArrayList(EXTRA_SONG_LIST);
        if (songsFromIntent != null && !songsFromIntent.isEmpty()) {
            albumSongs = songsFromIntent;
            album.setSongList(albumSongs);
            updateSongsList();
        }
    }

    private void updateAlbumHeader() {
        if (album == null) return;

        if (albumName != null) albumName.setText(album.getAlbumName());
        if (songCount != null) songCount.setText(album.getSongCount() + " songs");
        if (albumCount != null) albumCount.setText(album.getAlbumCount() + " albums");
        if (artistCount != null) artistCount.setText(album.getArtistCount() + " artists");

        if (albumImage != null) {
            loadAlbumThumbnail();
        }
    }

    private void loadAlbumThumbnail() {
        // Load thumbnail asynchronously
        new Thread(new Runnable() {
				@Override
				public void run() {
					try {
						// Try to get thumbnail from first song
						Bitmap thumbnail = null;
						if (albumSongs != null && !albumSongs.isEmpty()) {
							SongItem firstSong = albumSongs.get(0);
							if (firstSong != null) {
								thumbnail = firstSong.getThumbnail();
							}
						}

						final Bitmap finalThumbnail = thumbnail;
						uiHandler.post(new Runnable() {
								@Override
								public void run() {
									if (finalThumbnail != null) {
										albumImage.setImageBitmap(finalThumbnail);
									} else {
										albumImage.setImageResource(R.drawable.cover_f);
									}
								}
							});
					} catch (Exception e) {
						e.printStackTrace();
						uiHandler.post(new Runnable() {
								@Override
								public void run() {
									albumImage.setImageResource(R.drawable.cover_f);
								}
							});
					}
				}
			}).start();
    }

    private void loadAlbumData() {
        if (album == null) {
            showError("Invalid album");
            return;
        }

        // If songs already provided, no need to reload
        if (!albumSongs.isEmpty()) {
            return;
        }

        showLoading(true);
//SongLibrary.getInstance().getSongsByArtist(album);
        // In a real implementation, you might want to load by album name
    /*    SongLibrary.getInstance().getInstance()(new SongLibrary.ResultCallback<List<SongItem>>() {
				@Override
				public void onResult(final List<SongItem> allSongs) {
					uiHandler.post(new Runnable() {
							@Override
							public void run() {
								showLoading(false);

								if (allSongs != null && !allSongs.isEmpty()) {
									// Filter songs for this album
									List<SongItem> albumSongsFiltered = new ArrayList<SongItem>();
									for (SongItem song : allSongs) {
										if (song != null && album.getAlbumName().equals(song.getAlbum())) {
											albumSongsFiltered.add(song);
										}
									}

									albumSongs = albumSongsFiltered;
									album.setSongList(albumSongs);
									updateSongsList();
									updateAlbumHeader();
								} else {
									showEmptyState(true);
								}
							}
						});
				}
			});*/
    }

    private void updateSongsList() {
        if (albumSongs == null || albumSongs.isEmpty()) {
            showEmptyState(true);
            return;
        }

        if (songsAdapter != null) {
            songsAdapter.update(albumSongs);
        }

        if (songsCountText != null) songsCountText.setText(String.valueOf(albumSongs.size()));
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

    // ===== Selection UI Methods =====
    private void showSelectionHeader() {
        // You can implement a selection header similar to the main tab if needed
        // For now, we'll just show a toast
        Toast.makeText(this, "Selection mode enabled", Toast.LENGTH_SHORT).show();
    }

    private void hideSelectionHeader() {
        // Hide selection UI
        Toast.makeText(this, "Selection mode disabled", Toast.LENGTH_SHORT).show();
    }

    private void updateSelectionUI(int selectedCount, long totalDuration) {
        // Update any selection UI elements
        // For example, you could show a snackbar or update the title
        if (selectedCount > 0) {
            setTitle(selectedCount + " songs selected");
        } else {
            setTitle(album != null ? album.getAlbumName() : "Album Details");
        }
    }

    // ===== Action Methods =====
    private void playSong(SongItem song) {
        if (song == null) return;
        AudioService.getInstance().playSong(song);
        showToast("Playing: " + (song.getTitle() != null ? song.getTitle() : "Unknown"));
    }

    private void playAllSongs() {
        if (albumSongs == null || albumSongs.isEmpty()) {
            showToast("No songs to play");
            return;
        }

        // AudioService.getInstance().playNow(albumSongs);
        showToast("Playing all songs from " + (album != null ? album.getAlbumName() : "album"));
    }

    private void shuffleSongs() {
        if (albumSongs == null || albumSongs.isEmpty()) {
            showToast("No songs to shuffle");
            return;
        }

        List<SongItem> shuffledSongs = new ArrayList<SongItem>(albumSongs);
        Collections.shuffle(shuffledSongs);
        // AudioService.getInstance().playNow(shuffledSongs);
        showToast("Shuffling songs from " + (album != null ? album.getAlbumName() : "album"));
    }

    private void addAllToQueue() {
        if (albumSongs == null || albumSongs.isEmpty()) {
            showToast("No songs to add to queue");
            return;
        }

        for (SongItem song : albumSongs) {
            if (song != null) AudioService.getInstance().addToQueue(song);
        }
        showToast("Added " + albumSongs.size() + " songs to queue");
    }

    private void addAllToPlaylist() {
        if (albumSongs == null || albumSongs.isEmpty()) {
            showToast("No songs to add to playlist");
            return;
        }

        AddMultipleToPlaylistDialog dialog = new AddMultipleToPlaylistDialog(this, albumSongs);
        dialog.show();
    }

    // Public method to trigger playlist addition from selection
    public void addSelectedToPlaylist() {
        if (songsAdapter != null) {
            songsAdapter.addSelectedToPlaylist();
        }
    }

    // Public method to add selected songs to queue
    public void addSelectedToQueue() {
        if (songsAdapter != null) {
            songsAdapter.addSelectedToQueue();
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
        } else {
            super.onBackPressed();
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
}
