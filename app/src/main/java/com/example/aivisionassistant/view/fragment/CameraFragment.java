package com.example.aivisionassistant.view.fragment;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.controller.accessibility.TTSManager;
import com.example.aivisionassistant.controller.voice.VoiceAssistantController;
import com.example.aivisionassistant.controller.voice.VoiceState;
import com.example.aivisionassistant.logic.TargetParser;
import com.example.aivisionassistant.ml.DetectionResult;
import com.example.aivisionassistant.model.entity.ScanHistory;
import com.example.aivisionassistant.model.repository.HistoryRepository;
import com.example.aivisionassistant.ml.ObjectDetector;
import com.example.aivisionassistant.view.overlay.OverlayView;
import com.google.common.util.concurrent.ListenableFuture;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Màn hình Camera: nhận diện vật thể + tìm đồ vật bằng giọng nói.
 * Fragment chỉ lo camera/nhận diện/hướng dẫn; toàn bộ micro + TTS do VoiceAssistantController điều phối.
 */
public class CameraFragment extends Fragment {

    private PreviewView previewView;
    private OverlayView overlayView;
    private TextView tvStatus;
    private Button btnVoiceSearch, btnStop, btnCancel;

    // true = tab Camera (chỉ nhận diện & đọc), false = tab Tìm kiếm (tìm đồ vật bằng giọng nói)
    private boolean recognizeOnly = false;

    private ExecutorService cameraExecutor;
    private volatile ObjectDetector detector;
    private ImageAnalysis imageAnalysis;
    private VoiceAssistantController voice;
    private final AtomicBoolean isProcessing = new AtomicBoolean(false);

    // ---- Trạng thái tìm kiếm ----
    private volatile Set<String> targets = new LinkedHashSet<>();
    private String targetViet = "";
    private boolean targetLocked = false;       // đang khóa (khung vàng)
    private boolean lockAnnounced = false;      // đã đọc câu "Đã khóa mục tiêu"
    private long searchStartTime = 0;          // lúc bắt đầu tìm, để tính thời gian tìm thấy
    private boolean historySaved = false;       // mỗi lượt tìm chỉ lưu một thẻ lịch sử
    private long lastSeenTargetTime = 0;
    private long lastGuideTime = 0;
    private String lastGuideText = "";

    // ---- Mô tả chung khi không tìm gì ----
    private long lastDescribeTime = 0;
    private String lastDescribeText = "";

    private static final Set<String> SMALL = new HashSet<>(Arrays.asList(
            "mouse", "cell phone", "cup", "remote", "bottle", "scissors", "toothbrush", "spoon",
            "fork", "knife", "book", "clock", "wine glass", "keyboard"));

