package com.example.aivisionassistant.callback;

public interface GeminiCallback {
    void onGeminiSuccess(String text);
    void onGeminiError(String message);
}