package com.example.aivisionassistant.model.entity;

public class UserSettings {

    public static final int FEEDBACK_ALL = 1;
    public static final int FEEDBACK_HAPTIC_ONLY = 2;
    public static final int FEEDBACK_VOICE_ONLY = 3;

    public static final int AI_OFFLINE = 1;
    public static final int AI_HYBRID = 2;
    public static final int AI_CLOUD_PREFERRED = 3;

    public static final int CONTRAST_HIGH = 1;
    public static final int CONTRAST_EXTREME = 2;

    public static final int FONT_LARGE = 1;
    public static final int FONT_XLARGE = 2;
    public static final int FONT_XXLARGE = 3;

    private float ttsSpeed = 1.0f;
    private int feedbackMode = FEEDBACK_ALL;
    private boolean autoTorch = true;
    private float confidence = 0.50f;
    private String sosPhone = "";
    private int contrast = CONTRAST_HIGH;
    private int fontScale = FONT_XLARGE;
    private int aiMode = AI_HYBRID;

    public float getTtsSpeed() { return ttsSpeed; }
    public void setTtsSpeed(float v) { this.ttsSpeed = v; }
    public int getFeedbackMode() { return feedbackMode; }
    public void setFeedbackMode(int v) { this.feedbackMode = v; }
    public boolean isAutoTorch() { return autoTorch; }
    public void setAutoTorch(boolean v) { this.autoTorch = v; }
    public float getConfidence() { return confidence; }
    public void setConfidence(float v) { this.confidence = v; }
    public String getSosPhone() { return sosPhone; }
    public void setSosPhone(String v) { this.sosPhone = v; }
    public int getContrast() { return contrast; }
    public void setContrast(int v) { this.contrast = v; }
    public int getFontScale() { return fontScale; }
    public void setFontScale(int v) { this.fontScale = v; }
    public int getAiMode() { return aiMode; }
    public void setAiMode(int v) { this.aiMode = v; }
}