    // Hộp thoại nhận giọng nói của Google (dự phòng khi SpeechRecognizer trong app báo lỗi)
    private final ActivityResultLauncher<Intent> dialogLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
                if (voice != null) voice.handleDialogResult(r.getResultCode(), r.getData());
            });

    private final ActivityResultLauncher<String> micPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (voice == null) return;
                if (granted) voice.start(); else voice.onPermissionDenied();
            });

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_camera, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        super.onViewCreated(v, s);

        previewView = v.findViewById(R.id.previewView);
        overlayView = v.findViewById(R.id.overlayView);
        tvStatus = v.findViewById(R.id.tvSearchStatus);
        btnVoiceSearch = v.findViewById(R.id.btnVoiceSearch);
        btnStop = v.findViewById(R.id.btnStop);
        btnCancel = v.findViewById(R.id.btnCancel);

        Bundle args = getArguments();
        recognizeOnly = args != null && args.getBoolean("recognizeOnly", false);
        if (recognizeOnly) {
            btnVoiceSearch.setVisibility(View.GONE);   // chế độ nhận diện không cần nói lệnh
            tvStatus.setText("Chế độ nhận diện");
        } else {
            tvStatus.setText("Chế độ tìm kiếm");
        }

        cameraExecutor = Executors.newSingleThreadExecutor();

        voice = new VoiceAssistantController(requireContext(),
                TTSManager.getInstance(requireContext()), new VoiceAssistantController.Listener() {
            @Override public void onStateChanged(VoiceState state, String message) { renderState(state, message); }
            @Override public void onCommand(String text) { handleCommand(text); }
            @Override public void onLaunchRecognizerDialog(Intent intent) {
                try {
                    dialogLauncher.launch(intent);
                } catch (Exception e) {
                    Log.e("CameraFragment", "Không mở được hộp thoại giọng nói", e);
                    voice.onDialogUnavailable();
                }
            }
        });

        voice.say(recognizeOnly
                ? "Chế độ nhận diện. Mình sẽ đọc các đồ vật trước mặt bạn."
                : "Chế độ tìm kiếm. Hãy bấm nút lớn màu xanh, ĐỌC ĐỂ TÌM KIẾM, rồi nói tên đồ vật.", true);

        cameraExecutor.execute(() -> {
            try {
                detector = new ObjectDetector(requireContext());
            } catch (Exception e) {
                Log.e("CameraFragment", "Lỗi tải model", e);
                runOnUi(() -> voice.say("Không tải được mô hình nhận diện", true));
            }
        });

        btnVoiceSearch.setOnClickListener(x -> onVoiceButton());
        btnStop.setOnClickListener(x -> {
            voice.stop();
            clearSearch();
        });
        btnCancel.setOnClickListener(x -> {
            voice.cancel();
            clearSearch();
            voice.say("Đã hủy thao tác.", true);
        });

        startCamera();
    }

    // ===================== Giọng nói =====================

    private void onVoiceButton() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
            return;
        }
        clearSearch();
        voice.start();
    }

    /** Hiển thị trạng thái; message == null thì giữ nguyên chữ đang có. */
    private void renderState(VoiceState state, String message) {
        if (tvStatus == null) return;
        if (state == VoiceState.LISTENING) {
            tvStatus.setCompoundDrawablePadding(16);
            tvStatus.setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_btn_speak_now, 0, 0, 0);
        } else {
            tvStatus.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
        }
        if (message != null) tvStatus.setText(message);
        btnVoiceSearch.setEnabled(state != VoiceState.LISTENING);
    }

    /** Một câu lệnh hợp lệ từ người dùng. */
    private void handleCommand(String raw) {
        TargetParser.Result r = TargetParser.parse(raw);
        resetSearchState();
        if (r.isEmpty()) {
            tvStatus.setText("Mình nghe được: " + raw);
            voice.say("Mình nghe được: " + raw + ". Nhưng chưa biết đó là đồ vật nào. "
                    + "Hãy bấm nút ĐỌC ĐỂ TÌM KIẾM và nói lại, ví dụ: tìm chuột, tìm điện thoại.", true);
            return;
        }
        targets = r.labels;
        targetViet = r.displayName();
        searchStartTime = System.currentTimeMillis();
        historySaved = false;
        String msg = "Bạn nói: " + raw + ".\nĐang tìm kiếm " + targetViet + ", vui lòng chờ trong giây lát.";
        voice.say("Bạn nói: " + raw + ". Đang tìm kiếm " + targetViet
                + ", vui lòng chờ trong giây lát. Hãy từ từ xoay camera xung quanh.", true);
        tvStatus.setText(msg);
    }

    private void resetSearchState() {
        targets = new LinkedHashSet<>();
        targetViet = "";
        targetLocked = false;
        lockAnnounced = false;
        historySaved = false;
        lastSeenTargetTime = 0;
        lastGuideTime = 0;
        lastGuideText = "";
        lastDescribeText = "";
        lastDescribeTime = System.currentTimeMillis();
        if (overlayView != null) overlayView.setLocked(null);
    }

    private void clearSearch() {
        resetSearchState();
    }

    // ===================== Camera =====================

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> f = ProcessCameraProvider.getInstance(requireContext());
        f.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = f.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                imageAnalysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .build();
                imageAnalysis.setAnalyzer(cameraExecutor, this::analyze);

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageAnalysis);
            } catch (Exception e) {
                Log.e("CameraFragment", "Lỗi camera", e);
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void analyze(ImageProxy proxy) {
        ObjectDetector det = detector;
        if (det == null || isProcessing.get()) {
            proxy.close();
            return;
        }
        isProcessing.set(true);

        Bitmap bmp = null;
        try {
            ImageProxy.PlaneProxy[] planes = proxy.getPlanes();
            ByteBuffer buffer = planes[0].getBuffer();
            int pixelStride = planes[0].getPixelStride();
            int rowStride = planes[0].getRowStride();
            int rowPadding = rowStride - pixelStride * proxy.getWidth();

            Bitmap fullBmp = Bitmap.createBitmap(proxy.getWidth() + rowPadding / pixelStride, proxy.getHeight(), Bitmap.Config.ARGB_8888);
            fullBmp.copyPixelsFromBuffer(buffer);
            bmp = Bitmap.createBitmap(fullBmp, 0, 0, proxy.getWidth(), proxy.getHeight());

            int rotation = proxy.getImageInfo().getRotationDegrees();
            if (rotation != 0) {
                Matrix matrix = new Matrix();
                matrix.postRotate(rotation);
                Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), matrix, true);
                if (rotated != bmp) bmp.recycle();
                bmp = rotated;
            }
        } catch (Exception e) {
            Log.e("CameraFragment", "Lỗi chuyển đổi ảnh", e);
        } finally {
            proxy.close();
        }

        if (bmp == null) {
            isProcessing.set(false);
            return;
        }

        Bitmap finalBmp = bmp;
        try {
            cameraExecutor.execute(() -> {
                List<DetectionResult> results = det.detect(finalBmp, targets.isEmpty() ? 0.25f : 0.15f);
                finalBmp.recycle();
                runOnUi(() -> {
                    if (overlayView == null) { isProcessing.set(false); return; }
                    overlayView.setDetections(results);
                    handleResults(results);
                    isProcessing.set(false);
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            // Fragment đang bị hủy: executor đã đóng
            finalBmp.recycle();
            isProcessing.set(false);
        }
    }

    // ===================== Lịch sử =====================

    /** Lưu lượt tìm thành công; hiện ở tab Lịch sử dưới dạng thẻ. */
    private void saveHistory(DetectionResult d, long now) {
        if (!isAdded()) return;
        historySaved = true;
        ScanHistory h = new ScanHistory();
        h.setObjectName(d.vietnameseName);
        h.setTimestamp(now);
        h.setStatus("SUCCESS");
        h.setSearchDuration(Math.max(0, now - searchStartTime) / 1000.0);
        h.setContextNote("Ở " + positionOf(d).replaceFirst("^ở ", "")
                + " - độ tin cậy " + Math.round(d.confidence * 100) + "%");
        h.setConfidence(Math.round(d.confidence * 100));
        h.setDirection(positionOf(d).replaceFirst("^ở ", ""));
        h.setDistance(distanceOf(d));
        HistoryRepository.getInstance(requireContext()).insert(h);
        Log.d("CameraFragment", "Đã lưu lịch sử: " + d.vietnameseName);
    }
    private String distanceOf(DetectionResult d) {
        float area = d.areaRatio();
        float k = SMALL.contains(d.englishName) ? 0.25f : 1f;
        if (area >= 0.30f * k) return "Ngay trước mặt";
        if (area >= 0.10f * k) return "Khoảng một sải tay";
        if (area >= 0.03f * k) return "Khoảng 2 đến 3 bước";
        return "Còn xa";
    }
    // ===================== Hướng dẫn / mô tả =====================

    /** Vị trí vật trong khung hình: trái/phải/giữa và trên/dưới. */
    private String positionOf(DetectionResult d) {
        float cx = d.centerX(), cy = d.centerY();
        String h = cx < 0.33f ? "bên trái" : (cx > 0.67f ? "bên phải" : "");
        String v = cy < 0.33f ? "phía trên" : (cy > 0.67f ? "phía dưới" : "");
        if (h.isEmpty() && v.isEmpty()) return "ở giữa";
        if (h.isEmpty()) return v;
        if (v.isEmpty()) return h;
        return v + " " + h;
    }

    /** Lời hướng dẫn di chuyển tới vật đã khóa; arrived[0] = true nếu đã tới nơi. */
    private String guidanceFor(DetectionResult d, boolean[] arrived) {
        float cx = d.centerX(), cy = d.centerY();
        float area = d.areaRatio();
        float k = SMALL.contains(d.englishName) ? 0.25f : 1f;
        boolean centered = cx >= 0.35f && cx <= 0.65f;

        if (!centered) {
            return cx < 0.35f ? "Xoay người sang trái một chút." : "Xoay người sang phải một chút.";
        }
        if (area >= 0.30f * k) {
            arrived[0] = true;
            return "Bạn đã đến nơi. " + d.vietnameseName + " ở ngay trước mặt, hãy đưa tay ra.";
        }
        String vert = cy < 0.30f ? " Đồ vật ở phía trên, hãy hướng camera lên cao." :
                (cy > 0.70f ? " Đồ vật ở phía dưới, hãy hạ camera xuống thấp." : "");
        if (area >= 0.10f * k) return "Còn khoảng một sải tay. Bước thêm một bước nhỏ." + vert;
        if (area >= 0.03f * k) return "Còn khoảng hai đến ba bước. Đi thẳng." + vert;
        return "Còn xa. Đi thẳng về phía trước." + vert;
    }

    private void handleResults(List<DetectionResult> results) {
        if (voice == null || overlayView == null) return;
        // Micro đang mở / đang xử lý lệnh: không đổi chữ trên màn hình, không đọc gì
        VoiceState vs = voice.getState();
        if (vs == VoiceState.LISTENING || vs == VoiceState.PROCESSING
                || vs == VoiceState.STOPPED || vs == VoiceState.PAUSED) return;

        long t = System.currentTimeMillis();
        Set<String> tg = targets;

        if (!tg.isEmpty()) {
            List<DetectionResult> only = new ArrayList<>();
            for (DetectionResult d : results) if (tg.contains(d.englishName)) only.add(d);

            if (only.isEmpty()) {
                // Mất dấu ngắn (dưới 1,5 giây) thì giữ nguyên khóa để khỏi nhấp nháy
                if (targetLocked && t - lastSeenTargetTime < 1500) return;
                if (targetLocked) {
                    targetLocked = false;
                    lockAnnounced = false;
                    overlayView.setLocked(null);
                    tvStatus.setText("Mất dấu: " + targetViet);
                    voice.say("Mất dấu " + targetViet + ". Hãy xoay camera chậm lại.", false);
                    lastDescribeTime = t;
                } else if (t - lastDescribeTime > 8000) {
                    if (voice.say("Chưa thấy " + targetViet + ". Hãy xoay camera chậm hơn.", false)) {
                        tvStatus.setText("Đang tìm: " + targetViet);
                        lastDescribeTime = t;
                    }
                }
                return;
            }

            only.sort((a, b) -> Float.compare(b.areaRatio(), a.areaRatio()));
            DetectionResult best = only.get(0);
            lastSeenTargetTime = t;
            targetLocked = true;
            overlayView.setLocked(best);
            // Tìm thấy chắc chắn → lưu một thẻ vào Lịch sử (chỉ một lần cho mỗi lượt tìm)
            if (!historySaved && best.confidence >= 0.35f) saveHistory(best, t);

            boolean[] arrived = {false};
            String guide = guidanceFor(best, arrived);
            String text = lockAnnounced ? guide
                    : "Đã khóa mục tiêu: " + best.vietnameseName + " " + positionOf(best) + ". " + guide;
            tvStatus.setText(guide);

            boolean changed = !guide.equals(lastGuideText);
            if (t - lastGuideTime < (changed ? 2500 : 5000)) return;
            if (voice.say(text, false)) {
                lockAnnounced = true;
                lastGuideTime = t;
                lastGuideText = guide;
                if (arrived[0]) {
                    // Đã tới nơi: kết thúc tìm kiếm, giữ khung vàng cho người dùng thấy
                    targets = new LinkedHashSet<>();
                    targetLocked = false;
                }
            }
            return;
        }

        // Chế độ tìm kiếm: chưa có lệnh thì im lặng, chờ người dùng bấm nút và nói
        if (!recognizeOnly) return;

        // ---- Chế độ nhận diện: mô tả những gì đang thấy ----
        if (results.isEmpty()) {
            if (t - lastDescribeTime > 8000
                    && voice.say("Đang quét. Chưa thấy vật thể rõ ràng.", false)) {
                tvStatus.setText("Đang quét. Chưa thấy vật thể rõ ràng.");
                lastDescribeTime = t;
            }
            return;
        }
        if (t - lastDescribeTime < 4000) return;

        results.sort((a, b) -> Float.compare(b.areaRatio(), a.areaRatio()));
        List<String> parts = new ArrayList<>();
        Set<String> seenPos = new HashSet<>();
        for (DetectionResult d : results) {
            String pos = positionOf(d);
            if (!seenPos.add(d.englishName + "|" + pos)) continue;
            parts.add(d.vietnameseName + " " + pos);
            if (parts.size() >= 4) break;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(i == parts.size() - 1 ? " và " : ", ");
            sb.append(parts.get(i));
        }
        sb.append(".");
        String text = sb.toString();
        if (!text.equals(lastDescribeText) && voice.say(text, false)) {
            lastDescribeText = text;
            lastDescribeTime = t;
            tvStatus.setText(text);
        }
    }

    // ===================== Vòng đời =====================

    private void runOnUi(Runnable r) {
        if (isAdded() && getActivity() != null) getActivity().runOnUiThread(r);
    }

    /** App ra nền / tắt màn hình: tắt micro + TTS, không tự bật lại. */
    @Override
    public void onStop() {
        super.onStop();
        if (voice != null) voice.pause();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (voice != null) { voice.release(); voice = null; }
        shutdownDetection();
    }

    /**
     * Tắt nhận diện an toàn: ngắt luồng ảnh trước, rồi đóng model NGAY TRÊN luồng camera
     * (xếp hàng sau lượt detect đang chạy) để không bao giờ đóng model khi TFLite đang chạy.
     */
    private void shutdownDetection() {
        if (imageAnalysis != null) {
            try { imageAnalysis.clearAnalyzer(); } catch (Exception ignored) {}
        }
        ExecutorService ex = cameraExecutor;
        if (ex == null) return;
        try {
            ex.execute(() -> {
                ObjectDetector d = detector;
                detector = null;
                if (d != null) d.close();
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {}
        ex.shutdown();
    }
}