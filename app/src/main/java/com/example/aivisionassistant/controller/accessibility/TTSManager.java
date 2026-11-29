package com.example.aivisionassistant.controller.accessibility;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import java.util.Locale;

public class TTSManager {
    private static TTSManager instance;
    private TextToSpeech tts;
    private boolean isReady = false;
    private String pendingText = null;
    private float currentSpeed = 1.0f;

    public static TTSManager getInstance(Context context) {
        if (instance == null) {
            instance = new TTSManager(context.getApplicationContext());
        }
        return instance;
    }

    private TTSManager(Context context) {
        tts = new TextToSpeech(context, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = tts.setLanguage(new Locale("vi", "VN"));
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.US);
                }
                tts.setSpeechRate(currentSpeed);
                isReady = true;
                Log.d("TTSManager", "TTS đã sẵn sàng");
                if (pendingText != null) {
                    speak(pendingText, true);
                    pendingText = null;
                }
            } else {
                Log.e("TTSManager", "TTS Init Failed");
            }
        });
    }

    public void speak(String text, boolean flush) {
        if (text == null || text.isEmpty()) return;
        if (!isReady) {
            Log.d("TTSManager", "Chưa sẵn sàng, lưu tạm: " + text);
            pendingText = text;
            return;
        }
        Log.d("TTSManager", "Đang đọc: " + text);
        int queueMode = flush ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD;
        tts.speak(text, queueMode, null, "tts_id");
    }

    public void stop() {
        if (tts != null) tts.stop();
    }

    public void setSpeed(float speed) {
        this.currentSpeed = speed;
        if (tts != null && isReady) {
            tts.setSpeechRate(speed);
        }
    }
}