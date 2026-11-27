package com.example.aivisionassistant.controller.camera;

import android.content.Context;
import android.util.Log;
import android.util.Size;

import androidx.annotation.NonNull;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Quản lý lifecycle CameraX. CameraFragment chỉ cần gọi start/stop.
 */
public class CameraController {

    public interface TorchCallback { void onTorchChanged(boolean on); }
    public interface ReadyCallback { void onImageAnalysisReady(ImageAnalysis analysis); }

    private static final String TAG = "CameraController";

    private final Context ctx;
    private final LifecycleOwner lifecycleOwner;
    private final ExecutorService analysisExecutor = Executors.newSingleThreadExecutor();
    private ProcessCameraProvider cameraProvider;
    private Camera camera;
    private TorchCallback torchCallback;

    public CameraController(Context c, LifecycleOwner owner) {
        this.ctx = c.getApplicationContext();
        this.lifecycleOwner = owner;
    }

    public void setTorchCallback(TorchCallback cb) { this.torchCallback = cb; }

    public void start(PreviewView previewView, ReadyCallback cb) {
        ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(ctx);
        future.addListener(() -> {
            try {
                cameraProvider = future.get();
                bind(previewView, cb);
            } catch (Exception e) {
                Log.e(TAG, "start camera failed", e);
            }
        }, ContextCompat.getMainExecutor(ctx));
    }

    private void bind(PreviewView previewView, ReadyCallback cb) {
        if (cameraProvider == null) return;
        cameraProvider.unbindAll();

        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        ImageAnalysis analysis = new ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setTargetResolution(new Size(640, 480))
                .build();
        analysis.setAnalyzer(analysisExecutor, imageProxy -> {
            // CameraAnalyzer xử lý — nhưng ở đây ta chuyển quyền cho DetectionManager
            // thông qua callback ReadyCallback. Analyzer thực được gắn ở DetectionManager.
            imageProxy.close();
        });

        CameraSelector selector = CameraSelector.DEFAULT_BACK_CAMERA;
        camera = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis);
        if (cb != null) cb.onImageAnalysisReady(analysis);
    }

    public void setTorch(boolean on) {
        if (camera == null) return;
        if (!camera.getCameraInfo().hasFlashUnit()) return;
        camera.getCameraControl().enableTorch(on);
        if (torchCallback != null) torchCallback.onTorchChanged(on);
    }

    public void stop() {
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
            cameraProvider = null;
        }
        camera = null;
    }
}