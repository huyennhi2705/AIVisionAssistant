package com.example.aivisionassistant.model.entity;

public class DetectionResult {
    public static final int SOURCE_YOLO = 1;
    public static final int SOURCE_GEMINI = 2;
    private int frameW, frameH;
    private String label;
    private float confidence;
    private float left, top, right, bottom; // toạ độ view
    private float centerX, centerY;
    private float areaRatio;
    private int source;

    public DetectionResult() {}
    public DetectionResult(String label, float conf, float l, float t, float r, float b) {
        this.label = label;
        this.confidence = conf;
        this.left = l; this.top = t; this.right = r; this.bottom = b;
        float w = Math.max(0, r - l), h = Math.max(0, b - t);
        this.centerX = l + w / 2f;
        this.centerY = t + h / 2f;
        this.areaRatio = w * h;
        this.source = SOURCE_YOLO;
    }
    public void setFrame(int w, int h) { frameW = w; frameH = h; }
    public float getCenterXRatio() { return frameW > 0 ? centerX / frameW : 0.5f; }
    public float getAreaFraction() { return (frameW > 0 && frameH > 0) ? areaRatio / (frameW * (float) frameH) : 0f; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public float getConfidence() { return confidence; }
    public void setConfidence(float c) { this.confidence = c; }
    public float getLeft() { return left; }
    public float getTop() { return top; }
    public float getRight() { return right; }
    public float getBottom() { return bottom; }
    public float getCenterX() { return centerX; }
    public float getCenterY() { return centerY; }
    public float getAreaRatio() { return areaRatio; }
    public int getSource() { return source; }
    public void setSource(int s) { this.source = s; }
}