package com.example.aivisionassistant.controller.sensor;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

public class MotionSensorManager implements SensorEventListener {

    public interface Callback { void onFastMotion(boolean fast); }

    private final SensorManager sm;
    private final Sensor gyro;
    private Callback cb;
    private long lastTrigger = 0;
    private static final float FAST_THRESHOLD = 2.5f;
    private static final long DEBOUNCE_MS = 3500;

    public MotionSensorManager(Context c) {
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        gyro = sm != null ? sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) : null;
    }

    public void start(Callback cb) {
        this.cb = cb;
        if (sm != null && gyro != null) {
            sm.registerListener(this, gyro, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    public void stop() {
        if (sm != null) sm.unregisterListener(this);
    }

    @Override public void onSensorChanged(SensorEvent e) {
        float mag = (float) Math.sqrt(e.values[0]*e.values[0]
                + e.values[1]*e.values[1] + e.values[2]*e.values[2]);
        if (mag > FAST_THRESHOLD) {
            long now = System.currentTimeMillis();
            if (now - lastTrigger > DEBOUNCE_MS) {
                lastTrigger = now;
                if (cb != null) cb.onFastMotion(true);
            }
        }
    }

    @Override public void onAccuracyChanged(Sensor s, int a) {}
}