package com.example.aivisionassistant.controller.camera;

import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;

import com.example.aivisionassistant.callback.DetectionCallback;

import java.util.concurrent.atomic.AtomicBoolean;

public class CameraAnalyzer implements ImageAnalysis.Analyzer {

    public interface FrameConsumer {
        void onFrame(Bitmap bmp, ImageProxy proxy);
    }

    private final FrameConsumer consumer;
    private final AtomicBoolean busy = new AtomicBoolean(false);

    public CameraAnalyzer(FrameConsumer c) { this.consumer = c; }

    @Override
    public void analyze(@NonNull ImageProxy image) {
        if (busy.getAndSet(true)) {
            image.close();
            return;
        }
        try {
            ImageProxyConverter.convert(image, (bmp, rot) -> {
                if (bmp != null) consumer.onFrame(bmp, image);
                else image.close();
            });
        } catch (Exception e) {
            image.close();
            busy.set(false);
        }
    }

    public void release() {
        busy.set(false);
    }

    public void notifyConsumed() { busy.set(false); }
}