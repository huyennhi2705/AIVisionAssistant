package com.example.aivisionassistant;

import android.app.Application;
import android.util.Log;

import com.example.aivisionassistant.logic.VoiceGuide;

public class AIVisionAssistantApp extends Application {

    private static final String TAG = "AIVisionAssistantApp";
    private static volatile VoiceGuide voiceGuide;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "Application onCreate");
        // Khởi tạo DUY NHẤT 1 VoiceGuide cho toàn bộ vòng đời app
        voiceGuide = new VoiceGuide(this, () -> Log.i(TAG, "TTS engine ready"));
    }

    /** Toàn app dùng chung — KHÔNG tự new VoiceGuide ở Activity/Fragment. */
    public static VoiceGuide voice() {
        return voiceGuide;
    }

    @Override
    public void onTerminate() {
        super.onTerminate();
        if (voiceGuide != null) {
            voiceGuide.release();
            voiceGuide = null;
        }
    }
}