package com.example.mychatapp;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

public class SettingsActivity extends AppCompatActivity {
    private SharedPreferences prefs;
    private TextView optDark, optLight, optSystem, optFontSm, optFontMd, optFontLg, tvPreviewMsg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        prefs = getSharedPreferences("chat_prefs", MODE_PRIVATE);

        optDark = findViewById(R.id.optDark);
        optLight = findViewById(R.id.optLight);
        optSystem = findViewById(R.id.optSystem);
        optFontSm = findViewById(R.id.optFontSm);
        optFontMd = findViewById(R.id.optFontMd);
        optFontLg = findViewById(R.id.optFontLg);
        tvPreviewMsg = findViewById(R.id.tvPreviewMsg);
        SwitchCompat swEnter = findViewById(R.id.swEnterSend);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        refreshThemeUi();
        refreshFontUi();
        swEnter.setChecked(prefs.getBoolean("enter_to_send", false));
        swEnter.setOnCheckedChangeListener((b, checked) -> prefs.edit().putBoolean("enter_to_send", checked).apply());

        optDark.setOnClickListener(v -> setThemeMode("dark"));
        optLight.setOnClickListener(v -> setThemeMode("light"));
        optSystem.setOnClickListener(v -> setThemeMode("system"));

        optFontSm.setOnClickListener(v -> setFontSize(13.5f));
        optFontMd.setOnClickListener(v -> setFontSize(15f));
        optFontLg.setOnClickListener(v -> setFontSize(17.5f));
    }

    private void setThemeMode(String mode) {
        prefs.edit().putString("theme_mode", mode).apply();
        ChatApp.applySavedTheme(getApplication());
        refreshThemeUi();
    }

    private void refreshThemeUi() {
        String mode = prefs.getString("theme_mode", "dark");
        styleOpt(optDark, "dark".equals(mode));
        styleOpt(optLight, "light".equals(mode));
        styleOpt(optSystem, "system".equals(mode));
    }

    private void setFontSize(float sp) {
        prefs.edit().putFloat("msg_font_sp", sp).apply();
        refreshFontUi();
    }

    private void refreshFontUi() {
        float sp = prefs.getFloat("msg_font_sp", 15f);
        tvPreviewMsg.setTextSize(sp);
        styleOpt(optFontSm, sp < 14f);
        styleOpt(optFontMd, sp >= 14f && sp <= 16f);
        styleOpt(optFontLg, sp > 16f);
    }

    private void styleOpt(TextView tv, boolean active) {
        tv.setBackgroundResource(active ? R.drawable.bg_chip_active : R.drawable.bg_chip);
        tv.setTextColor(ContextCompat.getColor(this, active ? R.color.chip_text_active : R.color.text_secondary));
    }
}
