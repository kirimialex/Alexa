package com.alexa.alexa.activity;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;
import androidx.annotation.Nullable;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.alexa.alexa.APEvents;
import com.alexa.alexa.App;
import com.alexa.alexa.Constants;
import com.alexa.alexa.R;
import com.alexa.alexa.manager.CrossfadeManager;
import com.alexa.alexa.manager.QueueManager;
import com.alexa.alexa.menu.CurrentSongOptions;
import com.alexa.alexa.models.CrossfadeConfig;
import com.alexa.alexa.models.SongItem;
import com.alexa.alexa.queue.SongTouchHelperCallback;
import com.alexa.alexa.queue.SongsQueueAdapter;
import com.alexa.alexa.service.AudioService;
import com.alexa.alexa.utils.BitmapUtils;
import com.alexa.alexa.utils.FastBlur;
import com.alexa.alexa.view.TintedImageView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PlayerActivity extends BaseActivity implements
AudioService.ConnectionListener,
APEvents.PlaybackStateListener,
APEvents.SongListUpdateListener,
QueueManager.QueueListener,
View.OnClickListener,
CompoundButton.OnCheckedChangeListener,
SurfaceHolder.Callback
{

	private SurfaceView nextSurfaceView;

	private SurfaceHolder nextSurfaceHolder;

	

	@Override
	public void onSongLoading(SongItem song)
	{

	}


    private static final String TAG = "PlayerActivity";

    // Video scaling modes
    private static final int SCALE_MODE_FIT = 0;
    private static final int SCALE_MODE_FILL = 1;
    private static final int SCALE_MODE_STRETCH = 2;
    private static final int SCALE_MODE_ZOOM = 3;
    private static final int SCALE_MODE_ORIGINAL = 4;
    private static final int SCALE_MODE_CENTER_CROP = 5;

    // UI Components
    private FrameLayout videoSurfaceContainer;
    private SurfaceView surfaceView;
    private SurfaceHolder surfaceHolder;
    private LinearLayout videoOverlayControls;
    private TextView gestureFeedback;
    private LinearLayout art2Background;
    private ImageView currentArt;
    private TextView currentTitle;
    private TextView currentArtist;
    private ImageView btnSkipForward;
    private ImageView btnSkipBackward;
    private SeekBar seeker;
    private TextView trackTimeCurrent;
    private TextView trackTimeDuration;
    private TextView remainingDurationView;
    private TintedImageView btnPlayPause;
    private TintedImageView btnVideoPlayPause;
    private LinearLayout btnPrev, btnNext, btnShuffle, btnRepeat, btnOptions, btnBack, btnQueue, btnMediaMode;
    private ToggleButton toggleABRepeat;
    private Button btnSetA, btnSetB;
    private TextView crossFadeStatus;
    private LinearLayout crossFadeSettingsPanel;
    private LinearLayout playerContainer;
    private ToggleButton crossFadeToggle;
    private SeekBar crossFadeDurationSeek;
    private TextView crossFadeDurationText;
    private Button crossFadePreviewButton;
    private TextView infoToastView;
    private RelativeLayout rootLayout;
    private TextView subtitleTextView;
    private TextView videoScaleText;

    // Queue Management
    private ViewGroup queueContainer;
    private View scrollViewContent;
    private SongsQueueAdapter queueAdapter;
    private RecyclerView queueRecycler;

    // Service & State Management
    private AudioService audioService;
    private boolean serviceBound = false;
    private Handler mainHandler;
    private Runnable seekerUpdateRunnable;
    private boolean isSeeking = false;
    private SongItem currentSong;
    private boolean isQueueVisible = false;

    // Enhanced Video State Management
    private boolean isVideoRevealed = false;
    private boolean isAudioMode = false;
    private boolean surfaceAvailable = false;

    // A-B Repeat
    private int repeatStartMs = -1;
    private int repeatEndMs = -1;
    private boolean isABRepeatEnabled = false;

    // Subtitle Management
    private List<SubtitleItem> currentSubtitles = new ArrayList<>();
    private Handler subtitleHandler = new Handler(Looper.getMainLooper());
    private Runnable subtitleUpdateRunnable;

    // Gesture Controls
    private GestureDetector gestureDetector;
    private ScaleGestureDetector scaleGestureDetector;
    private AudioManager audioManager;
    private int maxVolumeLevel = 0;
    private int touchSlop;
    private float initialTouchY;
    private float initialTouchX;
    private int currentVolumeLevel;
    private float initialBrightnessLevel;
    private boolean isRightSideControl = false;
    private boolean isGestureActive = false;

    // Video Scaling
    private int currentScaleMode = SCALE_MODE_FIT;
    private float scaleFactor = 1.0f;
    private float minScale = 0.5f;
    private float maxScale = 3.0f;

    // Crossfade
    private CrossfadeConfig crossfadeConfig;
    private CrossfadeManager crossfadeManager;

    // Screen Metrics
    private DisplayMetrics displayMetrics;
    private int screenWidth;
    private int screenHeight;
    private boolean isLandscapeMode = false;

    // State preservation
    private boolean isActivityDestroyed = false;
    private int preservedVideoPosition = 0;
    private boolean preservedPlayingState = false;

    // Broadcast Receivers
    private final BroadcastReceiver queueUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            try {
                if (Constants.ACTION_QUEUE_UPDATED.equals(intent.getAction())) {
                    ArrayList<SongItem> updatedQueue = intent.getParcelableArrayListExtra(Constants.EXTRA_QUEUE);
                    if (queueAdapter != null && updatedQueue != null) {
                        queueAdapter.updateQueue(updatedQueue);
                        updateQueueDurationInfo(updatedQueue);
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error in queueUpdateReceiver", e);
            }
        }
    };

    private final BroadcastReceiver crossfadeEventReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            try {
                String action = intent.getAction();
                if (Constants.ACTION_CROSSFADE_STARTED.equals(action)) {
                    handleCrossfadeStarted();
                } else if (Constants.ACTION_CROSSFADE_COMPLETED.equals(action)) {
                    handleCrossfadeCompleted();
                }
            } catch (Exception e) {
                Log.e(TAG, "Error in crossfadeEventReceiver", e);
            }
        }
    };

    // Subtitle Listener
    private final APEvents.SubtitleTextListener subtitleListener = new APEvents.SubtitleTextListener() {

		@Override
		public void onSubtitleLoaded(String fileName)
		{

		}

        @Override
        public void onSubtitleTextChanged(final String subtitleText) {
            if (isActivityDestroyed) return;
            runOnUiThread(new Runnable() {
					@Override
					public void run() {
						try {
							updateSubtitleDisplay(subtitleText);
						} catch (Exception e) {
							Log.e(TAG, "Error updating subtitle display", e);
						}
					}
				});
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_auplayer);
            // Disable animations for seamless setup
            overridePendingTransition(0, 0);
            initializeActivity();
        } catch (Exception e) {
            Log.e(TAG, "Error during onCreate", e);
            Toast.makeText(this, "Error initializing player", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void initializeActivity() {
        try {
            initializeScreenMetrics();
            mainHandler = new Handler(Looper.getMainLooper());
            crossfadeConfig = new CrossfadeConfig(this);
            crossfadeManager = new CrossfadeManager(this, crossfadeConfig);

            initializeViews();
            initializeSurfaceView();
            setupGestureControls();
            setupSeekerControls();
            initializeSeekerUpdater();

            registerEventListeners();
            registerBroadcastReceivers();

            initializeCrossfadeSettings();

            applyInitialUIState();
            handleIntentData(getIntent());

            loadUserPreferences();
            updateInformationDisplay();

            configureWindowFlags();
            updateVideoContainerLayout();

            Log.d(TAG, "Activity initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error during activity initialization", e);
            Toast.makeText(this, "Error initializing player", Toast.LENGTH_SHORT).show();
        }
    }

    private void initializeScreenMetrics() {
        try {
            displayMetrics = new DisplayMetrics();
            getWindowManager().getDefaultDisplay().getMetrics(displayMetrics);
            screenWidth = displayMetrics.widthPixels;
            screenHeight = displayMetrics.heightPixels;
            isLandscapeMode = screenWidth > screenHeight;
        } catch (Exception e) {
            Log.e(TAG, "Error initializing screen metrics", e);
            // Set default values
            screenWidth = 1080;
            screenHeight = 1920;
            isLandscapeMode = false;
        }
    }

    private void initializeViews() {
        try {
            // ==================== VIDEO SURFACE COMPONENTS ====================
            videoSurfaceContainer = findViewById(R.id.video_surface_container);
            surfaceView = findViewById(R.id.video_surface);

            // Video overlay controls and indicators
            gestureFeedback = findViewById(R.id.gesture_feedback);
            subtitleTextView = findViewById(R.id.subtitleTextView);
            videoScaleText = findViewById(R.id.video_scale_text);

            // ==================== ALBUM ART SECTION ====================
            art2Background = findViewById(R.id.aupalyer_iv_art2_background);
            currentArt = findViewById(R.id.auplayer_iv_art);
            currentTitle = findViewById(R.id.auplayer_tv_title);
            currentArtist = findViewById(R.id.auplayer_tv_artist);

            // ==================== PLAYBACK CONTROLS ====================
            btnSkipForward = findViewById(R.id.btn_skip_forward);
            btnSkipBackward = findViewById(R.id.btn_skip_backward);
            btnPlayPause = findViewById(R.id.auplayer_btn_playpause);

            // ==================== SEEKER AND TIME DISPLAYS ====================
            seeker = findViewById(R.id.aupalyer_seeker);
            trackTimeCurrent = findViewById(R.id.auplayer_currentpos);
            trackTimeDuration = findViewById(R.id.auplayer_duration);

            // ==================== TRANSPORT CONTROLS ====================
            btnPrev = findViewById(R.id.auplayer_btn_prev);
            btnNext = findViewById(R.id.auplayer_btn_next);
            btnShuffle = findViewById(R.id.auplayer_btn_shuffle);
            btnRepeat = findViewById(R.id.auplayer_btn_repeat);
            btnOptions = findViewById(R.id.auplayer_btn_options);
            btnBack = findViewById(R.id.auplayer_btn_back);
            btnQueue = findViewById(R.id.auplayer_btn_queue);
            btnMediaMode = findViewById(R.id.auplayer_btn_mediamode);

            // ==================== A-B REPEAT CONTROLS ====================
            btnSetA = findViewById(R.id.btn_set_a);
            btnSetB = findViewById(R.id.btn_set_b);
            toggleABRepeat = findViewById(R.id.toggle_ab_repeat);

            // ==================== CROSSFADE CONTROLS ====================
            crossFadeStatus = findViewById(R.id.crossfade_status);
            playerContainer = findViewById(R.id.player_controls_container);
            crossFadeToggle = findViewById(R.id.crossfade_toggle);
            crossFadeDurationSeek = findViewById(R.id.crossfade_duration_seek);
            crossFadeDurationText = findViewById(R.id.crossfade_duration_text);
            crossFadePreviewButton = findViewById(R.id.crossfade_preview_button);
            crossFadeSettingsPanel = findViewById(R.id.crossfade_settings_panel);

            // ==================== UI FEEDBACK ====================
            infoToastView = findViewById(R.id.player_tv_info);
            rootLayout = findViewById(R.id.root);

            // ==================== QUEUE MANAGEMENT ====================
            queueContainer = findViewById(R.id.queue_container);
            scrollViewContent = findViewById(R.id.player_scrollview);

            setupClickListeners();
            Log.d(TAG, "All views initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error initializing views", e);
            throw new RuntimeException("View initialization failed", e);
        }
    }

    private void initializeSurfaceView() {
        try {
            if (surfaceView == null) {
                Log.w(TAG, "SurfaceView is null, cannot initialize");
                return;
            }

            surfaceHolder = surfaceView.getHolder();
            surfaceHolder.addCallback(this);

            // Start with surface invisible
            surfaceView.setVisibility(View.INVISIBLE);
            if (videoSurfaceContainer != null) {
                videoSurfaceContainer.setVisibility(View.INVISIBLE);
            }

            Log.d(TAG, "SurfaceView initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error initializing SurfaceView", e);
        }
    }

    // ==================== SURFACE HOLDER CALLBACKS ====================

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        Log.d(TAG, "Surface created");
        surfaceAvailable = true;

        try {
            // If we should be showing video surface, attach immediately
            if (shouldShowVideoSurface()) {
                attachVideoSurfaceImmediate(holder.getSurface());
            }

            // Apply scaling after surface is ready
            mainHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (surfaceAvailable && !isActivityDestroyed) {
                        applyVideoScaling();
                    }
                }
            }, 100);
        } catch (Exception e) {
            Log.e(TAG, "Error in surfaceCreated", e);
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        Log.d(TAG, "Surface changed - width: " + width + ", height: " + height);
        try {
            if (surfaceAvailable && !isActivityDestroyed) {
                applyVideoScaling();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in surfaceChanged", e);
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        Log.d(TAG, "Surface destroyed");
        surfaceAvailable = false;

        try {
            if (audioService != null) {
                audioService.detachSurface();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in surfaceDestroyed", e);
        }
    }

    // ==================== SERVICE CONNECTION & LIFECYCLE ====================

    @Override
    public void onAudioServiceConnect(AudioService service) {
        try {
            this.audioService = service;
            serviceBound = true;

            loadServiceSettings();
            updateInformationDisplay();
            updateRepeatButtonState();

            // Handle video surface based on current state
            if (shouldShowVideoSurface() && surfaceAvailable && surfaceHolder != null) {
                attachVideoSurfaceImmediate(surfaceHolder.getSurface());

                // Small delay to ensure surface is ready before showing
                mainHandler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (!isActivityDestroyed && videoSurfaceContainer != null && surfaceView != null) {
                            try {
                                videoSurfaceContainer.setVisibility(View.VISIBLE);
                                surfaceView.setVisibility(View.VISIBLE);
                                videoSurfaceContainer.setAlpha(1f);

                                if (currentArt != null) {
                                    currentArt.setVisibility(View.GONE);
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error showing video surface", e);
                            }
                        }
                    }
                }, 100);
            }

            if (service.isPlaying()) {
                startSeekerUpdates();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onAudioServiceConnect", e);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        try {
            setIntent(intent);
            handleIntentData(intent);

            if (currentSong != null) {
                loadSubtitlesForCurrentSong();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onNewIntent", e);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            APEvents.getInstance().addPlaybackEventListener(this);
            APEvents.getInstance().addSongsListUpdateListener(this);
            AudioService.connect(this, this);

            if (currentSong != null && !isAudioMode) {
                loadSubtitlesForCurrentSong();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onResume", e);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            stopSeekerUpdates();
            stopSubtitleUpdates();
            saveCurrentPlaybackPosition();
        } catch (Exception e) {
            Log.e(TAG, "Error in onPause", e);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        try {
            APEvents.getInstance().removePlaybackEventListener(this);
            APEvents.getInstance().removeSongsListUpdateListener(this);
        } catch (Exception e) {
            Log.e(TAG, "Error in onStop", e);
        }
    }

    @Override
    protected void onDestroy() {
        isActivityDestroyed = true;
        cleanupResources();
        super.onDestroy();
    }

    private void cleanupResources() {
        try {
            stopSeekerUpdates();
            stopSubtitleUpdates();

            QueueManager.getInstance().removeQueueListener(this);

            try {
                LocalBroadcastManager.getInstance(this).unregisterReceiver(queueUpdateReceiver);
            } catch (Exception e) {
                Log.w(TAG, "Error unregistering queueUpdateReceiver", e);
            }

            try {
                LocalBroadcastManager.getInstance(this).unregisterReceiver(crossfadeEventReceiver);
            } catch (Exception e) {
                Log.w(TAG, "Error unregistering crossfadeEventReceiver", e);
            }

            APEvents.getInstance().removeSubtitleListener(subtitleListener);

            // Detach video surface
            if (audioService != null) {
                audioService.detachSurface();
            }

            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

            if (mainHandler != null) {
                mainHandler.removeCallbacksAndMessages(null);
            }

            Log.d(TAG, "Resources cleaned up successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error during cleanup", e);
        }
    }

    // ==================== EVENT LISTENERS ====================

    @Override
    public void onPlaybackStart() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    updatePlayButtonState(true);
                    startSeekerUpdates();
                } catch (Exception e) {
                    Log.e(TAG, "Error in onPlaybackStart", e);
                }
            }
        });
    }

    @Override
    public void onPlaybackPause() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    updatePlayButtonState(false);
                    stopSeekerUpdates();
                    saveCurrentPlaybackPosition();
                } catch (Exception e) {
                    Log.e(TAG, "Error in onPlaybackPause", e);
                }
            }
        });
    }

    @Override
    public void onPlaybackStop() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    updateInformationDisplay();
                    updatePlayButtonState(false);
                    stopSeekerUpdates();
                } catch (Exception e) {
                    Log.e(TAG, "Error in onPlaybackStop", e);
                }
            }
        });
    }

    @Override
    public void onSongChanged(final SongItem newSong) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    currentSong = newSong;
                    resetABRepeatState();
                    updateInformationDisplay();
                    applyModeAfterSongChange();

                    int lastPosition = loadLastPositionForSong(newSong);
                    if (lastPosition > 0 && audioService != null) {
                        audioService.seekTo(lastPosition);
                    }

                    if (newSong != null && !isAudioMode) {
                        loadSubtitlesForCurrentSong();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error in onSongChanged", e);
                }
            }
        });
    }

    @Override
    public void onSongsListUpdated(List<SongItem> updatedList) {
        // Handle song list updates if needed
    }

    @Override
    public void onQueueUpdated(final List<SongItem> updatedQueue) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (queueAdapter != null) {
                        queueAdapter.updateQueue(updatedQueue);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error in onQueueUpdated", e);
                }
            }
        });
    }

    // ==================== UI UPDATE METHODS ====================

    private void updateInformationDisplay() {
        try {
            SongItem currentMedia = (audioService != null) ? audioService.getCurrentSong() : currentSong;
            if (currentMedia == null) return;

            currentSong = currentMedia;
            if (currentTitle != null) currentTitle.setText(currentMedia.title != null ? currentMedia.title : "");
            if (currentArtist != null) currentArtist.setText(currentMedia.artist != null ? currentMedia.artist : "");

            loadAndDisplayAlbumArt(currentMedia);

            boolean isPlaying = audioService != null && audioService.isPlaying();
            updatePlayButtonState(isPlaying);

            int currentPosition = (audioService != null) ? audioService.getCurrentPosition() : 0;
            int duration = (audioService != null) ? audioService.getDuration() : 0;

            updateTimeDisplays(currentPosition, duration);
            updateSeekerProgress(currentPosition, duration);
        } catch (Exception e) {
            Log.e(TAG, "Error updating information display", e);
        }
    }

    private void loadAndDisplayAlbumArt(final SongItem song) {
        if (song == null) return;

        try {
            Bitmap artwork = null;
            try {
                artwork = song.getThumbnail();
            } catch (Exception ignore) {}

            if (artwork != null) {
                if (currentArt != null) {
                    currentArt.setImageBitmap(artwork);
                }
                applyBlurredBackground(artwork);
            } else {
                loadDefaultAlbumArt();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading album art", e);
            loadDefaultAlbumArt();
        }
    }

    private void applyBlurredBackground(final Bitmap original) {
        if (original == null) return;

        App.runInBackground(new Runnable() {
            @Override
            public void run() {
                try {
                    final Bitmap blurred = FastBlur.fastblur(original, 0.2f, 3);
                    if (blurred != null && !isActivityDestroyed) {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    if (art2Background != null) {
                                        art2Background.setBackground(new BitmapDrawable(getResources(), blurred));
                                    }
                                    if (rootLayout != null) {
                                        rootLayout.setBackground(new BitmapDrawable(getResources(), blurred));
                                    }
                                } catch (Exception ignore) {}
                            }
                        });
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error applying blurred background", e);
                }
            }
        });
    }

    private void loadDefaultAlbumArt() {
        App.runInBackground(new Runnable() {
            @Override
            public void run() {
                try {
                    final Bitmap defaultArt = BitmapUtils.tint(getResources(), R.drawable.ic_menu_songs, 0xFFFFFFFF);
                    if (defaultArt != null && !isActivityDestroyed) {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    if (currentArt != null) {
                                        currentArt.setImageBitmap(defaultArt);
                                    }
                                } catch (Exception e) {
                                    Log.e(TAG, "Error setting default album art", e);
                                }
                            }
                        });
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error loading default album art", e);
                }
            }
        });
    }

    private void updatePlayButtonState(boolean isPlaying) {
        if (btnPlayPause != null) {
            try {
                btnPlayPause.setBackgroundResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
                btnPlayPause.reset();
            } catch (Exception e) {
                Log.e(TAG, "Error updating play button state", e);
            }
        }
    }

    // ==================== CLICK HANDLERS ====================

    private void setupClickListeners() {
        try {
            // Core playback controls
            setClickable(R.id.auplayer_btn_playpause);
            setClickable(R.id.auplayer_btn_prev);
            setClickable(R.id.auplayer_btn_next);
            setClickable(R.id.btn_skip_forward);
            setClickable(R.id.btn_skip_backward);

            // Playback mode controls
            setClickable(R.id.auplayer_btn_shuffle);
            setClickable(R.id.auplayer_btn_repeat);
            setClickable(R.id.auplayer_btn_mediamode);

            // Navigation controls
            setClickable(R.id.auplayer_btn_back);
            setClickable(R.id.auplayer_btn_queue);
            setClickable(R.id.auplayer_btn_options);

            // A-B Repeat controls
            setClickable(R.id.btn_set_a);
            setClickable(R.id.btn_set_b);

            // Crossfade controls
            setClickable(R.id.crossfade_settings_button);
            setClickable(R.id.crossfade_preview_button);

            // UI interaction areas
            setClickable(R.id.player_art_container);
            setClickable(R.id.player_controls_container);
            setClickable(R.id.video_scale_button);

            // Direct onClick listeners
            if (btnPlayPause != null) btnPlayPause.setOnClickListener(this);
            if (btnPrev != null) btnPrev.setOnClickListener(this);
            if (btnNext != null) btnNext.setOnClickListener(this);
            if (btnSkipForward != null) btnSkipForward.setOnClickListener(this);
            if (btnSkipBackward != null) btnSkipBackward.setOnClickListener(this);
            if (btnShuffle != null) btnShuffle.setOnClickListener(this);
            if (btnRepeat != null) btnRepeat.setOnClickListener(this);
            if (btnOptions != null) btnOptions.setOnClickListener(this);
            if (btnBack != null) btnBack.setOnClickListener(this);
            if (btnQueue != null) btnQueue.setOnClickListener(this);
            if (btnSetA != null) btnSetA.setOnClickListener(this);
            if (btnSetB != null) btnSetB.setOnClickListener(this);
            if (btnMediaMode != null) btnMediaMode.setOnClickListener(this);
            if (crossFadePreviewButton != null) crossFadePreviewButton.setOnClickListener(this);
            if (crossFadeToggle != null) crossFadeToggle.setOnCheckedChangeListener(this);
            if (toggleABRepeat != null) toggleABRepeat.setOnCheckedChangeListener(this);

            // Video scaling button
            View videoScaleButton = findViewById(R.id.video_scale_button);
            if (videoScaleButton != null) videoScaleButton.setOnClickListener(this);
        } catch (Exception e) {
            Log.e(TAG, "Error setting up click listeners", e);
        }
    }

    @Override
    public void onClick(View v) {
        try {
            int id = v.getId();
            if (id == R.id.auplayer_btn_playpause) {
                togglePlaybackState();
            } else if (id == R.id.auplayer_btn_prev) {
                if (audioService != null) audioService.playPrev();
            } else if (id == R.id.auplayer_btn_next) {
                if (audioService != null) audioService.playNext();
            } else if (id == R.id.btn_skip_forward) {
                if (audioService != null) audioService.seekTo(audioService.getCurrentPosition() + 10000);
            } else if (id == R.id.btn_skip_backward) {
                if (audioService != null) audioService.seekTo(audioService.getCurrentPosition() - 10000);
            } else if (id == R.id.auplayer_btn_shuffle) {
                if (audioService != null) audioService.toggleShuffle();
            } else if (id == R.id.auplayer_btn_repeat) {
                if (audioService != null) audioService.toggleRepeat();
            } else if (id == R.id.auplayer_btn_options) {
                if (currentSong != null)
				new	CurrentSongOptions(this, currentSong);
            } else if (id == R.id.auplayer_btn_back) {
                finish();
            } else if (id == R.id.auplayer_btn_queue) {
                toggleQueue();
            } else if (id == R.id.auplayer_btn_mediamode) {
                toggleMediaMode();
            } else if (id == R.id.btn_set_a) {
                if (audioService != null) audioService.setRepeatPointA();
            } else if (id == R.id.btn_set_b) {
                if (audioService != null) audioService.setRepeatPointB();
            } else if (id == R.id.crossfade_settings_button) {
                toggleCrossfadeSettings();
            } else if (id == R.id.crossfade_preview_button) {
                if (audioService != null) audioService.startCrossfadeToNext();
            } else if (id == R.id.player_art_container) {
                toggleArtContainer();
            } else if (id == R.id.player_controls_container) {
                toggleVideoControlVisibility();
            } else if (id == R.id.video_scale_button) {
                cycleVideoScaleMode();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onClick", e);
        }
    }

    public void toggleMediaMode() {
        try {
            isAudioMode = !isAudioMode;
            SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
            prefs.edit().putBoolean(Constants.PREF_AUDIO_MODE, isAudioMode).apply();
            if (audioService != null) {
                audioService.setPlaybackMode(isAudioMode ? Constants.MODE_AUDIO_ONLY : Constants.MODE_VIDEO);
            }
            if (isAudioMode) {
                hideVideoSurfaceInternal();
            } else {
                revealVideoSurfaceIfApplicable();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error toggling media mode", e);
        }
    }

    // ==================== SEEKER CONTROLS ====================

    private void setupSeekerControls() {
        try {
            if (seeker != null) {
                seeker.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                        if (fromUser) {
                            updateTimeDisplays(progress, seekBar.getMax());
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {
                        isSeeking = true;
                        pauseSeekerUpdates();
                    }

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {
                        isSeeking = false;
                        handleUserSeeking(seekBar.getProgress());
                        resumeSeekerUpdates();
                    }
                });
            }
        } catch (Exception e) {
            Log.e(TAG, "Error setting up seeker controls", e);
        }
    }

    private void initializeSeekerUpdater() {
        seekerUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                try {
                    if (audioService != null && !isSeeking) {
                        int currentPos = audioService.getCurrentPosition();
                        int duration = audioService.getDuration();
                        updateSeekerProgress(currentPos, duration);
                        updateTimeDisplays(currentPos, duration);
                    }
                    mainHandler.postDelayed(this, 500);
                } catch (Exception e) {
                    Log.e(TAG, "Error in seeker updater", e);
                }
            }
        };
    }

    private void updateSeekerProgress(int current, int duration) {
        if (seeker != null && duration > 0) {
            seeker.setMax(duration);
            seeker.setProgress(current);
        }
    }

    private void updateTimeDisplays(int current, int duration) {
        if (trackTimeCurrent != null) trackTimeCurrent.setText(formatTime(current));
        if (trackTimeDuration != null) trackTimeDuration.setText(formatTime(duration));
    }

    private String formatTime(int ms) {
        try {
            int totalSeconds = ms / 1000;
            int minutes = totalSeconds / 60;
            int seconds = totalSeconds % 60;
            return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds);
        } catch (Exception e) {
            return "00:00";
        }
    }

    private void handleUserSeeking(int targetPosition) {
        try {
            if (isABRepeatEnabled && repeatStartMs != -1 && repeatEndMs != -1) {
                targetPosition = Math.max(repeatStartMs, Math.min(targetPosition, repeatEndMs));
                seeker.setProgress(targetPosition);
            }

            if (audioService != null) {
                audioService.seekTo(targetPosition);
            }
            if (trackTimeCurrent != null) {
                trackTimeCurrent.setText(formatTime(targetPosition));
            }
            savePlaybackPosition(targetPosition);
        } catch (Exception e) {
            Log.e(TAG, "Error handling user seeking", e);
        }
    }

    private void startSeekerUpdates() {
        stopSeekerUpdates();
        if (seekerUpdateRunnable != null && !isActivityDestroyed) {
            mainHandler.post(seekerUpdateRunnable);
        }
    }

    private void pauseSeekerUpdates() {
        if (seekerUpdateRunnable != null) {
            mainHandler.removeCallbacks(seekerUpdateRunnable);
        }
    }

    private void resumeSeekerUpdates() {
        startSeekerUpdates();
    }

    private void stopSeekerUpdates() {
        if (seekerUpdateRunnable != null) {
            mainHandler.removeCallbacks(seekerUpdateRunnable);
        }
    }

    // ==================== ADDITIONAL METHODS ====================

    private void registerEventListeners() {
        try {
            QueueManager.getInstance().addQueueListener(this);
            APEvents.getInstance().addSubtitleListener(subtitleListener);
        } catch (Exception e) {
            Log.e(TAG, "Error registering event listeners", e);
        }
    }

    private void registerBroadcastReceivers() {
        try {
            LocalBroadcastManager.getInstance(this).registerReceiver(queueUpdateReceiver, 
                                                                     new IntentFilter(Constants.ACTION_QUEUE_UPDATED));

            IntentFilter crossfadeFilter = new IntentFilter();
            crossfadeFilter.addAction(Constants.ACTION_CROSSFADE_STARTED);
            crossfadeFilter.addAction(Constants.ACTION_CROSSFADE_COMPLETED);
            LocalBroadcastManager.getInstance(this).registerReceiver(crossfadeEventReceiver, crossfadeFilter);
        } catch (Exception e) {
            Log.e(TAG, "Error registering broadcast receivers", e);
        }
    }

    private void applyInitialUIState() {
        try {
            if (subtitleTextView != null) {
                subtitleTextView.setVisibility(View.GONE);
            }
            clearSubtitles();
        } catch (Exception e) {
            Log.e(TAG, "Error applying initial UI state", e);
        }
    }

    private void configureWindowFlags() {
        try {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } catch (Exception e) {
            Log.e(TAG, "Error configuring window flags", e);
        }
    }

    private void loadUserPreferences() {
        try {
            SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);

            isAudioMode = prefs.getBoolean(Constants.PREF_AUDIO_MODE, false);
            isVideoRevealed = prefs.getBoolean(Constants.PREF_VIDEO_REVEALED, false);
            currentScaleMode = prefs.getInt("video_scale_mode", SCALE_MODE_FIT);
            scaleFactor = prefs.getFloat("video_zoom_scale", 1.0f);

            repeatStartMs = prefs.getInt("ab_repeat_start", -1);
            repeatEndMs = prefs.getInt("ab_repeat_end", -1);
            isABRepeatEnabled = prefs.getBoolean("ab_repeat_enabled", false);

            if (crossfadeConfig != null) {
                crossfadeConfig.loadConfig(this);
            }

            float savedBrightness = prefs.getFloat("pref_brightness", -1f);
            if (savedBrightness != -1f) {
                WindowManager.LayoutParams layout = getWindow().getAttributes();
                layout.screenBrightness = savedBrightness;
                getWindow().setAttributes(layout);
            }

            boolean gesturesEnabled = prefs.getBoolean("pref_gestures_enabled", true);
            if (!gesturesEnabled) {
                gestureDetector = null;
                scaleGestureDetector = null;
            }

            boolean subtitlesEnabled = prefs.getBoolean("pref_subtitles_enabled", true);
            if (!subtitlesEnabled && subtitleTextView != null) {
                subtitleTextView.setVisibility(View.GONE);
            }

            int accentColor = prefs.getInt(Constants.PREF_ACCENT_COLOR, getResources().getColor(R.color.colorPrimary));
            applyAccentColor(accentColor);

            float playbackSpeed = prefs.getFloat("pref_playback_speed", 1.0f);
            if (audioService != null && playbackSpeed != 1.0f) {
                audioService.setPlaybackSpeed(playbackSpeed);
            }

            applyPreferencesToUI();
        } catch (Exception e) {
            Log.e(TAG, "Error loading user preferences", e);
        }
    }

    private void applyAccentColor(int color) {
        try {
            if (btnPlayPause != null) {
                btnPlayPause.setTint(color);
            }

            // Apply tint to all other TintedImageView elements
            applyTintToImageView(R.id.au1, color); // Back button
            applyTintToImageView(R.id.au2, color); // Options button  
            applyTintToImageView(R.id.au3, color); // Queue button
            applyTintToImageView(R.id.au4, color); // Media mode button
            applyTintToImageView(R.id.au5, color); // Shuffle button
            applyTintToImageView(R.id.au6, color); // Previous button
            applyTintToImageView(R.id.au7, color); // Next button
            applyTintToImageView(R.id.au8, color); // Repeat button
            applyTintToImageView(R.id.au9, color); // Crossfade settings button
            applyTintToImageView(R.id.au_video_scale_icon, color); // Video scale button

            if (seeker != null) {
                seeker.getProgressDrawable().setColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN);
                seeker.getThumb().setColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN);
            }

            getWindow().setStatusBarColor(darkenColor(color, 0.8f));
        } catch (Exception e) {
            Log.e(TAG, "Error applying accent color", e);
        }
    }

    private void applyTintToImageView(int viewId, int color) {
        try {
            TintedImageView imageView = findViewById(viewId);
            if (imageView != null) {
                imageView.setTint(color);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error applying tint to image view: " + viewId, e);
        }
    }

    private int darkenColor(int color, float factor) {
        try {
            float[] hsv = new float[3];
            android.graphics.Color.colorToHSV(color, hsv);
            hsv[2] *= factor;
            return android.graphics.Color.HSVToColor(hsv);
        } catch (Exception e) {
            Log.e(TAG, "Error darkening color", e);
            return color;
        }
    }

    private void applyPreferencesToUI() {
        try {
            updateScaleModeIndicator();
            updateABRepeatUI();
            updateCrossfadeUI();

            if (isVideoRevealed && surfaceAvailable) {
                applyVideoScaling();
            }

            if (isVideoRevealed && !isAudioMode) {
                revealVideoSurfaceIfApplicable();
            } else {
                hideVideoSurfaceInternal();
            }

            updateControlVisibility();
        } catch (Exception e) {
            Log.e(TAG, "Error applying preferences to UI", e);
        }
    }

    private void updateControlVisibility() {
        try {
            boolean showAdvancedControls = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE)
                .getBoolean("pref_show_advanced_controls", true);

            if (crossFadeSettingsPanel != null) {
                crossFadeSettingsPanel.setVisibility(showAdvancedControls ? View.VISIBLE : View.GONE);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error updating control visibility", e);
        }
    }

    private void loadServiceSettings() {
        try {
            SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
            isAudioMode = prefs.getBoolean(Constants.PREF_AUDIO_MODE, false);
            isVideoRevealed = prefs.getBoolean(Constants.PREF_VIDEO_REVEALED, false);
            currentScaleMode = prefs.getInt("video_scale_mode", SCALE_MODE_FIT);
            scaleFactor = prefs.getFloat("video_zoom_scale", 1.0f);
            if (crossfadeConfig != null) {
                crossfadeConfig.loadConfig(this);
            }
            updateCrossFadeStatusText();
        } catch (Exception e) {
            Log.e(TAG, "Error loading service settings", e);
        }
    }

    private void updateRepeatButtonState() {
        try {
            LinearLayout repeatLayout = findViewById(R.id.auplayer_btn_repeat);
            if (repeatLayout == null || audioService == null) return;
            TintedImageView iv = repeatLayout.findViewById(R.id.au8); // Note: changed from au6 to au8 based on your layout
            if (iv == null) return;
            AudioService.RepeatMode mode = audioService.getRepeatMode();
            switch (mode) {
                case REPEAT_ALL:
                    iv.setImageResource(R.drawable.repeat_all);
                    iv.setTint(0xFF00FF00);
                    break;
                case REPEAT_ONE:
                    iv.setImageResource(R.drawable.repeat_one);
                    iv.setTint(0xFFFFFF00);
                    break;
                default:
                    iv.setImageResource(R.drawable.no_repeat);
                    iv.setTint(0xFFFF0000);
                    break;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error updating repeat button state", e);
        }
    }

    private void resetABRepeatState() {
        try {
            repeatStartMs = -1;
            repeatEndMs = -1;
            isABRepeatEnabled = false;
            if (toggleABRepeat != null) toggleABRepeat.setChecked(false);
            if (audioService != null) {
                audioService.clearRepeatPoints();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error resetting AB repeat state", e);
        }
    }

    private void loadSubtitlesForCurrentSong() {
        if (currentSong != null) {
            detectAndLoadSubtitlesGlobally(currentSong);
        }
    }

    private void stopSubtitleUpdates() {
        if (subtitleUpdateRunnable != null) {
            subtitleHandler.removeCallbacks(subtitleUpdateRunnable);
            subtitleUpdateRunnable = null;
        }
        if (subtitleTextView != null) {
            subtitleTextView.setText("");
            subtitleTextView.setVisibility(View.GONE);
        }
    }

    private void applyModeAfterSongChange() {
        SongItem s = (audioService != null) ? audioService.getCurrentSong() : currentSong;
        if (s == null) return;

        boolean isVideo = s.isVideo() || s.isFromVideo();
        if (isVideo && !isAudioMode) {
            revealVideoSurfaceIfApplicable();
        } else {
            hideVideoSurfaceInternal();
        }
    }

    private void togglePlaybackState() {
        if (audioService != null) {
            try {
                audioService.playPause();
            } catch (Exception e) {
                Log.e(TAG, "Error toggling playback state", e);
            }
        }
    }

    private void toggleVideoControlVisibility() {
        if (videoOverlayControls != null) {
            boolean isVisible = videoOverlayControls.getVisibility() == View.VISIBLE;
            videoOverlayControls.setVisibility(isVisible ? View.GONE : View.VISIBLE);
            if (videoScaleText != null) {
                videoScaleText.setVisibility(isVisible ? View.GONE : View.VISIBLE);
            }
        }
    }

    private void initializeCrossfadeSettings() {
        try {
            if (crossfadeConfig == null) crossfadeConfig = new CrossfadeConfig(this);
            if (crossFadeToggle != null) {
                crossFadeToggle.setChecked(crossfadeConfig.isEnabled());
                crossFadeToggle.setOnCheckedChangeListener(this);
            }
            if (crossFadeDurationSeek != null) {
                crossFadeDurationSeek.setMax(Math.max(0, crossfadeConfig.getMaxDuration() - crossfadeConfig.getMinDuration()));
                crossFadeDurationSeek.setProgress(Math.max(0, crossfadeConfig.getDuration() - crossfadeConfig.getMinDuration()));
                crossFadeDurationSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                        try {
                            int dur = progress + crossfadeConfig.getMinDuration();
                            crossfadeConfig.setDuration(dur);
                            if (crossFadeDurationText != null) crossFadeDurationText.setText(formatSeconds(dur / 1000));
                            if (fromUser) {
                                crossfadeConfig.saveConfig(PlayerActivity.this);
                                SharedPreferences.Editor ed = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE).edit();
                                ed.putInt(Constants.KEY_CROSSFADE_DURATION, dur);
                                ed.apply();
                                if (audioService != null) audioService.setCrossfadeDuration(dur);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error in crossfade duration seek", e);
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar sb) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar sb) {}
                });
            }
            if (crossFadeDurationText != null) crossFadeDurationText.setText(formatSeconds(crossfadeConfig.getDuration() / 1000));
        } catch (Exception e) {
            Log.e(TAG, "Error initializing crossfade settings", e);
        }
    }

    private String formatSeconds(int s) {
        try {
            int min = s / 60;
            int sec = s % 60;
            return String.format(Locale.getDefault(), "%02d:%02d", min, sec);
        } catch (Exception e) {
            Log.e(TAG, "Error formatting seconds", e);
            return "00:00";
        }
    }

    private void updateCrossFadeStatusText() {
        if (crossFadeStatus == null || crossfadeConfig == null) return;
        try {
            String s = crossfadeConfig.isEnabled() ? ("Crossfade (" + (crossfadeConfig.getDuration() / 1000) + "s)") : "Crossfade Off";
            crossFadeStatus.setText(s);
        } catch (Exception e) {
            Log.e(TAG, "Error updating crossfade status text", e);
        }
    }

    private void handleCrossfadeStarted() {
        setPlaybackControlsEnabled(false);
        if (crossFadeStatus != null) crossFadeStatus.setText("Crossfading...");
        if (isVideoRevealed) {
            prepareNextVideoSurface();
        }
    }

    private void prepareNextVideoSurface() {
        try {
            nextSurfaceView = new SurfaceView(this);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            );
            nextSurfaceView.setLayoutParams(params);
            nextSurfaceView.setAlpha(0f);
            videoSurfaceContainer.addView(nextSurfaceView, 0); // Add below current

            nextSurfaceHolder = nextSurfaceView.getHolder();
            nextSurfaceHolder.addCallback(new SurfaceHolder.Callback() {
                @Override
                public void surfaceCreated(SurfaceHolder holder) {
                    if (audioService != null) {
                        audioService.attachNextSurface(holder.getSurface());
                    }
                }

                @Override
                public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
                    applyVideoScalingToNext();
                }

                @Override
                public void surfaceDestroyed(SurfaceHolder holder) {
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Error preparing next video surface", e);
        }
    }

    private void applyVideoScalingToNext() {
        if (nextSurfaceView == null) return;

        int videoWidth = audioService.getNextVideoWidth(); // Assume added method in AudioService
        int videoHeight = audioService.getNextVideoHeight();
        if (videoWidth == 0 || videoHeight == 0) return;

        ViewGroup.LayoutParams params = nextSurfaceView.getLayoutParams();
        float videoAspect = (float) videoWidth / videoHeight;
        float screenAspect = (float) screenWidth / screenHeight;

        switch (currentScaleMode) {
            case SCALE_MODE_FIT:
                if (videoAspect > screenAspect) {
                    params.width = screenWidth;
                    params.height = (int) (screenWidth / videoAspect);
                } else {
                    params.height = screenHeight;
                    params.width = (int) (screenHeight * videoAspect);
                }
                break;
            case SCALE_MODE_FILL:
                params.width = screenWidth;
                params.height = screenHeight;
                break;
            case SCALE_MODE_STRETCH:
                params.width = screenWidth;
                params.height = screenHeight;
                break;
            case SCALE_MODE_ZOOM:
                if (videoAspect > screenAspect) {
                    params.height = screenHeight;
                    params.width = (int) (screenHeight * videoAspect * scaleFactor);
                } else {
                    params.width = screenWidth;
                    params.height = (int) (screenWidth / videoAspect * scaleFactor);
                }
                break;
            case SCALE_MODE_ORIGINAL:
                params.width = videoWidth;
                params.height = videoHeight;
                break;
            case SCALE_MODE_CENTER_CROP:
                if (videoAspect > screenAspect) {
                    params.height = screenHeight;
                    params.width = (int) (screenHeight * videoAspect);
                } else {
                    params.width = screenWidth;
                    params.height = (int) (screenWidth / videoAspect);
                }
                break;
        }

        nextSurfaceView.setLayoutParams(params);
    }

    private void handleCrossfadeCompleted() {
        setPlaybackControlsEnabled(true);
        updateCrossFadeStatusText();
        if (isVideoRevealed && nextSurfaceView != null) {
            completeVideoCrossfade();
        }
    }

    private void completeVideoCrossfade() {
        try {
            videoSurfaceContainer.removeView(surfaceView);
            surfaceView = nextSurfaceView;
            surfaceHolder = nextSurfaceHolder;
            surfaceView.setAlpha(1f);
            nextSurfaceView = null;
            nextSurfaceHolder = null;
            applyVideoScaling();
        } catch (Exception e) {
            Log.e(TAG, "Error completing video crossfade", e);
        }
    }

    private void setPlaybackControlsEnabled(boolean enabled) {
        try {
            if (btnPlayPause != null) btnPlayPause.setEnabled(enabled);
            if (btnNext != null) btnNext.setEnabled(enabled);
            if (btnPrev != null) btnPrev.setEnabled(enabled);
            if (seeker != null) seeker.setEnabled(enabled);
        } catch (Exception ignore) {}
    }

    private void updateABRepeatUI() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (btnSetA != null && btnSetB != null && toggleABRepeat != null) {
                        btnSetA.setText("A: " + (repeatStartMs == -1 ? "--" : formatTime(repeatStartMs)));
                        btnSetB.setText("B: " + (repeatEndMs == -1 ? "--" : formatTime(repeatEndMs)));
                        toggleABRepeat.setChecked(isABRepeatEnabled);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error updating AB repeat UI", e);
                }
            }
        });
    }

    private void updateCrossfadeUI() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (crossFadeToggle != null) {
                        crossFadeToggle.setChecked(crossfadeConfig.isEnabled());
                    }
                    if (crossFadeDurationSeek != null) {
                        crossFadeDurationSeek.setProgress(crossfadeConfig.getDuration());
                    }
                    if (crossFadeDurationText != null) {
                        crossFadeDurationText.setText(crossfadeConfig.getDuration() + "s");
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error updating crossfade UI", e);
                }
            }
        });
    }

    private void saveCurrentPlaybackPosition() {
        if (audioService == null) return;
        SongItem cur = audioService.getCurrentSong();
        if (cur == null) return;
        int pos = audioService.getCurrentPosition();
        savePlaybackPositionForSong(cur, pos);
    }

    private void savePlaybackPosition(int position) {
        SongItem cur = (audioService != null) ? audioService.getCurrentSong() : currentSong;
        if (cur == null) return;
        savePlaybackPositionForSong(cur, position);
    }

    private void savePlaybackPositionForSong(SongItem song, int ms) {
        if (song == null) return;
        try {
            SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
            SharedPreferences.Editor ed = prefs.edit();
            String key = "pos_" + song.id;
            ed.putInt(key, ms);
            ed.apply();
        } catch (Exception ignore) {}
    }

    private int loadLastPositionForSong(SongItem song) {
        if (song == null) return 0;
        try {
            SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
            String key = "pos_" + song.id;
            return prefs.getInt(key, 0);
        } catch (Exception e) {
            Log.e(TAG, "Error loading last position for song", e);
            return 0;
        }
    }

    private void detectAndLoadSubtitlesGlobally(final SongItem video) {
        if (video == null || video.path == null) return;

        new Thread(new Runnable() {
            @Override
            public void run() {
                // Subtitle detection logic here
                // This is a simplified version - implement full subtitle detection as needed

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        // For now, just clear any existing subtitles
                        clearSubtitles();
                    }
                });
            }
        }).start();
    }

    private void loadAndStartSubtitles(java.io.File subtitleFile) {
        if (subtitleFile == null || !subtitleFile.exists()) return;

        stopSubtitleUpdates();
        currentSubtitles = parseSubtitleFile(subtitleFile);
        startSubtitleSync();
    }

    private void startSubtitleSync() {
        if (currentSubtitles == null || currentSubtitles.isEmpty()) return;
        stopSubtitleUpdates();

        subtitleUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                if (audioService == null || currentSubtitles.isEmpty() || isActivityDestroyed) {
                    if (subtitleTextView != null) subtitleTextView.setVisibility(View.GONE);
                    return;
                }
                try {
                    int pos = audioService.getCurrentPosition();
                    boolean displayed = false;

                    for (SubtitleItem item : currentSubtitles) {
                        if (pos >= item.startTime && pos <= item.endTime) {
                            subtitleTextView.setText(item.text);
                            subtitleTextView.setVisibility(View.VISIBLE);
                            displayed = true;
                            break;
                        }
                    }

                    if (!displayed) {
                        subtitleTextView.setVisibility(View.GONE);
                    }

                    if (!isActivityDestroyed) {
                        subtitleHandler.postDelayed(this, 200);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error in subtitle sync", e);
                }
            }
        };
        subtitleHandler.post(subtitleUpdateRunnable);
    }

    private List<SubtitleItem> parseSubtitleFile(java.io.File file) {
        List<SubtitleItem> subtitles = new ArrayList<>();
        // Implement subtitle parsing logic here
        return subtitles;
    }

    private void clearSubtitles() {
        stopSubtitleUpdates();
        if (subtitleTextView != null) {
            subtitleTextView.setText("");
            subtitleTextView.setVisibility(View.GONE);
        }
        if (currentSubtitles != null) currentSubtitles.clear();
    }

    private void updateSubtitleDisplay(String text) {
        if (subtitleTextView == null) return;
        try {
            if (text == null || text.trim().length() == 0) {
                subtitleTextView.setVisibility(View.GONE);
            } else {
                subtitleTextView.setText(text);
                subtitleTextView.setVisibility(View.VISIBLE);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error updating subtitle display", e);
        }
    }

    private void revealVideoSurfaceIfApplicable() {
        SongItem si = (audioService != null) ? audioService.getCurrentSong() : currentSong;
        if (si == null) {
            Toast.makeText(this, "No active media to show as video.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!si.isVideo() && !si.isFromVideo()) {
            Toast.makeText(this, "Current item is not a video.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (surfaceView == null) return;

        try {
            videoSurfaceContainer.setAlpha(0f);
            videoSurfaceContainer.setVisibility(View.VISIBLE);
            surfaceView.setVisibility(View.VISIBLE);
            videoSurfaceContainer.animate().alpha(1f).setDuration(200).start();

            isVideoRevealed = true;

            SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
            currentScaleMode = prefs.getInt("video_scale_mode", SCALE_MODE_FIT);
            scaleFactor = prefs.getFloat("video_zoom_scale", 1.0f);

            updateScaleModeIndicator();

            if (surfaceAvailable && surfaceHolder != null) {
                attachVideoSurfaceImmediate(surfaceHolder.getSurface());
            }
            if (currentArt != null) currentArt.setVisibility(View.GONE);
            saveVideoModePreference();

            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } catch (Exception e) {
            Log.e(TAG, "Error revealing video surface", e);
        }
    }

    private void hideVideoSurfaceInternal() {
        if (videoSurfaceContainer == null) return;

        try {
            videoSurfaceContainer.animate().alpha(0f).setDuration(200).withEndAction(new Runnable() {
                @Override
                public void run() {
                    if (!isActivityDestroyed) {
                        videoSurfaceContainer.setVisibility(View.GONE);
                        surfaceView.setVisibility(View.GONE);
                        if (currentArt != null) currentArt.setVisibility(View.VISIBLE);
                        if (audioService != null) audioService.detachSurface();
                        isVideoRevealed = false;
                        saveVideoModePreference();
                    }
                }
            }).start();

        } catch (Exception e) {
            Log.e(TAG, "Error hiding video surface", e);
        }
    }

    private void saveVideoModePreference() {
        try {
            SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
            prefs.edit().putBoolean(Constants.PREF_VIDEO_REVEALED, isVideoRevealed).apply();
        } catch (Exception e) {
            Log.e(TAG, "Error saving video mode preference", e);
        }
    }

    private void saveZoomScalePreference() {
        try {
            SharedPreferences.Editor editor = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE).edit();
            editor.putFloat("video_zoom_scale", scaleFactor);
            editor.apply();
        } catch (Exception e) {
            Log.e(TAG, "Error saving zoom scale preference", e);
        }
    }

    private void toggleQueue() {
		try {
			if (isQueueVisible) {
				// Hide queue
				if (queueContainer != null) queueContainer.setVisibility(View.GONE);
				if (scrollViewContent != null) scrollViewContent.setVisibility(View.VISIBLE);
				isQueueVisible = false;

				// Clean up selection mode when hiding queue
				if (queueAdapter != null && queueAdapter.isMultiSelectMode()) {
					queueAdapter.disableMultiSelectMode();
				}
				return;
			}

			// Show queue
			if (scrollViewContent != null) scrollViewContent.setVisibility(View.GONE);
			if (queueContainer == null) return;

			queueContainer.setVisibility(View.VISIBLE);
			queueContainer.removeAllViews();

			View queueView = getLayoutInflater().inflate(R.layout.activity_queue, queueContainer, false);
			queueContainer.addView(queueView);

			RecyclerView recycler = (RecyclerView) queueView.findViewById(R.id.recycler_view);
			if (recycler != null) {
				recycler.setLayoutManager(new LinearLayoutManager(this));

				List<SongItem> currentQueue = (audioService != null)
					? audioService.getQueue()
					: new ArrayList<SongItem>();

				TextView totalDuration = queueView.findViewById(R.id.queue_total_duration);
				remainingDurationView = queueView.findViewById(R.id.queue_remaining_duration);

				queueAdapter = new SongsQueueAdapter(this, currentQueue, totalDuration);
				recycler.setAdapter(queueAdapter);

				// Enable swipe and drag functionality
				ItemTouchHelper itemTouchHelper = new ItemTouchHelper(new SongTouchHelperCallback(queueAdapter, this));
				itemTouchHelper.attachToRecyclerView(recycler);

				// Set up adapter listeners
				queueAdapter.setOnQueueSongActionListener(new SongsQueueAdapter.OnQueueSongActionListener() {
						@Override
						public void onPlaySong(SongItem song, int position) {
							try {
								if (audioService != null) {
									audioService.playSong(song);
									Toast.makeText(PlayerActivity.this, "Playing: " + song.getTitle(), Toast.LENGTH_SHORT).show();
								}
							} catch (Exception e) {
								Log.e(Constants.TAG_UI, "Error playing song", e);
							}
						}

						@Override
						public void onSongOptions(SongItem song, int position, View anchor) {
							try {
								if (song != null) {
									new CurrentSongOptions(PlayerActivity.this, song).show();
								}
							} catch (Exception e) {
								Log.e(Constants.TAG_UI, "Error showing options", e);
							}
						}

						@Override
						public void onRevertToVideo(SongItem song) {
							try {
								if (song != null && song.isVideo()) {
									AudioService service = AudioService.getInstance();
									if (service != null) {
										service.revertAudioToVideo(song);
										Toast.makeText(PlayerActivity.this,
													   "Reverting to video: " + song.getTitle(),
													   Toast.LENGTH_SHORT).show();
									}
								}
							} catch (Exception e) {
								Log.e(Constants.TAG_UI, "Error reverting to video", e);
							}
						}

						@Override
						public void onSongsRemoved(List<SongItem> removedSongs) {
							if (removedSongs != null && !removedSongs.isEmpty()) {
								String message = "Removed " + removedSongs.size() + " song" + 
									(removedSongs.size() > 1 ? "s" : "") + " from queue";
								Toast.makeText(PlayerActivity.this, message, Toast.LENGTH_SHORT).show();
							}
						}
					});

				// Set up selection change listener
				queueAdapter.setOnSelectionChangeListener(new SongsQueueAdapter.OnSelectionChangeListener() {
						@Override
						public void onSelectionChanged(int selectedCount, List<SongItem> selectedSongs) {
							updateSelectionHeader(selectedCount, selectedSongs);
						}

						@Override
						public void onSelectionModeChanged(boolean isMultiSelectMode) {
							updateSelectionHeaderVisibility(isMultiSelectMode);
						}
					});
			}

			// Set up back button
			View backBtn = queueView.findViewById(R.id.auplayer_btn_back);
			if (backBtn != null) {
				backBtn.setOnClickListener(new View.OnClickListener() {
						@Override
						public void onClick(View v) {
							toggleQueue();
						}
					});
			}

			// Set up clear queue button
			View clearBtn = queueView.findViewById(R.id.btn_clear_queue);
			if (clearBtn != null) {
				clearBtn.setOnClickListener(new View.OnClickListener() {
						@Override
						public void onClick(View v) {
							clearQueue();
						}
					});
			}

			// Set up selection header buttons
			setupSelectionHeaderButtons(queueView);

			// Set up empty state
			setupEmptyState(queueView);

			isQueueVisible = true;

			// Start countdown for remaining time
			startQueueCountdown();

		} catch (Exception e) {
			Log.e(Constants.TAG_UI, "Error toggling queue", e);
			Toast.makeText(this, "Error toggling queue: " + e.getMessage(), Toast.LENGTH_SHORT).show();
		}
	}

	private void setupSelectionHeaderButtons(View queueView) {
		// Play Selected button
		Button btnPlaySelected = queueView.findViewById(R.id.option_play_selected);
		if (btnPlaySelected != null) {
			btnPlaySelected.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						if (queueAdapter != null) {
							queueAdapter.playSelectedSongs();
							Toast.makeText(PlayerActivity.this, "Playing selected songs", Toast.LENGTH_SHORT).show();
						}
					}
				});
		}

		// Remove Selected button
		Button btnRemoveSelected = queueView.findViewById(R.id.option_remove_selected);
		if (btnRemoveSelected != null) {
			btnRemoveSelected.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						if (queueAdapter != null) {
							queueAdapter.removeSelectedSongs();
						}
					}
				});
		}

		// Play Next button
		Button btnPlayNext = queueView.findViewById(R.id.option_play_next);
		if (btnPlayNext != null) {
			btnPlayNext.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						if (queueAdapter != null) {
							List<SongItem> selectedSongs = queueAdapter.getSelectedSongs();
							if (selectedSongs != null && !selectedSongs.isEmpty()) {
								for (SongItem song : selectedSongs) {
									if (audioService != null) {
										audioService.addToQueue(song);
									}
								}
								Toast.makeText(PlayerActivity.this, 
											   "Added " + selectedSongs.size() + " songs to play next", 
											   Toast.LENGTH_SHORT).show();
								queueAdapter.disableMultiSelectMode();
							}
						}
					}
				});
		}

		// Close Selection button
		Button btnCloseSelection = queueView.findViewById(R.id.option_close_selection);
		if (btnCloseSelection != null) {
			btnCloseSelection.setOnClickListener(new View.OnClickListener() {
					@Override
					public void onClick(View v) {
						if (queueAdapter != null) {
							queueAdapter.disableMultiSelectMode();
						}
					}
				});
		}
	}

	private void updateSelectionHeader(int selectedCount, List<SongItem> selectedSongs) {
		TextView selectionCountText = findViewById(R.id.selection_count_text);
		TextView selectionDurationText = findViewById(R.id.selection_duration_text);

		if (selectionCountText != null) {
			selectionCountText.setText(selectedCount + " selected");
		}

		if (selectionDurationText != null && selectedSongs != null) {
			long totalDuration = 0;
			for (SongItem song : selectedSongs) {
				totalDuration += song.getDuration();
			}
			selectionDurationText.setText(formatDuration(totalDuration));
		}

		// Update button states
		updateSelectionButtonsState(selectedCount > 0);
	}

	private void updateSelectionHeaderVisibility(boolean isMultiSelectMode) {
		View selectionHeader = findViewById(R.id.selection_header);
		View clearQueueButton = findViewById(R.id.btn_clear_queue);

		if (selectionHeader != null) {
			selectionHeader.setVisibility(isMultiSelectMode ? View.VISIBLE : View.GONE);
		}

		if (clearQueueButton != null) {
			clearQueueButton.setVisibility(isMultiSelectMode ? View.GONE : View.VISIBLE);
		}
	}

	private void updateSelectionButtonsState(boolean hasSelection) {
		Button btnPlaySelected = findViewById(R.id.option_play_selected);
		Button btnRemoveSelected = findViewById(R.id.option_remove_selected);
		Button btnPlayNext = findViewById(R.id.option_play_next);

		if (btnPlaySelected != null) btnPlaySelected.setEnabled(hasSelection);
		if (btnRemoveSelected != null) btnRemoveSelected.setEnabled(hasSelection);
		if (btnPlayNext != null) btnPlayNext.setEnabled(hasSelection);
	}

	private void setupEmptyState(View queueView) {
		View emptyStateContainer = queueView.findViewById(R.id.empty_state_container);
		if (emptyStateContainer != null) {
			// Update empty state based on queue content
			if (queueAdapter != null) {
				emptyStateContainer.setVisibility(
					queueAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE
				);
			}

			// Set up empty state action button if needed
			Button emptyStateButton = queueView.findViewById(R.id.empty_state_action_button);
			if (emptyStateButton != null) {
				emptyStateButton.setOnClickListener(new View.OnClickListener() {
						@Override
						public void onClick(View v) {
							// Close queue and navigate to library
							toggleQueue();
							// Optionally trigger library navigation
							Toast.makeText(PlayerActivity.this, "Browse your music library", Toast.LENGTH_SHORT).show();
						}
					});
			}
		}
	}

	private void clearQueue() {
		try {
			if (audioService != null) {
				audioService.clearQueue();
				if (queueAdapter != null) {
					queueAdapter.updateQueue(new ArrayList<SongItem>());
				}
				Toast.makeText(PlayerActivity.this, "Queue cleared", Toast.LENGTH_SHORT).show();

				// Update empty state
				setupEmptyState(queueContainer);
			}
		} catch (Exception e) {
			Log.e(Constants.TAG_QUEUE, "Error clearing queue", e);
			Toast.makeText(this, "Error clearing queue", Toast.LENGTH_SHORT).show();
		}
	}

	private void startQueueCountdown() {
		// Start or restart the countdown timer for remaining duration
		if (remainingDurationView != null) {
			// You can implement a similar countdown mechanism as in SongsQueueTab
			// This would update the remaining time based on current playback
			updateRemainingTime();
		}
	}

	private void updateRemainingTime() {
		if (remainingDurationView == null || audioService == null) return;

		try {
			long remaining = calculateRemainingTime();
			remainingDurationView.setText("Remaining: " + formatTimeDetailed(remaining));

			// Schedule next update if queue is visible
			if (isQueueVisible) {
				new Handler().postDelayed(new Runnable() {
						@Override
						public void run() {
							updateRemainingTime();
						}
					}, 1000);
			}
		} catch (Exception e) {
			Log.e(Constants.TAG_UI, "Error updating remaining time", e);
		}
	}

	private long calculateRemainingTime() {
		if (audioService == null) return 0;

		long totalDuration = 0;
		long currentPosition = audioService.getCurrentPosition();

		List<SongItem> queue = audioService.getQueue();
		if (queue != null) {
			for (SongItem song : queue) {
				totalDuration += song.getDuration();
			}
		}

		if (currentPosition > 0) {
			totalDuration -= currentPosition;
		}

		return Math.max(0, totalDuration);
	}

	private String formatTimeDetailed(long millis) {
		long totalSeconds = millis / 1000;
		long hours = totalSeconds / 3600;
		long minutes = (totalSeconds % 3600) / 60;
		long seconds = totalSeconds % 60;

		if (hours > 0) {
			return String.format("%02d:%02d:%02d", hours, minutes, seconds);
		} else {
			return String.format("%02d:%02d", minutes, seconds);
		}
	}

	private String formatDuration(long durationMillis) {
		long totalSeconds = durationMillis / 1000;
		long minutes = totalSeconds / 60;
		long seconds = totalSeconds % 60;
		return String.format("%d:%02d", minutes, seconds);
	}

    private void showQueue() {
        if (queueContainer == null || scrollViewContent == null) return;

        try {
            scrollViewContent.setVisibility(View.GONE);
            queueContainer.setVisibility(View.VISIBLE);

            if (queueRecycler == null) {
                initializeQueueView();
            }

            if (queueAdapter != null && audioService != null) {
                List<SongItem> currentQueue = audioService.getQueue();
                queueAdapter.updateQueue(currentQueue);
                updateQueueDurationInfo(currentQueue);
            }

            isQueueVisible = true;

            queueContainer.setAlpha(0f);
            queueContainer.animate()
                .alpha(1f)
                .setDuration(300)
                .start();

            Log.d(TAG, "Queue displayed");
        } catch (Exception e) {
            Log.e(TAG, "Error showing queue", e);
        }
    }

    private void hideQueue() {
        if (queueContainer == null || scrollViewContent == null) return;

        try {
            queueContainer.animate()
                .alpha(0f)
                .setDuration(200)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (!isActivityDestroyed) {
                            queueContainer.setVisibility(View.GONE);
                            scrollViewContent.setVisibility(View.VISIBLE);
                            isQueueVisible = false;
                        }
                    }
                })
                .start();

            Log.d(TAG, "Queue hidden");
        } catch (Exception e) {
            Log.e(TAG, "Error hiding queue", e);
        }
    }

    private void toggleCrossfadeSettings() {
        if (crossFadeSettingsPanel != null) {
            boolean visible = crossFadeSettingsPanel.getVisibility() == View.VISIBLE;
            crossFadeSettingsPanel.setVisibility(visible ? View.GONE : View.VISIBLE);
        }
    }

    private void toggleArtContainer() {
        if (playerContainer != null) {
            boolean visible = playerContainer.getVisibility() == View.VISIBLE;
            playerContainer.setVisibility(visible ? View.GONE : View.VISIBLE);
        }
    }

    private void initializeQueueView() {
        // Implement queue view initialization
    }

    private void updateQueueDurationInfo(List<SongItem> queue) {
        // Implement queue duration info update
    }

    private void handleIntentData(Intent intent) {
        // Implement intent data handling
    }

    // ==================== CONFIGURATION CHANGE HANDLING ====================

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        try {
            getWindowManager().getDefaultDisplay().getMetrics(displayMetrics);
            screenWidth = displayMetrics.widthPixels;
            screenHeight = displayMetrics.heightPixels;
            isLandscapeMode = newConfig.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;

            updateVideoContainerLayout();

            if (surfaceAvailable && isVideoRevealed) {
                applyVideoScaling();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onConfigurationChanged", e);
        }
    }

    private void updateVideoContainerLayout() {
        if (videoSurfaceContainer != null) {
            try {
                ViewGroup.LayoutParams params = videoSurfaceContainer.getLayoutParams();
                if (isLandscapeMode) {
                    params.height = (int) (screenHeight * 0.7);
                } else {
                    params.height = (int) (screenWidth * 0.75);
                }
                videoSurfaceContainer.setLayoutParams(params);
            } catch (Exception e) {
                Log.e(TAG, "Error updating video container layout", e);
            }
        }
    }

    // ==================== INNER CLASSES ====================

    private static class SubtitleItem {
        long startTime;
        long endTime;
        String text;

        SubtitleItem(long start, long end, String text) {
            this.startTime = start;
            this.endTime = end;
            this.text = text;
        }
    }

    @Override
    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
        try {
            if (buttonView == toggleABRepeat) {
                isABRepeatEnabled = isChecked;
                if (audioService != null) {
                    if (isABRepeatEnabled) {
                        audioService.enableABRepeat();
                    } else {
                        audioService.clearRepeatPoints();
                    }
                }
            } else if (buttonView == crossFadeToggle) {
                if (crossfadeConfig != null) {
                    crossfadeConfig.setEnabled(isChecked);
                    crossfadeConfig.saveConfig(PlayerActivity.this);
                    SharedPreferences.Editor ed = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE).edit();
                    ed.putBoolean(Constants.KEY_CROSSFADE_ENABLED, isChecked);
                    ed.apply();
                    if (audioService != null) {
                        audioService.setCrossfadeEnabled(isChecked);
                    }
                    if (crossFadeDurationSeek != null) crossFadeDurationSeek.setEnabled(isChecked);
                    if (crossFadePreviewButton != null) crossFadePreviewButton.setEnabled(isChecked);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onCheckedChanged", e);
        }
    }

    private void attachVideoSurfaceImmediate(android.view.Surface surface) {
        if (audioService != null) {
            audioService.attachSurface(surface);
        }
    }

    private void updateScaleModeIndicator() {
        if (videoScaleText != null) {
            String mode = "";
            switch (currentScaleMode) {
                case SCALE_MODE_FIT:
                    mode = "Fit";
                    break;
                case SCALE_MODE_FILL:
                    mode = "Fill";
                    break;
                case SCALE_MODE_STRETCH:
                    mode = "Stretch";
                    break;
                case SCALE_MODE_ZOOM:
                    mode = "Zoom";
                    break;
                case SCALE_MODE_ORIGINAL:
                    mode = "Original";
                    break;
                case SCALE_MODE_CENTER_CROP:
                    mode = "Center Crop";
                    break;
            }
            videoScaleText.setText(mode);
        }
    }

    private void cycleVideoScaleMode() {
        currentScaleMode = (currentScaleMode + 1) % 6;
        applyVideoScaling();
        updateScaleModeIndicator();
        SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
        prefs.edit().putInt("video_scale_mode", currentScaleMode).apply();
    }

    private void applyVideoScaling() {
        if (surfaceView == null || !surfaceAvailable) return;

        int videoWidth = audioService.getVideoWidth();
        int videoHeight = audioService.getVideoHeight();
        if (videoWidth == 0 || videoHeight == 0) return;

        ViewGroup.LayoutParams params = surfaceView.getLayoutParams();
        float videoAspect = (float) videoWidth / videoHeight;
        float screenAspect = (float) screenWidth / screenHeight;

        switch (currentScaleMode) {
            case SCALE_MODE_FIT:
                if (videoAspect > screenAspect) {
                    params.width = screenWidth;
                    params.height = (int) (screenWidth / videoAspect);
                } else {
                    params.height = screenHeight;
                    params.width = (int) (screenHeight * videoAspect);
                }
                break;
            case SCALE_MODE_FILL:
                params.width = screenWidth;
                params.height = screenHeight;
                break;
            case SCALE_MODE_STRETCH:
                params.width = screenWidth;
                params.height = screenHeight;
                break;
            case SCALE_MODE_ZOOM:
                if (videoAspect > screenAspect) {
                    params.height = screenHeight;
                    params.width = (int) (screenHeight * videoAspect * scaleFactor);
                } else {
                    params.width = screenWidth;
                    params.height = (int) (screenWidth / videoAspect * scaleFactor);
                }
                break;
            case SCALE_MODE_ORIGINAL:
                params.width = videoWidth;
                params.height = videoHeight;
                break;
            case SCALE_MODE_CENTER_CROP:
                if (videoAspect > screenAspect) {
                    params.height = screenHeight;
                    params.width = (int) (screenHeight * videoAspect);
                } else {
                    params.width = screenWidth;
                    params.height = (int) (screenWidth / videoAspect);
                }
                break;
        }

        surfaceView.setLayoutParams(params);
    }

    private boolean shouldShowVideoSurface() {
        return isVideoRevealed && !isAudioMode && (currentSong != null && (currentSong.isVideo() || currentSong.isFromVideo()));
    }

    private void setupGestureControls() {
        // Implement gesture detection for volume, brightness, seek
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        maxVolumeLevel = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();

        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                togglePlaybackState();
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                toggleVideoControlVisibility();
                return true;
            }
        });

        scaleGestureDetector = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                if (currentScaleMode == SCALE_MODE_ZOOM) {
                    scaleFactor *= detector.getScaleFactor();
                    scaleFactor = Math.max(minScale, Math.min(scaleFactor, maxScale));
                    applyVideoScaling();
                    saveZoomScalePreference();
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (gestureDetector != null) gestureDetector.onTouchEvent(event);
        if (scaleGestureDetector != null) scaleGestureDetector.onTouchEvent(event);

        // Implement vertical swipe for volume/brightness, horizontal for seek
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                initialTouchX = event.getX();
                initialTouchY = event.getY();
                initialBrightnessLevel = getWindow().getAttributes().screenBrightness;
                currentVolumeLevel = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                isRightSideControl = initialTouchX > screenWidth / 2;
                isGestureActive = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float deltaX = event.getX() - initialTouchX;
                float deltaY = event.getY() - initialTouchY;
                if (Math.abs(deltaY) > touchSlop && !isGestureActive) {
                    isGestureActive = true;
                    if (isRightSideControl) {
                        // Volume control
                        int volumeDelta = (int) (deltaY / screenHeight * maxVolumeLevel * -1);
                        int newVolume = Math.max(0, Math.min(maxVolumeLevel, currentVolumeLevel + volumeDelta));
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVolume, 0);
                    } else {
                        // Brightness control
                        float brightnessDelta = deltaY / screenHeight * -1;
                        float newBrightness = Math.max(0f, Math.min(1f, initialBrightnessLevel + brightnessDelta));
                        WindowManager.LayoutParams layout = getWindow().getAttributes();
                        layout.screenBrightness = newBrightness;
                        getWindow().setAttributes(layout);
                    }
                } else if (Math.abs(deltaX) > touchSlop && !isGestureActive) {
                    isGestureActive = true;
                    // Seek control
                    int seekDelta = (int) (deltaX / screenWidth * audioService.getDuration());
                    audioService.seekTo(audioService.getCurrentPosition() + seekDelta);
                }
                break;
            case MotionEvent.ACTION_UP:
                isGestureActive = false;
                break;
        }
        return super.onTouchEvent(event);
    }

    protected void setClickable(int id) {
        View v = findViewById(id);
        if (v != null) v.setOnClickListener(this);
    }

    private void updateQueueDurationInfo(ArrayList<SongItem> updatedQueue) {
        // Implement as needed
    }

   /* private void initializeQueueView() {
        queueRecycler = findViewById(R.id.queue_recycler);
        // Set up adapter and layout manager
        queueAdapter = new SongsQueueAdapter(this, new ArrayList<SongItem>(), new SongsQueueAdapter.QueueListener() {
            @Override
            public void onItemClicked(SongItem item) {
                if (audioService != null) audioService.playSong(item);
            }

            @Override
            public void onItemRemoved(SongItem item) {
                if (audioService != null) {
                    audioService.getQueue().remove(item);
                    audioService.onQueueRearranged(audioService.getQueue());
                }
            }
        });
        queueRecycler.setAdapter(queueAdapter);
    }*/

    private void handlgeIntentData(Intent intent) {
        if (intent == null) return;
        // Handle intent extras for song or queue
    }
}
