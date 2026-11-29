package com.example.aivisionassistant.view.fragment;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.callback.DetectionCallback;
import com.example.aivisionassistant.callback.GeminiCallback;
import com.example.aivisionassistant.callback.SpeechCallback;
import com.example.aivisionassistant.controller.accessibility.SpeechManager;
import com.example.aivisionassistant.controller.accessibility.TTSManager;
import com.example.aivisionassistant.controller.ai.DetectionManager;
import com.example.aivisionassistant.controller.camera.CameraController;
import com.example.aivisionassistant.controller.guidance.ObjectGuidanceController;
import com.example.aivisionassistant.controller.sensor.LightSensorManager;
import com.example.aivisionassistant.controller.sensor.MotionSensorManager;
import com.example.aivisionassistant.controller.sos.SOSManager;
import com.example.aivisionassistant.model.entity.DetectionResult;
import com.example.aivisionassistant.model.repository.SettingsRepository;
import com.example.aivisionassistant.view.customview.OverlayView;
import com.example.aivisionassistant.view.customview.RadarView;
import com.example.aivisionassistant.view.navigation.NavigationManager;

import java.util.List;

public class CameraFragment extends Fragment {

    private PreviewView previewView;
    private OverlayView overlayView;
    private RadarView radarView;
    private TextView tvStatus;
    private Button btnVoice, btnToggle, btnBack;

    private CameraController cameraController;
    private DetectionManager detectionManager;
    private ObjectGuidanceController guidanceController;
    private TTSManager tts;
    private SpeechManager speech;
    private LightSensorManager lightSensor;
    private MotionSensorManager motionSensor;
    private SOSManager sosManager;
    private SettingsRepository settings;
    private NavigationManager nav;

    private boolean detecting = true;
    private boolean recognizeOnly = false;
    private long holdUntil = 0; // giữ thông báo AI, không để kết quả quét ghi đè

