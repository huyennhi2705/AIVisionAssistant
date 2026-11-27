package com.example.aivisionassistant.view.activity;

import android.content.Context;
import com.example.aivisionassistant.view.DisplayPrefs;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.utils.PermissionUtils;

import java.util.Locale;

/**
 * Màn hình cấp quyền đầu tiên.
 * - Kiểm tra quyền, nếu đủ → MainActivity.
 * - Nếu thiếu → hiện nút lớn + TTS hướng dẫn.
 * - Xử lý từ chối thường và từ chối vĩnh viễn.
 */
public class PermissionActivity extends AppCompatActivity {

    private static final String TAG = "PermissionActivity";

    private TextView tvTitle, tvDesc;
    private Button btnGrant, btnOpenSettings;

    private TextToSpeech tts;
    private boolean ttsReady = false;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        boolean camOk = Boolean.TRUE.equals(result.get(Manifest.permission.CAMERA));
                        boolean micOk = Boolean.TRUE.equals(result.get(Manifest.permission.RECORD_AUDIO));
                        if (camOk && micOk) {
                            goToMain();
                        } else {
                            handleDenied();
                        }
                    });

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(DisplayPrefs.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        DisplayPrefs.applyTheme(this);
        super.onCreate(savedInstanceState);

        if (PermissionUtils.hasAllPermissions(this)) {
            goToMain();
            return;
        }

        setContentView(R.layout.activity_permission);
        tvTitle = findViewById(R.id.tvPermissionTitle);
        tvDesc  = findViewById(R.id.tvPermissionDescription);
        btnGrant = findViewById(R.id.btnGrantPermission);
        btnOpenSettings = findViewById(R.id.btnOpenSettings);

        initTts();

        btnGrant.setOnClickListener(v -> {
            if (tts != null) tts.stop();
            permissionLauncher.launch(new String[]{
                    Manifest.permission.CAMERA,
                    Manifest.permission.RECORD_AUDIO
            });
        });

        btnOpenSettings.setOnClickListener(v -> {
            if (tts != null) tts.stop();
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.fromParts("package", getPackageName(), null));
            startActivity(i);
        });
    }

    private void initTts() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int r = tts.setLanguage(new Locale("vi", "VN"));
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.US);
                }
                tts.setSpeechRate(1.0f);
                ttsReady = true;
                speak(getString(R.string.permission_welcome_tts));
            }
        });
    }

    private void handleDenied() {
        boolean perm = PermissionUtils.isPermanentlyDenied(this, Manifest.permission.CAMERA)
                || PermissionUtils.isPermanentlyDenied(this, Manifest.permission.RECORD_AUDIO);
        if (perm) {
            btnOpenSettings.setVisibility(View.VISIBLE);
            speak(getString(R.string.permission_denied_permanent_tts));
        } else {
            speak(getString(R.string.permission_denied_tts));
        }
    }

    private void speak(String text) {
        if (tts != null && ttsReady) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "perm");
        }
    }

    private void goToMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        super.onDestroy();
    }
}