package com.alexa.alexa.activity;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.alexa.alexa.Constants;
import com.alexa.alexa.R;
import com.alexa.alexa.ThemeManager;
import com.alexa.alexa.view.TintedImageView;

public class BaseActivity extends Activity implements View.OnClickListener {

    protected Context ctx;
    protected InputMethodManager ims;
    private boolean themeable = false;

    // Broadcast receivers for theme and color changes
    private final BroadcastReceiver accentColorReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Constants.ACTION_ACCENT_COLOR_CHANGED.equals(intent.getAction())) {
                applyThemeAndAccentColor();
            }
        }
    };

    private final BroadcastReceiver themeChangedReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Constants.ACTION_THEME_CHANGED.equals(intent.getAction())) {
                applyThemeAndAccentColor();
            }
        }
    };

    private final BroadcastReceiver systemThemeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_CONFIGURATION_CHANGED.equals(intent.getAction())) {
                applyThemeAndAccentColor();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        this.ctx = getApplicationContext();
        ims = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        applyThemeAndAccentColor();
    }

    protected void enableFullScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setFlags(
				WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
				WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            );
            getWindow().setNavigationBarColor(Color.TRANSPARENT);
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            if (!isDarkTheme()) {
                getWindow().getDecorView().setSystemUiVisibility(
					View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
					View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
					View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                );
            } else {
                getWindow().getDecorView().setSystemUiVisibility(
					View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
					View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                );
            }
        }
    }

    private boolean isDarkTheme() {
        SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
        boolean followSystem = prefs.getBoolean(Constants.PREF_FOLLOW_SYSTEM_THEME, true);
        if (followSystem) {
            int nightModeFlags = getResources().getConfiguration().uiMode &
				Configuration.UI_MODE_NIGHT_MASK;
            return nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
        } else {
            return prefs.getBoolean(Constants.PREF_THEME_INVERTED, false);
        }
    }

    protected void applyThemeAndAccentColor() {
        SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
        int accentColor = prefs.getInt(Constants.PREF_ACCENT_COLOR, getDefaultAccentColor());
        boolean themeInverted = prefs.getBoolean(Constants.PREF_THEME_INVERTED, false);
        boolean followSystemTheme = prefs.getBoolean(Constants.PREF_FOLLOW_SYSTEM_THEME, true);
        String customTheme = prefs.getString(Constants.PREF_CUSTOM_THEME, "default");

        boolean finalThemeInverted = followSystemTheme ? isSystemDarkTheme() : themeInverted;
        ThemeManager.setTheme(this, finalThemeInverted, accentColor, customTheme);

        enableFullScreen();
        updateBackgroundColor(finalThemeInverted);
        applyAccentColorToAllViews(finalThemeInverted);
        onThemeApplied(finalThemeInverted, accentColor);
    }

    private void updateBackgroundColor(boolean isDarkTheme) {
        int backgroundColor = isDarkTheme ?
			Color.parseColor("#121212") : Color.parseColor("#FFFFFF");

        getWindow().setBackgroundDrawable(new ColorDrawable(backgroundColor));
        View rootView = getWindow().getDecorView().findViewById(android.R.id.content);
        if (rootView != null) {
            rootView.setBackgroundColor(backgroundColor);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(isDarkTheme ? Color.BLACK : Color.WHITE);
            getWindow().setNavigationBarColor(isDarkTheme ? Color.BLACK : Color.WHITE);

            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
            if (!isDarkTheme) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
    }

    public boolean isSystemDarkTheme() {
        int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
    }

    protected void applyAccentColorToAllViews(boolean isDarkTheme) {
        SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
        int accentColor = prefs.getInt(Constants.PREF_ACCENT_COLOR, getDefaultAccentColor());
        applyAccentColorToTintedImageViews(accentColor);
        onAccentColorChanged(accentColor, isDarkTheme);
    }

    private void applyAccentColorToTintedImageViews(int accentColor) {
        View rootView = getWindow().getDecorView().findViewById(android.R.id.content);
        if (rootView instanceof ViewGroup) {
            applyTintToAllTintedImageViews((ViewGroup) rootView, accentColor);
        }
    }
	public void showKeyboard(View v){
        v.requestFocus();
        ims.showSoftInput(v,InputMethodManager.SHOW_IMPLICIT);
    }

	protected void setClickable(int resid){
        findViewById(resid).setOnClickListener(this);
    }
	public void showView(View v){
        v.setVisibility(View.VISIBLE);
    }

    public void hideView(int resid){
        hideView(findViewById(resid));
    }

    public void hideView(View v){
        v.setVisibility(View.GONE);
    }
	protected <T extends View> T findView(int id) {
        return findViewById(id);
    }
	protected void setThemeable(boolean themeable) {
        this.themeable = themeable;
    }

    protected boolean isThemeable() {
        return themeable;
    }
	public void startActivity(Class<?> clazz){
        startActivity(new Intent(this, clazz));
    }
    
	
    private void applyTintToAllTintedImageViews(ViewGroup parent, int color) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child instanceof TintedImageView) {
                TintedImageView tintedView = (TintedImageView) child;
                tintedView.setTint(color);
                tintedView.setVisibility(View.VISIBLE);
            } else if (child instanceof ViewGroup) {
                applyTintToAllTintedImageViews((ViewGroup) child, color);
            }
        }
    }

    protected void onThemeApplied(boolean isDarkTheme, int accentColor) {}
    protected void onAccentColorChanged(int accentColor, boolean isDarkTheme) {
        updateTextViewsForContrast(isDarkTheme);
    }

    private void updateTextViewsForContrast(boolean isDarkTheme) {
        int textColor = isDarkTheme ? Color.WHITE : Color.BLACK;
        updateAllTextViews(textColor);
    }

    private void updateAllTextViews(int textColor) {
        View rootView = getWindow().getDecorView().findViewById(android.R.id.content);
        if (rootView instanceof ViewGroup) {
            updateTextViewsInViewGroup((ViewGroup) rootView, textColor);
        }
    }

    private void updateTextViewsInViewGroup(ViewGroup parent, int textColor) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child instanceof TextView) {
                ((TextView) child).setTextColor(textColor);
            } else if (child instanceof ViewGroup) {
                updateTextViewsInViewGroup((ViewGroup) child, textColor);
            }
        }
    }

    protected int getDefaultAccentColor() {
        return getResources().getColor(R.color.colorAccent);
    }

    protected void broadcastAccentColorChange() {
        Intent intent = new Intent(Constants.ACTION_ACCENT_COLOR_CHANGED);
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent);
    }

    protected void broadcastThemeChange() {
        Intent intent = new Intent(Constants.ACTION_THEME_CHANGED);
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter systemThemeFilter = new IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED);
        registerReceiver(systemThemeReceiver, systemThemeFilter);
        LocalBroadcastManager.getInstance(this).registerReceiver(accentColorReceiver,
																 new IntentFilter(Constants.ACTION_ACCENT_COLOR_CHANGED));
        LocalBroadcastManager.getInstance(this).registerReceiver(themeChangedReceiver,
																 new IntentFilter(Constants.ACTION_THEME_CHANGED));
        applyThemeAndAccentColor();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { unregisterReceiver(systemThemeReceiver); } catch (Exception ignored) {}
        LocalBroadcastManager.getInstance(this).unregisterReceiver(accentColorReceiver);
        LocalBroadcastManager.getInstance(this).unregisterReceiver(themeChangedReceiver);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ctx = null;
        ims = null;
    }

    @Override
    public void onClick(View v) {}
}