    private final ActivityResultLauncher<String[]> permLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), r -> {
                boolean ok = Boolean.TRUE.equals(r.get(Manifest.permission.CAMERA))
                        && Boolean.TRUE.equals(r.get(Manifest.permission.RECORD_AUDIO));
                if (ok) startCamera();
                else {
                    Toast.makeText(requireContext(),
                            R.string.camera_status_permission_missing, Toast.LENGTH_LONG).show();
                    tts.speak(getString(R.string.camera_status_permission_missing), true);
                }
            });

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup c,
                             @Nullable Bundle s) {
        return inflater.inflate(R.layout.fragment_camera, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        super.onViewCreated(v, s);
        if (getArguments() != null) recognizeOnly = getArguments().getBoolean("recognizeOnly", false);

        previewView = v.findViewById(R.id.previewView);
        overlayView = v.findViewById(R.id.overlayView);
        radarView   = v.findViewById(R.id.radarView);
        tvStatus    = v.findViewById(R.id.tvStatus);
        btnVoice    = v.findViewById(R.id.btnVoice);
        btnToggle   = v.findViewById(R.id.btnToggle);
        btnBack     = v.findViewById(R.id.btnBack);

        tts = TTSManager.getInstance(requireContext());
        settings = SettingsRepository.getInstance(requireContext());
        nav = new NavigationManager(this);

        detectionManager = new DetectionManager(requireContext(), settings);
        cameraController = new CameraController(requireContext(), this);
        guidanceController = new ObjectGuidanceController(requireContext(), tts, radarView);
        speech = new SpeechManager(requireContext());
        lightSensor = new LightSensorManager(requireContext());
        motionSensor = new MotionSensorManager(requireContext());
        sosManager = new SOSManager(requireContext(), settings, tts);

        setupListeners(v);
        checkPermissionAndStart();

        if (recognizeOnly) {
            showMessage("Đang mô tả xung quanh.");
            triggerRecognizeAround();
        }
    }

    private void setupListeners(View root) {
        btnBack.setOnClickListener(x -> nav.popBack());

        btnToggle.setOnClickListener(x -> {
            detecting = !detecting;
            btnToggle.setText(detecting ? R.string.camera_button_stop : R.string.camera_button_start);
            tvStatus.setText(detecting ? R.string.camera_status_scanning : R.string.camera_status_idle);
            if (!detecting) {
                overlayView.clear();
                radarView.setActive(false);
            }
        });

        btnVoice.setOnClickListener(x -> startVoiceCommand());

        // Chạm 1 lần vùng preview → nghe lệnh
        previewView.setOnClickListener(x -> startVoiceCommand());

        // Giữ 3s → SOS
        previewView.setOnLongClickListener(x -> {
            sosManager.startSOSFlow(requireActivity());
            return true;
        });
    }

    private void checkPermissionAndStart() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            permLauncher.launch(new String[]{
                    Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO});
        }
    }

    private void startCamera() {
        cameraController.setTorchCallback((on) ->
                tvStatus.setText(on ? R.string.camera_status_torch_on : R.string.camera_status_torch_off));

        cameraController.start(previewView, cameraController1 -> {
            // ImageAnalysis callback
            detectionManager.startAnalysis(cameraController1, new DetectionCallback() {
                @Override
                public void onDetectionResult(List<DetectionResult> results) {
                    if (!isAdded() || overlayView == null) return;
                    if (!detecting) return;
                    if (System.currentTimeMillis() < holdUntil) {
                        overlayView.setDetections(results);
                        return;
                    }
                    overlayView.setDetections(results);
                    guidanceController.updateResults(results);
                    if (results.isEmpty()) {
                        tvStatus.setText(R.string.camera_status_no_detection);
                    } else {
                        DetectionResult top = results.get(0);
                        tvStatus.setText(top.getLabel() + " " +
                                Math.round(top.getConfidence() * 100) + "%");
                    }
                }
                @Override
                public void onDetectionError(String message) {
                    if (isAdded()) tvStatus.setText(message);
                }
            });
        });

        lightSensor.start(isDark -> {
            if (settings.isAutoTorch()) cameraController.setTorch(isDark);
        });

        motionSensor.start(isFast -> {
            if (isFast && isAdded()) {
                tts.speak(getString(R.string.camera_move_slower), true);
            }
        });

        tvStatus.setText(R.string.camera_status_scanning);
        radarView.setActive(true);
    }

    private void triggerRecognizeAround() {
        detectionManager.describeScene(requireContext(),
                getString(R.string.gemini_prompt_describe), geminiCb());
    }

    /** Hiện và đọc một thông báo, giữ trên màn hình đủ lâu để nghe hết. */
    private void showMessage(String text) {
        holdUntil = System.currentTimeMillis() + Math.max(4000L, text.length() * 90L);
        tvStatus.setText(text);
        tts.speak(text, true);
    }

    private void startVoiceCommand() {
        tts.stop();
        tvStatus.setText(R.string.camera_status_listening);
        tts.speak(getString(R.string.voice_prompt), true);
        holdUntil = System.currentTimeMillis() + 12000L;
        // Đợi máy đọc xong lời nhắc rồi mới nghe, tránh micro thu lại chính giọng của máy
        tvStatus.postDelayed(() -> {
            if (!isAdded()) return;
            speech.startListening(new SpeechCallback() {
                @Override public void onReadyForSpeech() {}
                @Override public void onSpeechResult(String text) {
                    if (!isAdded()) return;
                    holdUntil = 0;
                    tvStatus.setText(text);
                    // Nếu câu lệnh chứa "xung quanh", "đây là gì", "đọc" → Gemini
                    String lower = text.toLowerCase();
                    if (lower.contains("xung quanh") || lower.contains("mô tả")) {
                        guidanceController.clearTarget();
                        detectionManager.setTargetLabel(null);
                        detectionManager.describeScene(requireContext(), text, geminiCb());
                    } else if (lower.contains("đọc")) {
                        detectionManager.readText(requireContext(), geminiCb());
                    } else if (lower.contains("đây là") || lower.contains("vật gì")) {
                        detectionManager.identifyObject(requireContext(), geminiCb());
                    } else {
                        // Tìm đồ vật bằng YOLO + hướng dẫn tiếp cận
                        detectionManager.setTargetLabel(text);
                        guidanceController.setTarget(text);
                        showMessage(getString(R.string.guidance_searching, text));
                    }
                }
                @Override public void onSpeechError(int code, String msg) {
                    if (isAdded()) showMessage(msg);
                }
                @Override public void onSpeechEnd() {}
                @Override public void onRmsChanged(float rms) {}
            });
        }, 2500);
    }

    private GeminiCallback geminiCb() {
        return new GeminiCallback() {
            @Override public void onGeminiSuccess(String text) {
                if (isAdded()) showMessage(text);
            }
            @Override public void onGeminiError(String message) {
                if (isAdded()) showMessage(message);
            }
        };
    }

    @Override
    public void onResume() { super.onResume(); }

    @Override
    public void onPause() {
        super.onPause();
        cameraController.stop();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        cameraController.stop();
        detectionManager.stop();
        speech.stop();
        lightSensor.stop();
        motionSensor.stop();
        tts.stop();
    }
}