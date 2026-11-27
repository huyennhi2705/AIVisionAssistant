package com.example.aivisionassistant.controller.camera;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;

import androidx.camera.core.ImageProxy;

import java.nio.ByteBuffer;

public class ImageProxyConverter {

    public interface Callback {
        void onBitmap(Bitmap bmp, int rotationDegrees);
    }

    public static void convert(ImageProxy proxy, Callback cb) {
        try {
            Bitmap bmp = null;
            if (proxy.getFormat() == android.graphics.ImageFormat.JPEG) {
                ByteBuffer buf = proxy.getPlanes()[0].getBuffer();
                byte[] data = new byte[buf.remaining()];
                buf.get(data);
                bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
            } else {
                bmp = proxy.toBitmap(); // có từ CameraX 1.3
            }
            if (bmp != null) {
                int rot = proxy.getImageInfo().getRotationDegrees();
                if (rot != 0) {
                    Matrix m = new Matrix();
                    m.postRotate(rot);
                    bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
                }
            }
            cb.onBitmap(bmp, proxy.getImageInfo().getRotationDegrees());
        } catch (Exception e) {
            cb.onBitmap(null, 0);
        }
    }
}