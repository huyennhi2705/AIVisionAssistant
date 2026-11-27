package com.example.aivisionassistant.utils;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

public class PermissionUtils {

    public static boolean hasAllPermissions(Context c) {
        return has(c, Manifest.permission.CAMERA) && has(c, Manifest.permission.RECORD_AUDIO);
    }

    public static boolean has(Context c, String perm) {
        return ContextCompat.checkSelfPermission(c, perm) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isPermanentlyDenied(Activity a, String perm) {
        return !has(a, perm) && !ActivityCompat.shouldShowRequestPermissionRationale(a, perm);
    }
}