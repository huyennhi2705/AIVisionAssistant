package com.example.aivisionassistant.view.fragment;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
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
import com.example.aivisionassistant.ml.DetectionResult;
import com.example.aivisionassistant.ml.ObjectDetector;
import com.example.aivisionassistant.ml.VietnameseLabels;
import com.example.aivisionassistant.view.overlay.OverlayView;
import com.google.common.util.concurrent.ListenableFuture;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class CameraFragment extends Fragment {
    private PreviewView previewView;
    private OverlayView overlayView;
    private TextView tvStatus;
    private Button btnVoiceSearch, btnStop;
    private ExecutorService cameraExecutor;
    private ObjectDetector detector;
    private TTSManager tts;
    private SpeechRecognizer speechRecognizer;
    private final AtomicBoolean isProcessing = new AtomicBoolean(false);

    private long lastDescribeTime = 0;
    private String lastDescribeText = "";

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

        cameraExecutor = Executors.newSingleThreadExecutor();
        tts = TTSManager.getInstance(requireContext());
        tts.speak("Camera đã sẵn sàng", true);

        cameraExecutor.execute(() -> {
            try {
                detector = new ObjectDetector(requireContext());
            } catch (Exception e) {
                Log.e("CameraFragment", "Lỗi tải model", e);
                runOnUi(() -> tts.speak("Không tải được mô hình nhận diện", true));
            }
        });

        initSpeechRecognizer();

        btnVoiceSearch.setOnClickListener(x -> startListening());
        btnStop.setOnClickListener(x -> {
            tts.stop();
            if (speechRecognizer != null) speechRecognizer.cancel();
            tvStatus.setText("Sẵn sàng");
        });

        startCamera();
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> f = ProcessCameraProvider.getInstance(requireContext());
        f.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = f.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        // QUAN TRỌNG: Ép xuất ra định dạng RGBA để không dùng YUV Decoder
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
        if (detector == null || isProcessing.get()) {
            proxy.close();
            return;
        }
        isProcessing.set(true);

        Bitmap bmp = null;
        try {
            // Chuyển trực tiếp từ RGBA buffer sang Bitmap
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
        cameraExecutor.execute(() -> {
            // Hạ ngưỡng xuống 0.30f để dễ nhận diện
            List<DetectionResult> results = detector.detect(finalBmp, 0.30f);
            finalBmp.recycle();
            runOnUi(() -> {
                overlayView.setDetections(results);
                handleResults(results);
                isProcessing.set(false);
            });
        });
    }

    private void handleResults(List<DetectionResult> results) {
        if (results.isEmpty()) {
            // Nếu chưa thấy gì, thỉnh thoảng đọc "Đang quét"
            long now = System.currentTimeMillis();
            if (now - lastDescribeTime > 6000) {
                tts.speak("Đang quét. Chưa thấy vật thể rõ ràng.", false);
                lastDescribeTime = now;
            }
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastDescribeTime < 4000) return;

        results.sort((a, b) -> Float.compare(b.areaRatio(), a.areaRatio()));
        StringBuilder sb = new StringBuilder("Trước mặt có ");
        int count = Math.min(2, results.size());
        for (int i = 0; i < count; i++) {
            DetectionResult d = results.get(i);
            sb.append(VietnameseLabels.toVietnamese(d.englishName));
            if (i == 0 && count > 1) sb.append(" và ");
        }
        sb.append(".");

        String text = sb.toString();
        if (!text.equals(lastDescribeText)) {
            lastDescribeText = text;
            lastDescribeTime = now;
            tts.speak(text, true);
            tvStatus.setText(text);
        }
    }

    private void initSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(requireContext())) {
            tvStatus.setText("Máy không hỗ trợ Micro");
            return;
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(requireContext());
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) { tvStatus.setText("Mời bạn nói..."); }
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onError(int error) {
                String errMsg = "Lỗi: " + error;
                if (error == SpeechRecognizer.ERROR_NO_MATCH) errMsg = "Không nghe rõ";
                if (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) errMsg = "Bạn chưa nói";
                if (error == SpeechRecognizer.ERROR_NETWORK) errMsg = "Lỗi mạng Google";

                Log.e("CameraFragment", "Lỗi nghe: " + errMsg);
                tvStatus.setText(errMsg);
                tts.speak(errMsg, true);
            }
            @Override public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) {
                    String q = matches.get(0).toLowerCase(Locale.ROOT);
                    tvStatus.setText("Bạn tìm: " + q);
                    tts.speak("Đang tìm " + q, true);
                }
            }
            @Override public void onPartialResults(Bundle partialResults) {}
            @Override public void onEvent(int eventType, Bundle params) {}
        });
    }

    private void startListening() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            tts.speak("Chưa có quyền micro", true);
            return;
        }
        if (speechRecognizer == null) {
            tts.speak("Thiết bị không hỗ trợ micro", true);
            return;
        }
        // RẤT QUAN TRỌNG: Phải tắt TTS trước khi mở Micro để không bị xung đột âm thanh
        tts.stop();
        tts.speak("Mời bạn nói", true);

        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN");
        speechRecognizer.startListening(i);
    }

    private void runOnUi(Runnable r) {
        if (isAdded() && getActivity() != null) getActivity().runOnUiThread(r);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (detector != null) detector.close();
        if (speechRecognizer != null) speechRecognizer.destroy();
    }
}