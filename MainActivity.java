package com.alexa.alexa.activity;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.alexa.alexa.APEvents;
import com.alexa.alexa.App;
import com.alexa.alexa.Constants;
import com.alexa.alexa.R;
import com.alexa.alexa.SearchPanel;
import com.alexa.alexa.ThemeManager;
import com.alexa.alexa.adapters.SongListAdapter;
import com.alexa.alexa.manager.PlaylistManager;
import com.alexa.alexa.manager.QueueManager;
import com.alexa.alexa.menu.MainActOptions;
import com.alexa.alexa.menu.SongOptions;
import com.alexa.alexa.models.SongItem;
import com.alexa.alexa.service.AudioService;
import com.alexa.alexa.tabs.AlbumsTab;
import com.alexa.alexa.tabs.ArtistTab;
import com.alexa.alexa.tabs.FoldersTab;
import com.alexa.alexa.tabs.PlaylistsTab;
import com.alexa.alexa.tabs.SongsListTab;
import com.alexa.alexa.tabs.SongsQueueTab;
import com.alexa.alexa.utils.BitmapUtils;
import com.alexa.alexa.utils.EqualizerUtils;
import com.alexa.alexa.view.TintedImageView;
import com.alexa.alexa.view.tabview.TabView;
import com.google.gson.Gson;

import java.util.List;

/**
 * MainActivity - hosts tabs including PlaylistsTab. Listens to playlist updates broadcasts
 * and refreshes PlaylistsTab accordingly.
 */
