package com.example.aivisionassistant.controller.ai;

import android.os.Handler;
import android.os.Looper;
import android.content.Context;
import android.graphics.Bitmap;
import android.util.Log;

import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.callback.DetectionCallback;
import com.example.aivisionassistant.callback.GeminiCallback;
import com.example.aivisionassistant.controller.camera.CameraAnalyzer;
import com.example.aivisionassistant.model.entity.DetectionResult;
import com.example.aivisionassistant.model.repository.DetectionRepository;
import com.example.aivisionassistant.model.repository.SettingsRepository;
import com.example.aivisionassistant.utils.Constants;
import com.example.aivisionassistant.utils.NetworkUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class DetectionManager {

    private static final String TAG = "DetectionManager";

    private final Context ctx;
    private final SettingsRepository settings;
    private final YoloDetector yolo;
    private final GeminiHelper gemini;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy = new AtomicBoolean(false);
    private final DetectionRepository cache = DetectionRepository.getInstance();

    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile Bitmap latestFrame; // ảnh camera mới nhất, dùng để gửi Gemini
    private volatile boolean stopped = false;

    private String targetLabel = null;
    private int consecutiveFrames = 0;
    private String lastStableLabel = null;
    private CameraAnalyzer analyzer;
    private ImageAnalysis analysis;

    public DetectionManager(Context c, SettingsRepository s) {
        this.ctx = c.getApplicationContext();
        this.settings = s;
        this.yolo = new YoloDetector(c);
        this.gemini = new GeminiHelper();
    }

    public void setTargetLabel(String label) {
        this.targetLabel = label == null ? null : label.toLowerCase();
        consecutiveFrames = 0;
        lastStableLabel = null;
    }

    public void startAnalysis(ImageAnalysis imageAnalysis, DetectionCallback cb) {
        this.analysis = imageAnalysis;
        analyzer = new CameraAnalyzer((bmp, proxy) -> handleFrame(bmp, proxy, cb));
        imageAnalysis.setAnalyzer(executor, analyzer);
    }

    private void handleFrame(Bitmap bmp, ImageProxy proxy, DetectionCallback cb) {
        try {
            if (busy.getAndSet(true)) { proxy.close(); return; }

            latestFrame = bmp;
            int viewW = bmp.getWidth(), viewH = bmp.getHeight();
            yolo.setConfidenceThreshold(settings.getConfidence());
            List<DetectionResult> all = yolo.detect(bmp, viewW, viewH);

            // Nếu có target → chỉ giữ vật gần tên target
            List<DetectionResult> filtered = new ArrayList<>();
            if (targetLabel != null) {
                for (DetectionResult r : all) {
                    if (r.getLabel().toLowerCase().contains(targetLabel)) filtered.add(r);
                }
            } else {
                filtered.addAll(all);
            }

            // Bộ lọc 3-frame liên tiếp
            if (!filtered.isEmpty()) {
                String top = filtered.get(0).getLabel();
                if (top.equals(lastStableLabel)) {
                    consecutiveFrames++;
                } else {
                    consecutiveFrames = 1;
                    lastStableLabel = top;
                }
            } else {
                consecutiveFrames = 0;
            }

            List<DetectionResult> out = (consecutiveFrames >= Constants.STABLE_FRAMES)
                    ? filtered : new ArrayList<>();
            cache.setLatest(out);
            // Giao diện, radar và giọng đọc chỉ được cập nhật trên luồng chính
            main.post(() -> { if (!stopped) cb.onDetectionResult(out); });
        } catch (Exception e) {
            Log.e(TAG, "handleFrame error", e);
            main.post(() -> {
                if (!stopped) cb.onDetectionError("Lỗi xử lý hình ảnh: " + e.getMessage());
            });
        } finally {
            try { proxy.close(); } catch (Exception ignored) {}
            busy.set(false);
            if (analyzer != null) analyzer.notifyConsumed();
        }
    }

    public void describeScene(Context c, String query, GeminiCallback cb) {
        if (!checkGeminiReady(c, cb)) return;
        if (settings.getAiMode() == com.example.aivisionassistant.model.entity.UserSettings.AI_OFFLINE) {
            cb.onGeminiError("Chế độ AI hiện tại là Offline. Vào Cài đặt để bật Hybrid nếu muốn dùng mô tả.");
            return;
        }
        askWithFrame(c, query != null ? query : c.getString(R.string.gemini_prompt_describe), cb, 10);
    }

    public void readText(Context c, GeminiCallback cb) {
        if (!checkGeminiReady(c, cb)) return;
        askWithFrame(c, c.getString(R.string.gemini_prompt_read_text), cb, 10);
    }

    public void identifyObject(Context c, GeminiCallback cb) {
        if (!checkGeminiReady(c, cb)) return;
        askWithFrame(c, c.getString(R.string.gemini_prompt_identify), cb, 10);
    }

    /** Hỏi bằng chữ, không kèm ảnh (dùng ở màn hình Chi tiết, nơi không có camera). */
    public void askText(Context c, String question, GeminiCallback cb) {
        if (!checkGeminiReady(c, cb)) return;
        gemini.askWithImage(null, question + " Trả lời bằng tiếng Việt, tối đa 2 câu.", null, cb);
    }

    /** Chờ camera có ảnh (tối đa khoảng 5 giây) rồi gửi kèm câu hỏi. */
    private void askWithFrame(Context c, String prompt, GeminiCallback cb, int retries) {
        if (stopped) return;
        Bitmap frame = latestFrame;
        if (frame != null) {
            gemini.askWithImage(c.getString(R.string.gemini_system_prompt), prompt, frame, cb);
        } else if (retries > 0) {
            main.postDelayed(() -> askWithFrame(c, prompt, cb, retries - 1), 500);
        } else {
            cb.onGeminiError("Chưa lấy được hình ảnh từ camera. Vui lòng thử lại.");
        }
    }

    private boolean checkGeminiReady(Context c, GeminiCallback cb) {
        if (!gemini.isConfigured()) {
            cb.onGeminiError(c.getString(R.string.gemini_no_api_key));
            return false;
        }
        if (!NetworkUtils.isOnline(c)) {
            cb.onGeminiError(c.getString(R.string.gemini_no_internet));
            return false;
        }
        return true;
    }

    public void stop() {
        stopped = true;
        main.removeCallbacksAndMessages(null);
        latestFrame = null;
        if (analysis != null) analysis.clearAnalyzer();
        if (analyzer != null) analyzer.release();
        executor.shutdownNow();
    }
}