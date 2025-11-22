package com.alexa.alexa.activity;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import com.alexa.alexa.APEvents;
import com.alexa.alexa.App;
import com.alexa.alexa.Constants;
import com.alexa.alexa.R;
import com.alexa.alexa.VideoSearch;
import com.alexa.alexa.activityAdapters.VideoFilePickerActivityAdapter;
import com.alexa.alexa.manager.PlaylistManager;
import com.alexa.alexa.menu.PlaylistUpdateDialog;
import com.alexa.alexa.menu.VideoFilePickerDialog;
import com.alexa.alexa.menu.VideoOptions;
import com.alexa.alexa.models.Playlist;
import com.alexa.alexa.models.SongItem;
import com.alexa.alexa.models.VideoItem;
import com.alexa.alexa.queue.SongsQueueAdapter;
import com.alexa.alexa.service.AudioService;
import com.alexa.alexa.utils.BitmapUtils;
import com.alexa.alexa.utils.FastBlur;
import com.alexa.alexa.view.TintedImageView;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * VideoFilePickerActivity - full implementation with playlist integration.
 * Broadcasts playlist updates so other UI (e.g., PlaylistsTab) can refresh.
 */
public class VideoFilePickerActivity extends BaseActivity
implements VideoFilePickerActivityAdapter.OnVideoOptionsListener,
AudioService.ConnectionListener,
APEvents.PlaybackStateListener,
APEvents.SongListUpdateListener,
VideoSearch.OnSearchResultItemClickListener,
View.OnClickListener
{

	@Override
	public void onSongLoading(SongItem song)
	{

	}

    private VideoSearch searchPanel;
    private SongsQueueAdapter sqAdapter;

    private ListView videoListView;
    private VideoFilePickerActivityAdapter adapter;
    private List<VideoItem> videoItems = new ArrayList<VideoItem>();
    private int currentSortOption = Constants.DEFAULT_SORT_OPTION;

    private AudioService audioService;
    private VideoItem selectedVideo;

    private SharedPreferences sharedPrefs;
    private Handler handle;

    private ArrayList<SongItem> songQueue = new ArrayList<SongItem>();
    private List<Playlist> playlists;
    private ArrayList<SongItem> songList = new ArrayList<SongItem>();

    // mini player UI
    private TextView currentTitle, currentArtist;
    private TextView trackTimeCurrent, trackTimeDuration;
    private LinearLayout art2Background;
    private ImageView currentArt;
    private TintedImageView playpauseIcon;
    private SeekBar seeker;
    private Runnable seekerTick;
    private boolean seektouch;

    // file browser helpers
    private ArrayList<String> videoPaths = new ArrayList<String>();
    private ArrayList<String> selectedVideos = new ArrayList<String>();
    private int selectedIndex = 0;

    // Multi-selection views
    private LinearLayout selectionHeader;
    private TextView selectionCountText;
    private TextView selectionDurationText;
    private View playNextOption;
    private View addToPlaylistOption;
    private View deleteOption;
    private View closeSelectionOption;
    private boolean isMultiSelectEnabled = false;

    public VideoFilePickerActivity() {
        // default ctor
    }

	public int getCurrentSortOption()
	{

		return currentSortOption;
	}

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
		applyEdgeToEdge();
        setContentView(R.layout.activity_video_file_picker);

        sharedPrefs = getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE);
        currentSortOption = sharedPrefs.getInt(Constants.PREF_SORT_OPTION, Constants.DEFAULT_SORT_OPTION);

        handle = new Handler();

        // Ensure PlaylistManager initialized
        PlaylistManager.initialize(this);

        init();
    }
	private void applyEdgeToEdge() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            // Make content appear under status and navigation bars
            getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            );

            // Set transparent bars
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            getWindow().setNavigationBarColor(Color.TRANSPARENT);
        }
    }

    @Override
    protected void onThemeApplied(boolean isDarkTheme, int accentColor) {
        super.onThemeApplied(isDarkTheme, accentColor);

        // Adjust padding for system bars
        adjustForSystemBars();
    }

    private void adjustForSystemBars() {
        View rootView = findViewById(android.R.id.content);
        if (rootView != null) {
            // Add padding to account for status bar and navigation bar
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                rootView.setPadding(
                    rootView.getPaddingLeft(),
                    getStatusBarHeight(),
                    rootView.getPaddingRight(),
                    getNavigationBarHeight()
                );
            }
        }
    }

    private int getStatusBarHeight() {
        int result = 0;
        int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resourceId > 0) {
            result = getResources().getDimensionPixelSize(resourceId);
        }
        return result;
    }

    private int getNavigationBarHeight() {
        int result = 0;
        int resourceId = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        if (resourceId > 0) {
            result = getResources().getDimensionPixelSize(resourceId);
        }
        return result;
    }

    private void init() {
        // mini player views
        currentTitle = findViewById(R.id.auplayer_tv_title);
        currentArtist = findViewById(R.id.auplayer_tv_artist);
        art2Background = findViewById(R.id.aupalyer_iv_art2_background);
        currentArt = findViewById(R.id.auplayer_iv_art);
        playpauseIcon = findViewById(R.id.auplayer_btn_playpause);
        seeker = findViewById(R.id.aupalyer_seeker);
        trackTimeCurrent = findViewById(R.id.auplayer_currentpos);
        trackTimeDuration = findViewById(R.id.auplayer_duration);

        // Initialize selection header
        initSelectionHeader();

        // Search + listeners
        searchPanel = new VideoSearch(this, this);
        findViewById(R.id.activity_main_btn_search).setOnClickListener(this);
        findViewById(R.id.auplayer_btn_playpause).setOnClickListener(this);
        findViewById(R.id.auplayer_btn_prev).setOnClickListener(this);
        findViewById(R.id.auplayer_btn_next).setOnClickListener(this);
        findViewById(R.id.auplayer_btn_options).setOnClickListener(this);
        findViewById(R.id.auplayer_btn_back).setOnClickListener(this);

        videoListView = findViewById(R.id.list_view_list1);
        adapter = new VideoFilePickerActivityAdapter(this, videoItems, this, new VideoFilePickerActivityAdapter.OnVideoClickListener() {
				@Override
				public void onVideoClicked(int position) {
					showVideoOptionsDialog(position, videoListView);
				}
			});

        // Set multi-select listener
        adapter.setOnMultiSelectListener(new VideoFilePickerActivityAdapter.OnMultiSelectListener() {
				@Override
				public void onMultiSelectStarted() {
					isMultiSelectEnabled = true;
					showSelectionHeader();
				}

				@Override
				public void onSelectionChanged(int selectedCount) {
					updateSelectionHeader();
					if (selectedCount == 0) {
						clearMultiSelection();
					}
				}

				@Override
				public void onMultiSelectEnded() {
					// Handle any cleanup when multi-select ends
				}
			});

        videoListView.setAdapter(adapter);

        seeker.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
				@Override
				public void onProgressChanged(SeekBar seekBar, int pos, boolean fromUser) {
					if (audioService != null && fromUser && seektouch) {
						audioService.seekTo(pos);
						trackTimeCurrent.setText(formatTime(pos));
					}
				}
				@Override
				public void onStartTrackingTouch(SeekBar seekBar) {
					stopSeeker();
					seektouch = true;
				}
				@Override
				public void onStopTrackingTouch(SeekBar seekBar) {
					seektouch = false;
					if (audioService != null && audioService.isPlaying()) {
						startSeeker();
					}
				}
			});

        seekerTick = new Runnable() {
            @Override
            public void run() {
                if (audioService != null) {
                    int pos = audioService.getCurrentPosition();
                    try {
                        seeker.setProgress(pos);
                        trackTimeCurrent.setText(formatTime(pos));
                    } catch (Exception e) {
                        // ignore
                    }
                    handle.postDelayed(this, 1000);
                }
            }
        };

        // Load list passed in or query storage
        ArrayList<String> existingList = getIntent().getStringArrayListExtra("videoList");
        if (existingList != null) {
            videoPaths.addAll(existingList);
            selectedIndex = getIntent().getIntExtra("videoIndex", 0);
        } else {
            loadVideoFiles();
        }

        loadVideos();
    }

    private void initSelectionHeader() {
        selectionHeader = findViewById(R.id.selection_header);
        selectionCountText = findViewById(R.id.selection_count_text);
        selectionDurationText = findViewById(R.id.selection_duration_text);
        playNextOption = findViewById(R.id.option_play_next);
        addToPlaylistOption = findViewById(R.id.option_add_to_playlist);
        deleteOption = findViewById(R.id.option_delete);
        closeSelectionOption = findViewById(R.id.option_close_selection);

        // Initially hide the selection header
        hideSelectionHeader();

        playNextOption.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					List<VideoItem> selectedVideos = adapter.getSelectedVideos();
					for (VideoItem video : selectedVideos) {
						queueVideoAsAudio(video);
					}
					clearMultiSelection();
					Toast.makeText(VideoFilePickerActivity.this, "Added " + selectedVideos.size() + " videos to queue", Toast.LENGTH_SHORT).show();
				}
			});

        addToPlaylistOption.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					final List<VideoItem> selectedVideos = adapter.getSelectedVideos();
					if (selectedVideos != null && !selectedVideos.isEmpty()) {
						showPlaylistSelectionDialogForMultiple(selectedVideos);
					}
				}
			});

        deleteOption.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					final List<VideoItem> selectedVideos = adapter.getSelectedVideos();
					if (selectedVideos != null && !selectedVideos.isEmpty()) {
						confirmDeleteMultipleVideos(selectedVideos);
					}
				}
			});

        closeSelectionOption.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					clearMultiSelection();
				}
			});
    }

    private void showSelectionHeader() {
        if (selectionHeader != null) {
            selectionHeader.setVisibility(View.VISIBLE);
        }
    }

    private void hideSelectionHeader() {
        if (selectionHeader != null) {
            selectionHeader.setVisibility(View.GONE);
        }
    }

    private void updateSelectionHeader() {
        if (selectionCountText != null && selectionDurationText != null) {
            int selectedCount = adapter.getSelectedCount();
            long totalDuration = 0;

            List<VideoItem> selected = adapter.getSelectedVideos();
            if (selected != null) {
                for (VideoItem video : selected) {
                    totalDuration += video.getDuration();
                }
            }

            String durationText = formatDuration(totalDuration);
            selectionCountText.setText(selectedCount + " selected");
            selectionDurationText.setText(durationText);
        }
    }

    private void clearMultiSelection() {
        isMultiSelectEnabled = false;
        adapter.enableMultiSelect(false);
        adapter.clearSelection();
        hideSelectionHeader();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadVideos();
        APEvents.getInstance().addPlaybackEventListener(this);
        AudioService.connect(this, this);
    }

    @Override
    protected void onPause() {
        stopSeeker();
        APEvents.getInstance().removePlaybackEventListener(this);
        super.onPause();
    }

    private void loadVideoFiles() {
        videoPaths.clear();
        String[] projection = {
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATA
        };

        Cursor cursor = getContentResolver().query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection, null, null, MediaStore.Video.Media.DATE_ADDED + " DESC");

        if (cursor != null) {
            int pathColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA);
            while (cursor.moveToNext()) {
                String path = cursor.getString(pathColumn);
                videoPaths.add(path);
            }
            cursor.close();
        }
    }

    private boolean checkStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
                return false;
            }
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == 1) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadVideos();
            } else {
                Toast.makeText(this, "Permission needed to access videos", Toast.LENGTH_SHORT).show();
            }
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    private void loadVideos() {
        if (!checkStoragePermission()) return;

        videoItems.clear();
        ContentResolver contentResolver = getContentResolver();
        Uri videoUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;

        String[] projection = {
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.ARTIST,
            MediaStore.Video.Media.ALBUM,
            MediaStore.Video.Media.RESOLUTION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        };

        Cursor cursor = contentResolver.query(videoUri, projection, null, null, getSortOrder());
        if (cursor != null) {
            try {
                int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int pathColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA);
                int titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE);
                int displayNameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                int durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION);
                int sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE);
                int dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED);
                int dateModifiedColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED);
                int mimeTypeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE);
                int artistColumn = cursor.getColumnIndex(MediaStore.Video.Media.ARTIST);
                int albumColumn = cursor.getColumnIndex(MediaStore.Video.Media.ALBUM);
                int resolutionColumn = cursor.getColumnIndex(MediaStore.Video.Media.RESOLUTION);
                int widthColumn = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH);
                int heightColumn = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT);

                while (cursor.moveToNext()) {
                    try {
                        String id = cursor.getString(idColumn);
                        String path = cursor.getString(pathColumn);
                        String title = cursor.getString(titleColumn);
                        long duration = cursor.getLong(durationColumn);
                        long size = cursor.getLong(sizeColumn);
                        long dateAdded = cursor.getLong(dateAddedColumn) * 1000L;

                        VideoItem item = new VideoItem(id, title, path,
													   cursor.getString(mimeTypeColumn), duration, size, dateAdded);

                        String displayName = cursor.getString(displayNameColumn);
                        if (displayName != null) item.setDisplayName(displayName);

                        long dateModified = cursor.getLong(dateModifiedColumn);
                        if (dateModified > 0) item.setDateModified(dateModified * 1000L);

                        if (artistColumn >= 0) {
                            String artist = cursor.getString(artistColumn);
                            if (artist != null && !artist.isEmpty()) item.setArtist(artist);
                        }

                        if (albumColumn >= 0) {
                            String album = cursor.getString(albumColumn);
                            if (album != null && !album.isEmpty()) item.setAlbum(album);
                        }

                        if (widthColumn >= 0 && heightColumn >= 0) {
                            int width = cursor.getInt(widthColumn);
                            int height = cursor.getInt(heightColumn);
                            if (width > 0 && height > 0) {
                                item.setWidth(width);
                                item.setHeight(height);
                            }
                        }

                        if (resolutionColumn >= 0 && (item.getWidth() == 0 || item.getHeight() == 0)) {
                            String resolution = cursor.getString(resolutionColumn);
                            if (resolution != null && resolution.contains("x")) {
                                try {
                                    String[] dims = resolution.split("x");
                                    if (dims.length == 2) {
                                        item.setWidth(Integer.parseInt(dims[0].trim()));
                                        item.setHeight(Integer.parseInt(dims[1].trim()));
                                    }
                                } catch (NumberFormatException e) {
                                    // ignore
                                }
                            }
                        }

                        if (item.getMimeType() == null || item.getMimeType().isEmpty()) {
                            detectMimeTypeFromPath(item);
                        }

                        File videoFile = new File(path);
                        if (videoFile.exists()) {
                            long actualSize = videoFile.length();
                            if (actualSize > 0 && actualSize != size) item.setSize(actualSize);

                            long lastModified = videoFile.lastModified();
                            if (lastModified > 0 && lastModified != item.getDateModified()) {
                                item.setDateModified(lastModified);
                            }
                        }

                        videoItems.add(item);
                    } catch (Exception e) {
                        Log.e(Constants.TAG_VIDEO_PICKER, "Error loading one video item", e);
                    }
                }
            } catch (Exception e) {
                Log.e(Constants.TAG_VIDEO_PICKER, "Error iterating video cursor", e);
            } finally {
                cursor.close();
            }
        }
        sortVideos();
    }

    private void detectMimeTypeFromPath(VideoItem videoItem) {
        if (videoItem.getPath() == null) return;
        String path = videoItem.getPath().toLowerCase();
        if (path.endsWith(".mp4") || path.endsWith(".m4v")) {
            videoItem.setMimeType("video/mp4");
        } else if (path.endsWith(".mkv")) {
            videoItem.setMimeType("video/x-matroska");
        } else if (path.endsWith(".avi")) {
            videoItem.setMimeType("video/x-msvideo");
        } else if (path.endsWith(".mov")) {
            videoItem.setMimeType("video/quicktime");
        } else if (path.endsWith(".wmv")) {
            videoItem.setMimeType("video/x-ms-wmv");
        } else if (path.endsWith(".flv")) {
            videoItem.setMimeType("video/x-flv");
        } else if (path.endsWith(".webm")) {
            videoItem.setMimeType("video/webm");
        } else if (path.endsWith(".3gp")) {
            videoItem.setMimeType("video/3gpp");
        } else if (path.endsWith(".ts")) {
            videoItem.setMimeType("video/mp2t");
        } else {
            videoItem.setMimeType("video/*");
        }
    }  public void setSortOption(int sortOption) {
        currentSortOption = sortOption;
        sharedPrefs.edit().putInt(Constants.PREF_SORT_OPTION, sortOption).apply();
        sortVideos();
    }

    private String getSortOrder() {
        switch (currentSortOption) {
            case R.id.menu_sort_name_asc:
                return MediaStore.Video.Media.TITLE + " ASC";
            case R.id.menu_sort_name_desc:
                return MediaStore.Video.Media.TITLE + " DESC";
            case R.id.menu_sort_date_asc:
                return MediaStore.Video.Media.DATE_ADDED + " ASC";
            case R.id.menu_sort_date_desc:
                return MediaStore.Video.Media.DATE_ADDED + " DESC";
            case R.id.menu_sort_size_asc:
                return MediaStore.Video.Media.SIZE + " ASC";
            case R.id.menu_sort_size_desc:
                return MediaStore.Video.Media.SIZE + " DESC";
            case R.id.menu_sort_duration_asc:
                return MediaStore.Video.Media.DURATION + " ASC";
            case R.id.menu_sort_duration_desc:
                return MediaStore.Video.Media.DURATION + " DESC";
            default:
                return MediaStore.Video.Media.TITLE + " ASC";
        }
    }

    private void sortVideos() {
        Comparator<VideoItem> comparator = null;
        switch (currentSortOption) {
            case R.id.menu_sort_name_asc:
                comparator = new NameAscendingComparator();
                break;
            case R.id.menu_sort_name_desc:
                comparator = new NameDescendingComparator();
                break;
            case R.id.menu_sort_date_asc:
                comparator = new DateAscendingComparator();
                break;
            case R.id.menu_sort_date_desc:
                comparator = new DateDescendingComparator();
                break;
            case R.id.menu_sort_size_asc:
                comparator = new SizeAscendingComparator();
                break;
            case R.id.menu_sort_size_desc:
                comparator = new SizeDescendingComparator();
                break;
            case R.id.menu_sort_duration_asc:
                comparator = new DurationAscendingComparator();
                break;
            case R.id.menu_sort_duration_desc:
                comparator = new DurationDescendingComparator();
                break;
        }
        if (comparator != null) {
            Collections.sort(videoItems, comparator);
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    public void onOptionsClicked(int position, View anchorView) {
        showVideoOptionsDialog(position, anchorView);
    }

    public void showVideoOptionsDialog(final int position, View anchorView) {
        final VideoItem videoItem = videoItems.get(position);
        selectedVideo = videoItem;
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(videoItem.getTitle());
        String[] options = {"Play", "Queue as Audio", "Add to Playlist", "Share", "Delete", "Details"};
        builder.setItems(options, new DialogInterface.OnClickListener() {
				@Override
				public void onClick(DialogInterface dialog, int which) {
					switch (which) {
						case 0:
							playVideo(position);
							break;
						case 1:
							queueVideoAsAudio(videoItem);
							break;
						case 2:
							showPlaylistSelectionDialog(videoItem);
							break;
						case 3:
							shareVideo(position);
							break;
						case 4:
							confirmDeleteVideo(position);
							break;
						case 5:
							showVideoDetails(position);
							break;
					}
				}
			});
        builder.create().show();
    }

    private void showPlaylistSelectionDialog(final VideoItem video) {
        final List<Playlist> playlists = PlaylistManager.getInstance().getPlaylists();
        if (playlists.isEmpty()) {
            showCreatePlaylistDialog(video);
            return;
        }
        String[] playlistNames = new String[playlists.size() + 1];
        for (int i = 0; i < playlists.size(); i++) playlistNames[i] = playlists.get(i).getName();
        playlistNames[playlists.size()] = "Create New Playlist";

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add to Playlist");
        builder.setItems(playlistNames, new DialogInterface.OnClickListener() {
				@Override
				public void onClick(DialogInterface dialog, int which) {
					if (which == playlists.size()) {
						showCreatePlaylistDialog(video);
					} else {
						Playlist selected = playlists.get(which);
						addVideoToPlaylist(video, selected.getName());
					}
				}
			});
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showCreatePlaylistDialog(final VideoItem video) {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("Enter playlist name");

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Create New Playlist");
        builder.setView(input);
        builder.setPositiveButton("Create", new DialogInterface.OnClickListener() {
				@Override
				public void onClick(DialogInterface dialog, int which) {
					String playlistName = input.getText().toString().trim();
					if (!playlistName.isEmpty()) {
						Playlist newPlaylist = PlaylistManager.getInstance().createPlaylist(playlistName);
						if (newPlaylist != null) {
							addVideoToPlaylist(video, newPlaylist.getName());
						} else {
							Toast.makeText(VideoFilePickerActivity.this, "Failed to create playlist", Toast.LENGTH_SHORT).show();
						}
					}
				}
			});
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void addVideoToPlaylist(VideoItem video, String playlistName) {
        boolean success = PlaylistManager.getInstance().addVideoToPlaylist(playlistName, video);
        if (success) {
            // Broadcast a playlist update so UI components (MainActivity / PlaylistsTab) refresh
            Intent intent = new Intent(Constants.ACTION_PLAYLIST_UPDATED);
            intent.putExtra("playlist_name", playlistName);
            sendBroadcast(intent);

            Toast.makeText(this, "Video added to " + playlistName, Toast.LENGTH_SHORT).show();

            // Optionally show a small follow-up dialog offering to open the playlist
            PlaylistUpdateDialog dlg = new PlaylistUpdateDialog(this, playlistName);
            dlg.show();
        } else {
            Toast.makeText(this, "Failed to add video to playlist", Toast.LENGTH_SHORT).show();
        }
    }

    // Multiple videos methods
    private void showPlaylistSelectionDialogForMultiple(final List<VideoItem> videos) {
        final List<Playlist> playlists = PlaylistManager.getInstance().getPlaylists();
        if (playlists.isEmpty()) {
            showCreatePlaylistDialogForMultiple(videos);
            return;
        }

        String[] playlistNames = new String[playlists.size() + 1];
        for (int i = 0; i < playlists.size(); i++) playlistNames[i] = playlists.get(i).getName();
        playlistNames[playlists.size()] = "Create New Playlist";

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add " + videos.size() + " videos to playlist");
        builder.setItems(playlistNames, new DialogInterface.OnClickListener() {
				@Override
				public void onClick(DialogInterface dialog, int which) {
					if (which == playlists.size()) {
						showCreatePlaylistDialogForMultiple(videos);
					} else {
						Playlist selected = playlists.get(which);
						addMultipleVideosToPlaylist(videos, selected.getName());
					}
				}
			});
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showCreatePlaylistDialogForMultiple(final List<VideoItem> videos) {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("Enter playlist name");

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Create New Playlist");
        builder.setView(input);
        builder.setPositiveButton("Create", new DialogInterface.OnClickListener() {
				@Override
				public void onClick(DialogInterface dialog, int which) {
					String playlistName = input.getText().toString().trim();
					if (!playlistName.isEmpty()) {
						Playlist newPlaylist = PlaylistManager.getInstance().createPlaylist(playlistName);
						if (newPlaylist != null) {
							addMultipleVideosToPlaylist(videos, newPlaylist.getName());
						} else {
							Toast.makeText(VideoFilePickerActivity.this, "Failed to create playlist", Toast.LENGTH_SHORT).show();
						}
					}
				}
			});
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void addMultipleVideosToPlaylist(List<VideoItem> videos, String playlistName) {
        int successCount = 0;
        for (VideoItem video : videos) {
            boolean success = PlaylistManager.getInstance().addVideoToPlaylist(playlistName, video);
            if (success) successCount++;
        }

        // Broadcast playlist update
        Intent intent = new Intent(Constants.ACTION_PLAYLIST_UPDATED);
        intent.putExtra("playlist_name", playlistName);
        sendBroadcast(intent);

        Toast.makeText(this, "Added " + successCount + " videos to " + playlistName, Toast.LENGTH_SHORT).show();
        clearMultiSelection();
    }

    private void confirmDeleteMultipleVideos(final List<VideoItem> videos) {
        new AlertDialog.Builder(this)
            .setTitle("Delete Videos")
            .setMessage("Are you sure you want to delete " + videos.size() + " videos?")
            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int which) {
                    deleteMultipleVideos(videos);
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void deleteMultipleVideos(List<VideoItem> videos) {
        int successCount = 0;
        for (VideoItem video : videos) {
            File f = new File(video.getPath());
            if (f.delete()) {
                getContentResolver().delete(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
											MediaStore.Video.Media.DATA + "=?", new String[]{video.getPath()});
                videoItems.remove(video);
                successCount++;
            }
        }

        adapter.notifyDataSetChanged();
        Toast.makeText(this, "Deleted " + successCount + " videos", Toast.LENGTH_SHORT).show();
        clearMultiSelection();
    }

    public void queueVideoAsAudio(final VideoItem videoItem) {
        if (videoItem == null) {
            Toast.makeText(this, "Invalid video", Toast.LENGTH_SHORT).show();
            return;
        }

        final SongItem song = new SongItem();
        song.setTitle(videoItem.getTitle() != null ? videoItem.getTitle() : new File(videoItem.getPath()).getName());
        song.setPath(videoItem.getPath());
        song.setArtist("Video Audio");
        song.setAlbum("Video Queue");
        song.setDuration(videoItem.getDuration());
        song.setSize(videoItem.getSize());
        song.setDateAdded(videoItem.getDateAdded());
        song.setVideo(true);
        song.setId(String.valueOf(song.getPath() != null ? song.getPath().hashCode() : System.currentTimeMillis()));
        song.setQueued(true);

        AudioService.getInstance().addToQueue(song);
        Toast.makeText(this, "Added to audio queue", Toast.LENGTH_SHORT).show();
    }

    private void playVideo(int position) {
        if (videoItems == null || videoItems.isEmpty() || position < 0 || position >= videoItems.size()) {
            Toast.makeText(this, "Invalid video selection", Toast.LENGTH_SHORT).show();
            return;
        }
        ArrayList<String> videoPaths = new ArrayList<String>();
        for (VideoItem item : videoItems) {
            if (item != null && item.getPath() != null) {
                videoPaths.add(item.getPath());
            }
        }
        if (videoPaths.isEmpty()) {
            Toast.makeText(this, "No videos available to play", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putStringArrayListExtra("videoList", videoPaths);
        intent.putExtra("videoIndex", position);
        startActivity(intent);
    }

    private void shareVideo(int position) {
        VideoItem videoItem = videoItems.get(position);
        Uri videoUri = Uri.parse(videoItem.getPath());

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("video/*");
        shareIntent.putExtra(Intent.EXTRA_STREAM, videoUri);
        startActivity(Intent.createChooser(shareIntent, "Share Video"));
    }

    private void confirmDeleteVideo(final int position) {
        new AlertDialog.Builder(this)
            .setTitle("Delete Video")
            .setMessage("Are you sure you want to delete this video?")
            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int which) {
                    deleteVideo(position);
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void deleteVideo(int position) {
        VideoItem videoItem = videoItems.get(position);
        File f = new File(videoItem.getPath());
        if (f.delete()) {
            getContentResolver().delete(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                                        MediaStore.Video.Media.DATA + "=?", new String[]{videoItem.getPath()});
            videoItems.remove(position);
            adapter.notifyDataSetChanged();
            Toast.makeText(this, "Video deleted", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Failed to delete video", Toast.LENGTH_SHORT).show();
        }
    }

    public void showVideoDetails(int position) {
        VideoItem videoItem = videoItems.get(position);
        String details = "Title: " + videoItem.getTitle() + "\n" +
            "Path: " + videoItem.getPath() + "\n" +
            "Size: " + formatSize(videoItem.getSize()) + "\n" +
            "Duration: " + formatDuration(videoItem.getDuration()) + "\n" +
            "Date Added: " + formatDate(videoItem.getDateAdded());
        new AlertDialog.Builder(this)
            .setTitle("Video Details")
            .setMessage(details)
            .setPositiveButton("OK", null)
            .show();
    }

    public void showOptionsDialog() {
        if (selectedVideo != null) {
            VideoFilePickerDialog dialog = new VideoFilePickerDialog(this);
            dialog.show();
        }
    }

    public void playSelectedVideo() {
        if (selectedVideo != null) {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.parse(selectedVideo.getPath()), "video/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        }
    }

    public void shareSelectedVideo() {
        if (selectedVideo != null) {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("video/*");
            shareIntent.putExtra(Intent.EXTRA_STREAM, Uri.parse(selectedVideo.getPath()));
            startActivity(Intent.createChooser(shareIntent, "Share Video"));
        }
    }

    public void deleteSelectedVideo() {
        if (selectedVideo != null) {
            new AlertDialog.Builder(this)
                .setTitle("Delete Video")
                .setMessage("Are you sure you want to delete " + selectedVideo.getTitle() + "?")
                .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        File file = new File(selectedVideo.getPath());
                        if (file.delete()) {
                            getContentResolver().delete(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                                                        MediaStore.Video.Media.DATA + "=?", new String[]{selectedVideo.getPath()});
                            int position = videoItems.indexOf(selectedVideo);
                            if (position >= 0) {
                                videoItems.remove(position);
                                adapter.notifyDataSetChanged();
                            }
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
        }
    }

    private void updateInfo() {
        if (audioService == null) return;
        final SongItem si = audioService.getCurrentSong();
        if (si == null) return;

        currentTitle.setText(si.getTitle());
        currentArtist.setText(si.getArtist());

        if (si.getThumbnail() != null) {
            currentArt.setImageBitmap(si.getThumbnail());
            setLargeArt(si.getThumbnail());
        } else {
            App.runInBackground(new Runnable() {
					@Override
					public void run() {
						final Bitmap bmp = BitmapUtils.tint(getResources(), R.drawable.cover_f, com.alexa.alexa.ThemeManager.getTheme().icon);
						if (bmp != null) {
							handle.post(new Runnable() {
									@Override
									public void run() {
										currentArt.setImageBitmap(bmp);
									}
								});
						}
					}
				});
            setLargeArt(BitmapFactory.decodeResource(getResources(), R.drawable.fill));
        }

        if (audioService.isPlaying()) {
            playpauseIcon.setBackgroundResource(R.drawable.ic_pause);
        } else {
            playpauseIcon.setBackgroundResource(R.drawable.ic_play);
        }

        int pos = audioService.getCurrentPosition();
        trackTimeDuration.setText(formatTime((int) si.getDuration()));
        trackTimeCurrent.setText(formatTime(pos));
        seeker.setMax((int) si.getDuration());
        seeker.setProgress(pos);
    }

    private void setLargeArt(final Bitmap bmp) {
        art2Background.setBackgroundDrawable(new BitmapDrawable(bmp));
        App.runInBackground(new Runnable() {
				@Override
				public void run() {
					final Bitmap img = FastBlur.fastblur(bmp, 0.2f, 3);
					if (img != null) {
						App.runInUiThread(new Runnable() {
								@Override
								public void run() {
									art2Background.setBackgroundDrawable(new BitmapDrawable(img));
								}
							});
					}
				}
			});
    }

    private void startSeeker() {
        stopSeeker();
        handle.postDelayed(seekerTick, 0);
    }

    private void stopSeeker() {
        handle.removeCallbacks(seekerTick);
    }

    private String formatTime(int time) {
        int hrs = (time / (1000 * 60 * 60)) % 60;
        int min = (time / (1000 * 60)) % 60;
        int sec = (time / 1000) % 60;
        if (hrs == 0) {
            return d(min) + ":" + d(sec);
        }
        return d(hrs) + ":" + d(min) + ":" + d(sec);
    }

    private String d(int t) {
        if (t < 10) return "0" + t;
        return "" + t;
    }

    @Override
    public void onAudioServiceConnect(AudioService service) {
        audioService = service;
    }

    @Override
    public void onPlaybackStart() {
        playpauseIcon.setBackgroundResourceAndReset(R.drawable.ic_pause);
        startSeeker();
    }

    @Override
    public void onPlaybackPause() {
        playpauseIcon.setBackgroundResourceAndReset(R.drawable.ic_play);
        stopSeeker();
    }

    @Override
    public void onPlaybackStop() {
        updateInfo();
        playpauseIcon.setBackgroundResourceAndReset(R.drawable.ic_play);
        stopSeeker();
    }

    @Override
    public void onSongChanged(SongItem newsong) {
        updateInfo();
    }

    @Override
    public void onSearchResultItemClick(VideoItem video) {
        new VideoOptions(this, video).show();
    }

    @Override
    public void onSongsListUpdated(List<SongItem> ulist) {
        // no-op or implement if video activity needs song list updates
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        switch (id) {
            case R.id.auplayer_btn_playpause:
                if (audioService != null) audioService.playPause();
                break;
            case R.id.auplayer_btn_next:
                if (audioService != null) audioService.playNext();
                break;
            case R.id.auplayer_btn_prev:
                if (audioService != null) audioService.playPrev();
                break;
            case R.id.auplayer_btn_back:
                finish();
                break;
            case R.id.activity_main_btn_search:
                searchPanel.show(videoItems);
                break;
            case R.id.auplayer_btn_options:
                new VideoFilePickerDialog(this).show();
                break;
        }
    }

    private String formatSize(long size) {
        if (size <= 0) return "0 B";
        final String[] units = new String[]{"B", "KB", "MB", "GB", "TB"};
        int digitGroups = (int) (Math.log10(size) / Math.log10(1024));
        return String.format("%.1f %s", size / Math.pow(1024, digitGroups), units[digitGroups]);
    }

    private String formatDuration(long duration) {
        if (duration <= 0) return "0:00";
        duration /= 1000;
        long minutes = duration / 60;
        long seconds = duration % 60;
        return String.format("%d:%02d", minutes, seconds);
    }

    private String formatDate(long dateMs) {
        if (dateMs <= 0) return "Unknown";
        java.text.DateFormat df = java.text.DateFormat.getDateInstance();
        return df.format(new java.util.Date(dateMs));
    }

    // Comparators
    private class NameAscendingComparator implements Comparator<VideoItem> {
        public int compare(VideoItem v1, VideoItem v2) {
            return v1.getTitle().compareToIgnoreCase(v2.getTitle());
        }
    }
    private class NameDescendingComparator implements Comparator<VideoItem> {
        public int compare(VideoItem v1, VideoItem v2) {
            return v2.getTitle().compareToIgnoreCase(v1.getTitle());
        }
    }
    private class DateAscendingComparator implements Comparator<VideoItem> {
        public int compare(VideoItem v1, VideoItem v2) {
            return Long.compare(v1.getDateAdded(), v2.getDateAdded());
        }
    }
    private class DateDescendingComparator implements Comparator<VideoItem> {
        public int compare(VideoItem v1, VideoItem v2) {
            return Long.compare(v2.getDateAdded(), v1.getDateAdded());
        }
    }
    private class SizeAscendingComparator implements Comparator<VideoItem> {
        public int compare(VideoItem v1, VideoItem v2) {
            return Long.compare(v1.getSize(), v2.getSize());
        }
    }
    private class SizeDescendingComparator implements Comparator<VideoItem> {
        public int compare(VideoItem v1, VideoItem v2) {
            return Long.compare(v2.getSize(), v1.getSize());
        }
    }
    private class DurationAscendingComparator implements Comparator<VideoItem> {
        public int compare(VideoItem v1, VideoItem v2) {
            return Long.compare(v1.getDuration(), v2.getDuration());
        }
    }
    private class DurationDescendingComparator implements Comparator<VideoItem> {
        public int compare(VideoItem v1, VideoItem v2) {
            return Long.compare(v2.getDuration(), v1.getDuration());
        }
    }
}
