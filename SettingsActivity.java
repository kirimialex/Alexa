package com.alexa.alexa.activity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.Toast;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.alexa.alexa.Constants;
import com.alexa.alexa.R;
import com.alexa.alexa.ThemeManager;
import com.alexa.alexa.adapters.ColorAdapter;

import java.util.HashMap;
import java.util.Map;

public class SettingsActivity extends BaseActivity implements ColorAdapter.OnColorClickListener {

    private Map<String, SettingsTab> tabs = new HashMap<>();
    private LinearLayout tabContainer;
    private boolean isTabOpen = false;

    private Switch themeSwitch;
    private Switch systemThemeSwitch;
   /* private Button btnSave;
    private Button btnCancel;
    private Button btnBlueTheme;
    private Button btnPlutoTheme;*/

    @Override
    public void onCreate(Bundle savedInstanceState) {
        setThemeable(true);
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
        boolean themeInverted = prefs.getBoolean(Constants.PREF_THEME_INVERTED, false);
        int accentColor = prefs.getInt(Constants.PREF_ACCENT_COLOR, Color.WHITE);
        String customTheme = prefs.getString(Constants.PREF_CUSTOM_THEME, "default");
        boolean followSystem = prefs.getBoolean(Constants.PREF_FOLLOW_SYSTEM_THEME, true);

        ThemeManager.setTheme(this, followSystem ? isSystemDarkTheme() : themeInverted, accentColor, customTheme);

        setContentView(R.layout.activity_settings);
        tabContainer = findViewById(R.id.tabContainer);
        initTabs();
       // setupListeners();
    }

    private void initTabs() {
        registerTab("interface", new SettingsTab(getLayoutInflater().inflate(R.layout.tab_interface, null)));
        registerTab("library", new SettingsTab(getLayoutInflater().inflate(R.layout.tab_library, null)));
        registerTab("headset", new SettingsTab(getLayoutInflater().inflate(R.layout.tab_headset, null)));
        registerTab("notifications", new SettingsTab(getLayoutInflater().inflate(R.layout.tab_notifications, null)));

        findViewById(R.id.interface_button).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTab("interface"); }
        });

        findViewById(R.id.library_button).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTab("library"); }
        });

        findViewById(R.id.headset_button).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTab("headset"); }
        });

        findViewById(R.id.notifications_button).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTab("notifications"); }
        });
    }

    private void registerTab(String name, SettingsTab tab) {
        tabs.put(name, tab);
    }

    private void showTab(String name) {
        if (tabs.containsKey(name)) {
            SettingsTab tab = tabs.get(name);
            tabContainer.removeAllViews();
            tabContainer.addView(tab.getView());
            isTabOpen = true;

            if ("interface".equals(name)) {
                View interfaceView = tab.getView();
                RecyclerView colorRecyclerView = interfaceView.findViewById(R.id.recyclerView_colors);
                setupColorPicker(colorRecyclerView);

                systemThemeSwitch = interfaceView.findViewById(R.id.system_theme_switch);
                themeSwitch = interfaceView.findViewById(R.id.theme_switch);
             /*   btnBlueTheme = interfaceView.findViewById(R.id.btn_blue);
                btnPlutoTheme = interfaceView.findViewById(R.id.btn_pluto);*/

               // setupTabListeners();
             //   setupThemeVariantButtons();
            }
        }
    }

    private void setupTabListeners() {
        if (systemThemeSwitch != null && themeSwitch != null) {
            SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
            boolean followSystemTheme = prefs.getBoolean(Constants.PREF_FOLLOW_SYSTEM_THEME, true);
            boolean themeInverted = prefs.getBoolean(Constants.PREF_THEME_INVERTED, false);

            systemThemeSwitch.setChecked(followSystemTheme);
            themeSwitch.setChecked(themeInverted);
            themeSwitch.setEnabled(!followSystemTheme);

            systemThemeSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    ThemeManager.saveFollowSystemTheme(SettingsActivity.this, isChecked);
                    themeSwitch.setEnabled(!isChecked);
                    broadcastThemeChange();
                    recreateActivity();
                }
            });

            themeSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    if (!systemThemeSwitch.isChecked()) {
                        ThemeManager.saveThemePreference(SettingsActivity.this, isChecked);
                        broadcastThemeChange();
                        recreateActivity();
                    }
                }
            });
        }
    }

 /*   private void setupThemeVariantButtons() {
        if (btnBlueTheme != null) {
            btnBlueTheme.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ThemeManager.saveCustomTheme(SettingsActivity.this, "blue");
                    Toast.makeText(SettingsActivity.this, "Blue theme applied", Toast.LENGTH_SHORT).show();
                    broadcastThemeChange();
                    recreateActivity();
                }
            });
        }

        if (btnPlutoTheme != null) {
            btnPlutoTheme.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ThemeManager.saveCustomTheme(SettingsActivity.this, "pluto");
                    Toast.makeText(SettingsActivity.this, "Pluto theme applied", Toast.LENGTH_SHORT).show();
                    broadcastThemeChange();
                    recreateActivity();
                }
            });
        }
    }
*/
    private void closeTab() {
        tabContainer.removeAllViews();
        isTabOpen = false;
    }

    @Override
    public void onBackPressed() {
        if (isTabOpen) closeTab();
        else super.onBackPressed();
    }

    private void setupColorPicker(RecyclerView colorRecyclerView) {
        int[] colors = {Color.RED, Color.GREEN, Color.WHITE, Color.BLUE, Color.BLACK, Color.YELLOW, Color.CYAN, Color.MAGENTA};
        colorRecyclerView.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        ColorAdapter colorAdapter = new ColorAdapter(this, colors, this);
        colorRecyclerView.setAdapter(colorAdapter);
    }
/*
    private void setupListeners() {
        btnSave = findViewById(R.id.btn_save);
        btnCancel = findViewById(R.id.btn_cancel);

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveSettings(); }
        });

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
    }
*/
    @Override
    public void onColorClick(int color) {
        ThemeManager.saveAccentColorPreference(this, color);
        broadcastAccentColorChange();
        recreateActivity();
    }

    private void recreateActivity() {
        Intent intent = new Intent(this, SettingsActivity.class);
        startActivity(intent);
        overridePendingTransition(0, 0);
        finish();
    }

    private void saveSettings() {
        Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onThemeApplied(boolean isDarkTheme, int accentColor) {}
    @Override
    protected void onAccentColorChanged(int accentColor, boolean isDarkTheme) {}

    private static class SettingsTab {
        private final View view;
        public SettingsTab(View view) { this.view = view; }
        public View getView() { return view; }
    }
}
