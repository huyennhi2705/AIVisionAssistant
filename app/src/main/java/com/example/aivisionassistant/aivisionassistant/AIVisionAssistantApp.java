package com.example.aivisionassistant;

import android.app.Application;
import android.util.Log;

import com.example.aivisionassistant.controller.accessibility.TTSManager;
import com.example.aivisionassistant.model.repository.SettingsRepository;

public class AIVisionAssistantApp extends Application {

    private static final String TAG = "AIVisionAssistantApp";
    private static AIVisionAssistantApp instance;

    public static AIVisionAssistantApp getInstance() { return instance; }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        Log.i(TAG, "Application onCreate");
        // Khởi tạo sớm singleton — đảm bảo TTS sẵn sàng cho mọi Activity/Fragment
        SettingsRepository.getInstance(this);
        TTSManager.getInstance(this);
    }
}