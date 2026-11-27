package com.example.aivisionassistant.callback;

public interface SpeechCallback {
    void onReadyForSpeech();
    void onSpeechResult(String text);
    void onSpeechError(int errorCode, String message);
    void onSpeechEnd();
    void onRmsChanged(float rms);
}