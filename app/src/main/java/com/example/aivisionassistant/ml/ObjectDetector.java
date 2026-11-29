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
    private boolean closed = false;
    private boolean inputNchw = true;
    private float padX, padY, contentW = INPUT_SIZE, contentH = INPUT_SIZE;

    public ObjectDetector(Context context) throws Exception {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(context.getAssets().open("labels.txt")))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String l = line.trim();
                // Chuẩn hóa tên nhãn không chuẩn COCO
                if (l.equals("mouse computer") || l.equals("computer mouse")) l = "mouse";
                labels.add(l);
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
        int[] in = interpreter.getInputTensor(0).shape();
        inputNchw = in.length == 4 && in[1] == 3;
        Log.d("ObjectDetector", "Load model thành công, input=" + java.util.Arrays.toString(in) + " nchw=" + inputNchw);
    }

    public synchronized List<DetectionResult> detect(Bitmap bitmap, float confidenceThreshold) {
        List<DetectionResult> results = new ArrayList<>();
        if (closed || interpreter == null || bitmap == null) return results;

        try {
            // Letterbox: giữ tỉ lệ ảnh, đệm viền xám, tránh méo vật thể làm giảm độ chính xác
            float scale = INPUT_SIZE / (float) Math.max(bitmap.getWidth(), bitmap.getHeight());
            int newW = Math.round(bitmap.getWidth() * scale);
            int newH = Math.round(bitmap.getHeight() * scale);
            padX = (INPUT_SIZE - newW) / 2f;
            padY = (INPUT_SIZE - newH) / 2f;
            contentW = newW; contentH = newH;
            Bitmap resized = Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(resized);
            canvas.drawColor(android.graphics.Color.rgb(114, 114, 114));
            Bitmap scaled = Bitmap.createScaledBitmap(bitmap, newW, newH, true);
            canvas.drawBitmap(scaled, padX, padY, null);
            if (scaled != bitmap) scaled.recycle();
            ByteBuffer input = ByteBuffer.allocateDirect(1 * INPUT_SIZE * INPUT_SIZE * 3 * 4);
            input.order(ByteOrder.nativeOrder());

            int n = INPUT_SIZE * INPUT_SIZE;
            int[] pixels = new int[n];
            resized.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);
            if (inputNchw) {
                // Model này nhận [1,3,640,640]: toàn bộ kênh R, rồi G, rồi B
                java.nio.FloatBuffer fb = input.asFloatBuffer();
                for (int i = 0; i < n; i++) {
                    int p = pixels[i];
                    fb.put(i,         ((p >> 16) & 0xFF) / 255.0f);
                    fb.put(n + i,     ((p >> 8) & 0xFF) / 255.0f);
                    fb.put(2 * n + i, (p & 0xFF) / 255.0f);
                }
            } else {
                for (int p : pixels) {
                    input.putFloat(((p >> 16) & 0xFF) / 255.0f);
                    input.putFloat(((p >> 8) & 0xFF) / 255.0f);
                    input.putFloat((p & 0xFF) / 255.0f);
                }
            }
            input.rewind();

            float[][][] output = new float[1][4 + NUM_CLASSES][8400];
            interpreter.run(input, output);
            resized.recycle();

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

                    if (cx > 1.0f || cy > 1.0f || w > 1.0f || h > 1.0f) { cx /= INPUT_SIZE; cy /= INPUT_SIZE; w /= INPUT_SIZE; h /= INPUT_SIZE; }

                    // Từ hệ tọa độ letterbox 0..1 về hệ tọa độ ảnh gốc 0..1
                    float left   = ((cx - w / 2f) * INPUT_SIZE - padX) / contentW;
                    float top    = ((cy - h / 2f) * INPUT_SIZE - padY) / contentH;
                    float right  = ((cx + w / 2f) * INPUT_SIZE - padX) / contentW;
                    float bottom = ((cy + h / 2f) * INPUT_SIZE - padY) / contentH;

                    results.add(new DetectionResult(labels.get(bestClass), bestScore,
                            new RectF(Math.max(0f, left), Math.max(0f, top), Math.min(1f, right), Math.min(1f, bottom)), bestClass));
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

    /** synchronized: đợi lượt detect đang chạy xong rồi mới đóng, tránh crash native của TFLite. */
    public synchronized void close() {
        closed = true;
        if (interpreter != null) { interpreter.close(); interpreter = null; }
    }
}