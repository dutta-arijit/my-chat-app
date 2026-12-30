package com.example.mychatapp;

import android.app.Application;
import android.content.SharedPreferences;
import androidx.appcompat.app.AppCompatDelegate;

public class ChatApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        applySavedTheme(this);
    }

    public static void applySavedTheme(Application app) {
        SharedPreferences prefs = app.getSharedPreferences("chat_prefs", MODE_PRIVATE);
        String mode = prefs.getString("theme_mode", "dark");
        if ("light".equals(mode)) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        else if ("system".equals(mode)) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        else AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
    }
}
