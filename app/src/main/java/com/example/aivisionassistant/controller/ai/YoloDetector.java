package com.example.aivisionassistant.controller.ai;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.Log;

import com.example.aivisionassistant.model.entity.DetectionResult;

import org.tensorflow.lite.Interpreter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

public class YoloDetector {

    private static final String TAG = "YoloDetector";
    private int inputSize = ModelConfig.INPUT_SIZE;
    private boolean inputNchw = false;
    private Interpreter interpreter;
    private List<String> labels = new ArrayList<>();
    private float confidenceThreshold = ModelConfig.CONFIDENCE_THRESHOLD;
    private int[] outputShape;
    private boolean outputIsChannelFirst = true; // [1, 84, 8400] => channel-first
    private final boolean ready;

    public YoloDetector(Context c) {
        boolean ok = false;
        try {
            interpreter = new Interpreter(loadModelFile(c));
            labels = loadLabels(c);
            outputShape = interpreter.getOutputTensor(0).shape();int[] in = interpreter.getInputTensor(0).shape(); // [1,H,W,3] hoặc [1,3,H,W]
            inputNchw = in.length == 4 && in[1] == 3;
            inputSize = inputNchw ? in[2] : in[1];
            Log.i(TAG, "YOLO input shape: " + java.util.Arrays.toString(in)
                    + " nchw=" + inputNchw + " size=" + inputSize);

            // Heuristic: [1,84,8400] channel-first; [1,8400,84] channel-last
            outputIsChannelFirst = outputShape.length == 3
                    && outputShape[1] < outputShape[2];
            Log.i(TAG, "YOLO output shape: " + java.util.Arrays.toString(outputShape)
                    + " channelFirst=" + outputIsChannelFirst
                    + " labels=" + labels.size());
            ok = true;
        } catch (Exception e) {
            Log.e(TAG, "init failed", e);
        }
        ready = ok;
    }

    public boolean isReady() { return ready; }

    public void setConfidenceThreshold(float t) { this.confidenceThreshold = t; }

