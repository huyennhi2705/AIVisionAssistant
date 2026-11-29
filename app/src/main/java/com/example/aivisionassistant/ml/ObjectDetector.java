package com.example.aivisionassistant.ml;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.util.Log;
import org.tensorflow.lite.Interpreter;
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;

public class ObjectDetector {
    private Interpreter interpreter;
    private final List<String> labels = new ArrayList<>();
    private final int INPUT_SIZE = 640;
    private final int NUM_CLASSES = 80;

    public ObjectDetector(Context context) throws Exception {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(context.getAssets().open("labels.txt")))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (!line.trim().isEmpty()) labels.add(line.trim());
            }
        }

        FileInputStream fis = new FileInputStream(context.getAssets().openFd("model.tflite").getFileDescriptor());
        FileChannel channel = fis.getChannel();
        MappedByteBuffer modelBuffer = channel.map(FileChannel.MapMode.READ_ONLY,
                context.getAssets().openFd("model.tflite").getStartOffset(),
                context.getAssets().openFd("model.tflite").getDeclaredLength());

        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(4);
        interpreter = new Interpreter(modelBuffer, options);
        Log.d("ObjectDetector", "Load model thành công");
    }

    public List<DetectionResult> detect(Bitmap bitmap, float confidenceThreshold) {
        List<DetectionResult> results = new ArrayList<>();
        if (interpreter == null || bitmap == null) return results;

        try {
            Bitmap resized = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true);
            ByteBuffer input = ByteBuffer.allocateDirect(1 * INPUT_SIZE * INPUT_SIZE * 3 * 4);
            input.order(ByteOrder.nativeOrder());

            int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];
            resized.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);
            for (int pixel : pixels) {
                input.putFloat(((pixel >> 16) & 0xFF) / 255.0f);
                input.putFloat(((pixel >> 8) & 0xFF) / 255.0f);
                input.putFloat((pixel & 0xFF) / 255.0f);
            }
            input.rewind();

            float[][][] output = new float[1][4 + NUM_CLASSES][8400];
            interpreter.run(input, output);
            if (resized != bitmap) resized.recycle();

            for (int i = 0; i < 8400; i++) {
                int bestClass = -1;
                float bestScore = 0f;
                for (int c = 0; c < NUM_CLASSES; c++) {
                    float score = output[0][4 + c][i];
                    if (score > bestScore) {
                        bestScore = score;
                        bestClass = c;
                    }
                }
                // Hạ ngưỡng xuống một chút để bắt được nhiều vật hơn
                if (bestScore >= confidenceThreshold && bestClass >= 0 && bestClass < labels.size()) {
                    float cx = output[0][0][i];
                    float cy = output[0][1][i];
                    float w  = output[0][2][i];
                    float h  = output[0][3][i];

                    if (cx > 1.0f) { cx /= INPUT_SIZE; cy /= INPUT_SIZE; w /= INPUT_SIZE; h /= INPUT_SIZE; }

                    float left   = (cx - w / 2f);
                    float top    = (cy - h / 2f);
                    float right  = (cx + w / 2f);
                    float bottom = (cy + h / 2f);

                    results.add(new DetectionResult(labels.get(bestClass), bestScore, new RectF(left, top, right, bottom), bestClass));
                }
            }
            return applyNMS(results, 0.45f);
        } catch (Exception e) {
            Log.e("ObjectDetector", "Lỗi khi chạy AI: " + e.getMessage());
            return results;
        }
    }

    private List<DetectionResult> applyNMS(List<DetectionResult> dets, float iouThresh) {
        dets.sort((a, b) -> Float.compare(b.confidence, a.confidence));
        List<DetectionResult> kept = new ArrayList<>();
        for (DetectionResult d : dets) {
            boolean suppressed = false;
            for (DetectionResult k : kept) {
                if (k.classId == d.classId && iou(k.boxNorm, d.boxNorm) > iouThresh) {
                    suppressed = true; break;
                }
            }
            if (!suppressed) kept.add(d);
        }
        return kept;
    }

    private float iou(RectF a, RectF b) {
        float il = Math.max(a.left, b.left), it = Math.max(a.top, b.top);
        float ir = Math.min(a.right, b.right), ib = Math.min(a.bottom, b.bottom);
        float inter = Math.max(0, ir - il) * Math.max(0, ib - it);
        float union = a.width() * a.height() + b.width() * b.height() - inter;
        return union > 0 ? inter / union : 0f;
    }

    public void close() {
        if (interpreter != null) interpreter.close();
    }
}