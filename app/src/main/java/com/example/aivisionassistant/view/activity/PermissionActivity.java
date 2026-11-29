package com.example.aivisionassistant.view.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Button;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.aivisionassistant.AIVisionAssistantApp;
import com.example.aivisionassistant.R;
import com.example.aivisionassistant.logic.VoiceGuide;

public class PermissionActivity extends AppCompatActivity {

    private VoiceGuide voice;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        boolean cam = Boolean.TRUE.equals(result.get(Manifest.permission.CAMERA));
                        boolean mic = Boolean.TRUE.equals(result.get(Manifest.permission.RECORD_AUDIO));
                        if (cam && mic) {
                            startActivity(new Intent(this, MainActivity.class));
                            finish();
                        } else {
                            if (voice != null) {
                                voice.speakUrgent("Bạn vừa từ chối quyền. Ứng dụng sẽ mở Cài đặt, bạn hãy bật Camera.");
                            }
                            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", getPackageName(), null));
                                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(i);
                            }, 4000);
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Đã có quyền → vào Main luôn
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_permission);
        voice = AIVisionAssistantApp.voice();   // ← DÙNG SINGLETON

        Button btnGrant = findViewById(R.id.btnGrantPermission);
        btnGrant.setOnClickListener(v -> {
            if (voice != null) voice.stop();
            permissionLauncher.launch(new String[]{
                    Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO});
        });

        // Đọc hướng dẫn sau 800 ms để VoiceGuide kịp ready
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (voice != null) {
                voice.speak("Chào mừng bạn. Hãy chạm vào nút màu vàng lớn ở giữa màn hình, sau đó chọn Cho phép.");
            }
        }, 800);
    }

    @Override
    protected void onDestroy() {
        // KHÔNG release TTS — nó là singleton của app
        if (voice != null) voice.stop();
        super.onDestroy();
    }
}