    private ByteBuffer loadModelFile(Context c) throws Exception {
        try (java.io.InputStream is = c.getAssets().open("model.tflite")) {
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) baos.write(buf, 0, n);
            byte[] data = baos.toByteArray();
            ByteBuffer bb = ByteBuffer.allocateDirect(data.length)
                    .order(ByteOrder.nativeOrder());
            bb.put(data);
            bb.rewind();
            return bb;
        }
    }

    private List<String> loadLabels(Context c) throws Exception {
        List<String> out = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(c.getAssets().open("labels.txt")))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.trim().isEmpty()) out.add(line.trim());
            }
        }
        return out;
    }

    public List<DetectionResult> detect(Bitmap bitmap, int viewWidth, int viewHeight) {
        List<DetectionResult> out = new ArrayList<>();
        if (!ready || bitmap == null) return out;

        Bitmap resized = Bitmap.createScaledBitmap(bitmap, inputSize, inputSize, true);
        int n = inputSize * inputSize;
        int[] pixels = new int[n];
        resized.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize);
        ByteBuffer input = ByteBuffer.allocateDirect(4 * n * 3).order(ByteOrder.nativeOrder());
        if (inputNchw) {
            java.nio.FloatBuffer fb = input.asFloatBuffer();
            for (int i = 0; i < n; i++) {
                int p = pixels[i];
                fb.put(i,         ((p >> 16) & 0xFF) / 255f);
                fb.put(n + i,     ((p >> 8) & 0xFF) / 255f);
                fb.put(2 * n + i, (p & 0xFF) / 255f);
            }
        } else {
            for (int p : pixels) {
                input.putFloat(((p >> 16) & 0xFF) / 255f);
                input.putFloat(((p >> 8) & 0xFF) / 255f);
                input.putFloat((p & 0xFF) / 255f);
            }
        }
        input.rewind();
        if (resized != bitmap) resized.recycle();

        float[][][] output;
        if (outputIsChannelFirst) {
            // [1, 84, N]  → 84 = 4 bbox + 80 class
            int attrs = outputShape[1];
            int nDet  = outputShape[2];
            output = new float[1][attrs][nDet];
        } else {
            // [1, N, 84]
            int nDet  = outputShape[1];
            int attrs = outputShape[2];
            output = new float[1][nDet][attrs];
        }
        try {
            interpreter.run(input, output);
        } catch (Exception e) {
            Log.e(TAG, "run failed", e);
            return out;
        }

        int attrs = outputIsChannelFirst ? outputShape[1] : outputShape[2];
        int nDet  = outputIsChannelFirst ? outputShape[2] : outputShape[1];
        List<float[]> raw = new ArrayList<>(); // [cx, cy, w, h, conf, classId]
        for (int i = 0; i < nDet; i++) {
            float maxCoord = 0f;
            for (float[] r : raw) maxCoord = Math.max(maxCoord, Math.max(r[2], r[3]));
            if (!raw.isEmpty() && maxCoord <= 2f) {
                for (float[] r : raw) {
                    r[0] *= inputSize; r[1] *= inputSize;
                    r[2] *= inputSize; r[3] *= inputSize;
                }
            }
            Log.d(TAG, "candidates=" + raw.size() + " thr=" + confidenceThreshold);
            float cx, cy, w, h;
            int bestCls = -1; float bestConf = 0f;
            if (outputIsChannelFirst) {
                cx = output[0][0][i];
                cy = output[0][1][i];
                w  = output[0][2][i];
                h  = output[0][3][i];
                for (int c = 4; c < attrs; c++) {
                    if (output[0][c][i] > bestConf) {
                        bestConf = output[0][c][i];
                        bestCls = c - 4;
                    }
                }
            } else {
                cx = output[0][i][0];
                cy = output[0][i][1];
                w  = output[0][i][2];
                h  = output[0][i][3];
                for (int c = 4; c < attrs; c++) {
                    if (output[0][i][c] > bestConf) {
                        bestConf = output[0][i][c];
                        bestCls = c - 4;
                    }
                }
            }
            if (bestConf >= confidenceThreshold && bestCls >= 0) {
                raw.add(new float[]{cx, cy, w, h, bestConf, bestCls});
            }
        }

        // NMS
        List<float[]> kept = nms(raw, ModelConfig.IOU_THRESHOLD, ModelConfig.MAX_DETECTIONS);

        float sx = viewWidth  / (float) inputSize;
        float sy = viewHeight / (float) inputSize;

        for (float[] d : kept) {
            float cx = d[0] * sx, cy = d[1] * sy;
            float w  = d[2] * sx, h  = d[3] * sy;
            int cls = (int) d[5];
            String label = (cls >= 0 && cls < labels.size()) ? labels.get(cls) : "object";
            DetectionResult r = new DetectionResult(
                    label, d[4],
                    cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
            out.add(r);
        }
        return out;
    }

    private List<float[]> nms(List<float[]> boxes, float iouThreshold, int maxOut) {
        List<float[]> sorted = new ArrayList<>(boxes);
        sorted.sort((a, b) -> Float.compare(b[4], a[4]));
        List<float[]> kept = new ArrayList<>();
        for (float[] b : sorted) {
            boolean keep = true;
            for (float[] k : kept) {
                if (iou(b, k) > iouThreshold) { keep = false; break; }
            }
            if (keep) {
                kept.add(b);
                if (kept.size() >= maxOut) break;
            }
        }
        return kept;
    }

    private float iou(float[] a, float[] b) {
        float ax1 = a[0] - a[2] / 2, ay1 = a[1] - a[3] / 2;
        float ax2 = a[0] + a[2] / 2, ay2 = a[1] + a[3] / 2;
        float bx1 = b[0] - b[2] / 2, by1 = b[1] - b[3] / 2;
        float bx2 = b[0] + b[2] / 2, by2 = b[1] + b[3] / 2;
        float ix1 = Math.max(ax1, bx1), iy1 = Math.max(ay1, by1);
        float ix2 = Math.min(ax2, bx2), iy2 = Math.min(ay2, by2);
        float iw = Math.max(0, ix2 - ix1), ih = Math.max(0, iy2 - iy1);
        float inter = iw * ih;
        float ua = (ax2 - ax1) * (ay2 - ay1) + (bx2 - bx1) * (by2 - by1) - inter;
        return ua <= 0 ? 0 : inter / ua;
    }

    public void close() {
        if (interpreter != null) {
            interpreter.close();
            interpreter = null;
        }
    }
}