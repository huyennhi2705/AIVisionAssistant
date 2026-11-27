package com.example.aivisionassistant.controller.accessibility;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.util.Log;

import java.util.Locale;

public class TTSManager {

    private static final String TAG = "TTSManager";
    private static TTSManager instance;

    private TextToSpeech tts;
    private boolean ready = false;
    private float speed = 1.0f;
    private float pitch = 1.0f;

    public static synchronized TTSManager getInstance(Context c) {
        if (instance == null) instance = new TTSManager(c.getApplicationContext());
        return instance;
    }

    private TTSManager(Context c) {
        tts = new TextToSpeech(c, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int r = tts.setLanguage(new Locale("vi", "VN"));
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.US);
                    Log.w(TAG, "vi-VN not available, fallback US");
                }
                tts.setSpeechRate(speed);
                tts.setPitch(pitch);
                ready = true;
            } else {
                Log.e(TAG, "TTS init failed");
            }
        });
    }

    public boolean isReady() { return ready; }

    public void setSpeed(float s) {
        speed = Math.max(0.5f, Math.min(2.0f, s));
        if (tts != null) tts.setSpeechRate(speed);
    }

    public void setPitch(float p) {
        pitch = Math.max(0.5f, Math.min(2.0f, p));
        if (tts != null) tts.setPitch(pitch);
    }

    /** Đọc với QUEUE_FLUSH (mặc định) hoặc QUEUE_ADD. */
    public void speak(String text, boolean flush) {
        if (!ready || text == null || text.isEmpty()) return;
        tts.speak(text, flush ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD,
                null, "tts_" + System.currentTimeMillis());
    }

    public void stop() {
        if (tts != null) tts.stop();
    }

    public void shutdown() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        ready = false;
        instance = null;
    }
}