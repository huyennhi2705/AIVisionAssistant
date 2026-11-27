package com.example.aivisionassistant.controller.accessibility;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.callback.SpeechCallback;

import java.util.ArrayList;
import java.util.Locale;

public class SpeechManager {

    private final Context ctx;
    private SpeechRecognizer recognizer;
    private SpeechCallback callback;

    public SpeechManager(Context c) { this.ctx = c.getApplicationContext(); }

    public void startListening(SpeechCallback cb) {
        this.callback = cb;
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            if (cb != null) cb.onSpeechError(-1, ctx.getString(R.string.voice_error_unavailable));
            return;
        }
        stop();
        recognizer = SpeechRecognizer.createSpeechRecognizer(ctx);
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle p) {
                if (callback != null) callback.onReadyForSpeech();
            }
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float rms) {
                if (callback != null) callback.onRmsChanged(rms);
            }
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onError(int code) {
                if (callback != null) callback.onSpeechError(code, mapError(code));
            }
            @Override public void onResults(Bundle results) {
                ArrayList<String> list = results.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION);
                if (list != null && !list.isEmpty() && callback != null) {
                    callback.onSpeechResult(list.get(0));
                } else if (callback != null) {
                    callback.onSpeechError(-1, ctx.getString(R.string.voice_error_no_match));
                }
                if (callback != null) callback.onSpeechEnd();
            }
            @Override public void onPartialResults(Bundle p) {}
            @Override public void onEvent(int t, Bundle p) {}
        });

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN");
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        recognizer.startListening(intent);
    }

    private String mapError(int code) {
        switch (code) {
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return ctx.getString(R.string.voice_error_no_match);
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                return ctx.getString(R.string.voice_error_network);
            case SpeechRecognizer.ERROR_AUDIO:
                return ctx.getString(R.string.voice_error_audio);
            case SpeechRecognizer.ERROR_CLIENT:
                return ctx.getString(R.string.voice_error_client);
            case SpeechRecognizer.ERROR_SERVER:
                return ctx.getString(R.string.voice_error_server);
            default:
                return ctx.getString(R.string.voice_error_no_match);
        }
    }

    public void stop() {
        if (recognizer != null) {
            try {
                recognizer.stopListening();
                recognizer.cancel();
                recognizer.destroy();
            } catch (Exception ignored) {}
            recognizer = null;
        }
    }
}