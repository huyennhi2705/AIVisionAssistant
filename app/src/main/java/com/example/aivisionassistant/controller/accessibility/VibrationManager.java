package com.example.aivisionassistant.controller.accessibility;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

public class VibrationManager {

    private final Vibrator vibrator;

    public VibrationManager(Context c) {
        if (Build.VERSION.SDK_INT >= 31) {
            VibratorManager vm = (VibratorManager) c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            vibrator = vm != null ? vm.getDefaultVibrator() : null;
        } else {
            vibrator = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        }
    }

    public boolean isSupported() { return vibrator != null && vibrator.hasVibrator(); }

    public void light()  { vibrate(60); }
    public void medium() { vibrate(150); }
    public void strong() { vibrate(300); }
    public void confirm(){ pattern(new long[]{0, 80, 60, 80}); }

    private void vibrate(long ms) {
        if (!isSupported()) return;
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            vibrator.vibrate(ms);
        }
    }

    private void pattern(long[] p) {
        if (!isSupported()) return;
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createWaveform(p, -1));
        } else {
            vibrator.vibrate(p, -1);
        }
    }
}