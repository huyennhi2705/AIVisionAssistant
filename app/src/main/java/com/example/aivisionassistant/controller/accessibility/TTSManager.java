package com.example.aivisionassistant.controller.accessibility;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bộ đọc giọng nói (singleton). Giữ nguyên API cũ speak(text, flush), stop(), setSpeed();
 * thêm speak(text, flush, onFinished) để biết khi nào đọc xong / bị ngắt / lỗi.
 * Callback luôn được gọi trên luồng chính, đúng một lần cho mỗi câu.
 */
public class TTSManager {
    private static final String TAG = "TTSManager";
    private static TTSManager instance;

    private TextToSpeech tts;
    private boolean isReady = false;
    private float currentSpeed = 1.0f;

    private String pendingText = null;
    private boolean pendingFlush = true;
    private Runnable pendingCallback = null;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Runnable> callbacks = new ConcurrentHashMap<>();
    private int counter = 0;
    private volatile String currentId = null;
    private volatile boolean speaking = false;

    public static synchronized TTSManager getInstance(Context context) {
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
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) { if (id != null && id.equals(currentId)) speaking = true; }
                    @Override public void onDone(String id) { finish(id); }
                    @Override public void onError(String id) { finish(id); }
                    @Override public void onError(String id, int errorCode) { finish(id); }
                    @Override public void onStop(String id, boolean interrupted) { finish(id); }
                });
                isReady = true;
                Log.d(TAG, "TTS đã sẵn sàng");
                if (pendingText != null) {
                    String t = pendingText; boolean f = pendingFlush; Runnable c = pendingCallback;
                    pendingText = null; pendingCallback = null;
                    speak(t, f, c);
                }
            } else {
                Log.e(TAG, "TTS Init Failed");
                // Không đọc được thì vẫn phải báo "xong" để luồng giọng nói không bị treo
                if (pendingCallback != null) main.post(pendingCallback);
                pendingText = null; pendingCallback = null;
            }
        });
    }

    private void finish(String id) {
        if (id == null) return;
        if (id.equals(currentId)) speaking = false;
        Runnable r = callbacks.remove(id);
        if (r != null) main.post(r);
    }

    public void speak(String text, boolean flush) {
        speak(text, flush, null);
    }

    /** Đọc text; onFinished chạy (luồng chính) khi đọc xong, bị ngắt hoặc lỗi. */
    public void speak(String text, boolean flush, Runnable onFinished) {
        if (text == null || text.isEmpty()) {
            if (onFinished != null) main.post(onFinished);
            return;
        }
        if (!isReady) {
            Log.d(TAG, "Chưa sẵn sàng, lưu tạm: " + text);
            if (pendingCallback != null) main.post(pendingCallback); // câu cũ bị thay thế
            pendingText = text;
            pendingFlush = flush;
            pendingCallback = onFinished;
            return;
        }
        Log.d(TAG, "Đang đọc: " + text);
        String id = "tts_" + (++counter);
        if (onFinished != null) callbacks.put(id, onFinished);
        currentId = id;
        int queueMode = flush ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD;
        int r = tts.speak(text, queueMode, null, id);
        if (r != TextToSpeech.SUCCESS) {
            speaking = false;
            finish(id);
        }
    }

    public boolean isSpeaking() { return speaking; }

    public void stop() {
        pendingText = null;
        if (pendingCallback != null) { main.post(pendingCallback); pendingCallback = null; }
        speaking = false;
        if (tts != null) tts.stop();   // onStop sẽ gọi các callback còn lại
    }

    public void setSpeed(float speed) {
        this.currentSpeed = speed;
        if (tts != null && isReady) {
            tts.setSpeechRate(speed);
        }
    }
}