package com.example.aivisionassistant.logic;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.util.Log;

import java.util.Locale;

public class VoiceGuide {

    private static final String TAG = "VoiceGuide";
    private static final long MIN_REPEAT_INTERVAL_MS = 2500;

    public interface ReadyCallback { void onReady(); }

    private TextToSpeech tts;
    private boolean ready = false;
    private String pendingMessage = null;
    private String lastMessage = "";
    private long lastTime = 0;
    private float rate = 1.0f;

    public VoiceGuide(Context ctx, ReadyCallback cb) {
        tts = new TextToSpeech(ctx.getApplicationContext(), status -> {
            if (status == TextToSpeech.SUCCESS) {
                int r = tts.setLanguage(new Locale("vi", "VN"));
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.US);
                }
                tts.setSpeechRate(rate);
                ready = true;
                if (pendingMessage != null) {
                    tts.speak(pendingMessage, TextToSpeech.QUEUE_FLUSH, null, "pending");
                    pendingMessage = null;
                }
                if (cb != null) cb.onReady();
            } else {
                Log.e(TAG, "TTS init failed, status=" + status);
            }
        });
    }

    public void speak(String message) {
        if (message == null || message.isEmpty()) return;
        if (!ready) { pendingMessage = message; return; }
        long now = System.currentTimeMillis();
        if (message.equals(lastMessage) && now - lastTime < MIN_REPEAT_INTERVAL_MS) return;
        lastMessage = message;
        lastTime = now;
        tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "guide");
    }

    public void speakUrgent(String message) {
        if (message == null || message.isEmpty()) return;
        if (!ready) { pendingMessage = message; return; }
        lastMessage = message;
        lastTime = System.currentTimeMillis();
        tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "urgent");
    }

    public void stop() {
        if (tts != null) tts.stop();
        lastMessage = "";
    }

    public void setRate(float r) {
        rate = r;
        if (tts != null) tts.setSpeechRate(r);
    }

    /** CHỈ gọi khi app sắp bị kill — KHÔNG gọi trong Fragment.onDestroyView. */
    public void release() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
            ready = false;
        }
    }
}