public class MainActivity extends BaseActivity implements
AudioService.ConnectionListener,
APEvents.PlaybackStateListener,
APEvents.SongListUpdateListener,
SearchPanel.OnSearchResultItemClickListener {

    @Override
    public void onSongLoading(SongItem song) {
        // Handle song loading state
    }

    private AudioService aupod;
    private ImageView currentImage;

    private ListView list001;
    private SongListAdapter sAdaptor;
    private TextView currentsongTitle, currentsongArtist;
    private TintedImageView btnPlayPause;
    private TabView tabview;
    private SongsListTab songsTab;
    private ArtistTab artistTab;
    private AlbumsTab albumsTab;
    private PlaylistsTab playlistTab;
    private SongsQueueTab sqTab;
    private FoldersTab foldersTab;
    private SearchPanel searchPanel;
    private List<SongItem> songslist;
    private Handler handle = new Handler();
    private Gson gson;
    private QueueManager queueManager;
    private SharedPreferences sharedPreferences;

    private BroadcastReceiver playlistUpdateReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        App.get().setMainActivity(this);
        applyEdgeToEdge();
        setContentView(R.layout.activity_main);

        btnPlayPause = findView(R.id.activity_main_iv_playpause);
        currentsongTitle = findView(R.id.activity_main_tv_title);
        currentsongArtist = findView(R.id.activity_main_tv_artist);
        currentImage = findView(R.id.activity_main_iv_currentimage);

        gson = new Gson();
        queueManager = QueueManager.getInstance(this);
        sharedPreferences = getSharedPreferences(Constants.TAG_MAIN_ACTIVITY, MODE_PRIVATE);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
											  new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 123);
        }

        PlaylistManager.initialize(getApplicationContext());

        init();

        // Register BroadcastReceiver to listen for playlist updates
        playlistUpdateReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                String action = intent.getAction();
                if (Constants.ACTION_PLAYLIST_UPDATED.equals(action)) {
                    // refresh playlists tab
                    refreshPlaylistsTab();
                }
            }
        };
        IntentFilter filter = new IntentFilter(Constants.ACTION_PLAYLIST_UPDATED);
        registerReceiver(playlistUpdateReceiver, filter);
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
        currentsongTitle = findView(R.id.activity_main_tv_title);
        currentsongArtist = findView(R.id.activity_main_tv_artist);
        currentImage = findView(R.id.activity_main_iv_currentimage);
        btnPlayPause = findView(R.id.activity_main_iv_playpause);
        btnPlayPause.setBackgroundResource(R.drawable.ic_play);

        searchPanel = new SearchPanel(this, this);

        tabview = findView(R.id.activity_main_tabview1);
        songsTab = new SongsListTab(this);
        artistTab = new ArtistTab(this);
        albumsTab = new AlbumsTab(this);
        playlistTab = new PlaylistsTab(this);
        sqTab = new SongsQueueTab(this);
        foldersTab = new FoldersTab(this);

        tabview.addTab("QUEUE", sqTab);
        tabview.addTab("SONGS", songsTab);
        tabview.addTab("ARTIST", artistTab);
        tabview.addTab("ALBUMS", albumsTab);
        tabview.addTab("PLAYLIST", playlistTab);
        tabview.addTab("FOLDERS", foldersTab);

        tabview.showTab(1);
    }

    @Override
    public void onClick(View v) {
        switch (v.getId()) {
            case R.id.activity_main_btn_showsettings:
                new MainActOptions(this).show();
                break;
            case R.id.activity_main_btn_search:
                searchPanel.show(songslist);
                break;
            case R.id.activity_main_btn_shuffle:
                if (EqualizerUtils.hasEqualizer(this)) {
                    if (checkIsPlayer()) {
                        aupod.openEqualizerPanel(this);
                    }
                } else {
                    Toast.makeText(this, getString(R.string.no_eq), Toast.LENGTH_SHORT).show();
                }
                break;
            case R.id.activity_main_btn_all:
                // open VideoFilePickerActivity
                Intent i = new Intent(this, VideoFilePickerActivity.class);
                startActivity(i);
                return;
            case R.id.activity_main_btn_prev:
                if (aupod != null) aupod.playPrev();
                break;
            case R.id.activity_main_btn_playpause:
                if (aupod != null) aupod.playPause();
                break;
            case R.id.activity_main_btn_next:
                if (aupod != null) aupod.playNext();
                break;
        }
    }

    public void refreshPlaylistsTab() {
        if (playlistTab != null) {
            playlistTab.refreshData();
        } else {
            Log.e("MainActivity", "PlaylistsTab is not initialized");
        }
    }

    public void showFullPlayer(View v) {
        startActivity(new Intent(this, PlayerActivity.class));
    }

    @Override
    public void onAudioServiceConnect(AudioService service) {
        aupod = service;
        aupod.getSongsList();
        if (aupod.isPlaying()) {
            onPlaybackStart();
        }
    }

    @Override
    public void onSongsListUpdated(List<SongItem> list) {
        artistTab.refreshData();
        albumsTab.update(list);
        songslist = list;
        if (aupod != null) {
            SongItem si = aupod.getCurrentSong();
            if (si != null) {
                songsTab.setCurrent(si);
            }
        }
    }

    public AudioService getAudioService() {
        return aupod;
    }

    @Override
    public void onPlaybackStart() {
        handle.postDelayed(new Runnable() {
				@Override
				public void run() {
					btnPlayPause.setBackgroundResource(R.drawable.ic_pause);
					btnPlayPause.reset();
				}
			}, 10);
    }

    @Override
    public void onPlaybackPause() {
        handle.postDelayed(new Runnable() {
				@Override
				public void run() {
					btnPlayPause.setBackgroundResource(R.drawable.ic_play);
					btnPlayPause.reset();
				}
			}, 10);
    }

    @Override
    public void onPlaybackStop() {
        handle.postDelayed(new Runnable() {
				@Override
				public void run() {
					btnPlayPause.setBackgroundResource(R.drawable.ic_play);
					btnPlayPause.reset();
				}
			}, 10);
    }

    @Override
    public void onSongChanged(final SongItem si) {
        currentsongTitle.setText(si.getTitle());
        currentsongArtist.setText(si.getArtist());
        if (si.getThumbnail() != null) {
            currentImage.setBackgroundDrawable(new BitmapDrawable(si.getThumbnail()));
        } else {
            currentImage.setImageBitmap(BitmapUtils.tint(ctx.getResources(), R.drawable.cover_f, ThemeManager.getTheme().icon));
        }
        songsTab.setCurrent(si);
    }

    @Override
    public void onSearchResultItemClick(SongItem si) {
        new SongOptions(this, si).show();
    }

    void unsubscribe() {
        APEvents.getInstance().removePlaybackEventListener(this);
        APEvents.getInstance().removeSongsListUpdateListener(this);
    }

    @Override
    protected void onPause() {
        unsubscribe();
        super.onPause();
    }

    @Override
    public void onResume() {
        super.onResume();
        APEvents.getInstance().addPlaybackEventListener(this);
        APEvents.getInstance().addSongsListUpdateListener(this);
        AudioService.connect(this, this);
        applyAccentColor();
    }

    public SongsListTab getSongsListTab() {
        if (songsTab == null) Log.w("MainActivity", "SongsListTab not initialized");
        return songsTab;
    }

    public ArtistTab getArtistsTab() {
        if (artistTab == null) Log.w("MainActivity", "ArtistsTab not initialized");
        return artistTab;
    }

    public AlbumsTab getAlbumsTab() {
        if (albumsTab == null) Log.w("MainActivity", "AlbumsTab not initialized");
        return albumsTab;
    }

    public SongsQueueTab getSongsQueueTab() {
        if (sqTab == null) Log.w("MainActivity", "SongsQueueTab not initialized");
        return sqTab;
    }

    public PlaylistsTab getPlayListTab() {
        if (playlistTab == null) Log.w("MainActivity", "PlayListTab not initialized");
        return playlistTab;
    }

    private boolean checkIsPlayer() {
        if (aupod == null) {
            EqualizerUtils.notifyNoSessionId(this);
            return false;
        }
        boolean isPlayer = aupod.isPlaying();
        if (!isPlayer) {
            EqualizerUtils.notifyNoSessionId(this);
        }
        return isPlayer;
    }

    @Override
    protected void onDestroy() {
        unsubscribe();
        try {
            if (playlistUpdateReceiver != null) unregisterReceiver(playlistUpdateReceiver);
        } catch (Exception e) {
            // ignore
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
    }

    private void applyAccentColor() {
        SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
        int accentColor = prefs.getInt(Constants.PREF_ACCENT_COLOR, R.color.white);
        getWindow().getDecorView().setBackgroundColor(accentColor);
    }
}
