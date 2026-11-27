package com.example.aivisionassistant.controller.sensor;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

public class LightSensorManager implements SensorEventListener {

    public interface Callback { void onDarkChanged(boolean isDark); }

    private final SensorManager sm;
    private final Sensor light;
    private Callback cb;
    private boolean currentlyDark = false;
    private long lastTrigger = 0;
    private static final float DARK_ON = 20f;
    private static final float DARK_OFF = 60f;
    private static final long DEBOUNCE_MS = 4000;

    public LightSensorManager(Context c) {
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        light = sm != null ? sm.getDefaultSensor(Sensor.TYPE_LIGHT) : null;
    }

    public void start(Callback cb) {
        this.cb = cb;
        if (sm != null && light != null) {
            sm.registerListener(this, light, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    public void stop() {
        if (sm != null) sm.unregisterListener(this);
    }

    @Override public void onSensorChanged(SensorEvent e) {
        float v = e.values[0];
        long now = System.currentTimeMillis();
        if (now - lastTrigger < DEBOUNCE_MS) return;
        if (!currentlyDark && v < DARK_ON) {
            currentlyDark = true;
            lastTrigger = now;
            if (cb != null) cb.onDarkChanged(true);
        } else if (currentlyDark && v > DARK_OFF) {
            currentlyDark = false;
            lastTrigger = now;
            if (cb != null) cb.onDarkChanged(false);
        }
    }

    @Override public void onAccuracyChanged(Sensor s, int a) {}
}