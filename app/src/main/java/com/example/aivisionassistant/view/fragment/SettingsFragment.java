package com.example.aivisionassistant.view.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.controller.accessibility.TTSManager;
import com.example.aivisionassistant.model.entity.UserSettings;
import com.example.aivisionassistant.model.repository.SettingsRepository;

public class SettingsFragment extends Fragment {

    private RadioGroup rgTtsSpeed, rgFeedback, rgConfidence, rgAiMode, rgContrast, rgFontSize;
    private Switch swAutoTorch;
    private EditText etSosPhone;
    private Button btnSave;
    private SettingsRepository repo;
    private TTSManager tts;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup c,
                             @Nullable Bundle s) {
        return inflater.inflate(R.layout.fragment_settings, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        super.onViewCreated(v, s);
        bind(v);
        repo = SettingsRepository.getInstance(requireContext());
        tts = TTSManager.getInstance(requireContext());
        load();
        btnSave.setOnClickListener(x -> save());
    }

    private void bind(View v) {
        rgTtsSpeed   = v.findViewById(R.id.rgTtsSpeed);
        rgFeedback   = v.findViewById(R.id.rgFeedback);
        rgConfidence = v.findViewById(R.id.rgConfidence);
        rgAiMode     = v.findViewById(R.id.rgAiMode);
        rgContrast   = v.findViewById(R.id.rgContrast);
        rgFontSize   = v.findViewById(R.id.rgFontSize);
        swAutoTorch  = v.findViewById(R.id.swAutoTorch);
        etSosPhone   = v.findViewById(R.id.etSosPhone);
        btnSave      = v.findViewById(R.id.btnSaveSettings);
    }

    private void load() {
        UserSettings u = repo.get();
        rgTtsSpeed.check(u.getTtsSpeed() < 0.9f ? R.id.rbSpeedSlow
                : u.getTtsSpeed() > 1.2f ? R.id.rbSpeedFast : R.id.rbSpeedNormal);
        rgFeedback.check(u.getFeedbackMode() == UserSettings.FEEDBACK_HAPTIC_ONLY
                ? R.id.rbFeedbackHaptic
                : u.getFeedbackMode() == UserSettings.FEEDBACK_VOICE_ONLY
                  ? R.id.rbFeedbackVoice : R.id.rbFeedbackAll);
        rgConfidence.check(u.getConfidence() < 0.45f ? R.id.rbConf40
                : u.getConfidence() > 0.55f ? R.id.rbConf60 : R.id.rbConf50);
        rgAiMode.check(u.getAiMode() == UserSettings.AI_OFFLINE ? R.id.rbAiOffline
                : u.getAiMode() == UserSettings.AI_CLOUD_PREFERRED ? R.id.rbAiCloud : R.id.rbAiHybrid);
        rgContrast.check(u.getContrast() == UserSettings.CONTRAST_EXTREME
                ? R.id.rbContrastExtreme : R.id.rbContrastHigh);
        rgFontSize.check(u.getFontScale() == UserSettings.FONT_LARGE ? R.id.rbFontLarge
                : u.getFontScale() == UserSettings.FONT_XXLARGE ? R.id.rbFontXXLarge : R.id.rbFontXLarge);
        swAutoTorch.setChecked(u.isAutoTorch());
        etSosPhone.setText(u.getSosPhone());
    }

    private void save() {
        UserSettings u = repo.get();
        int oldContrast = u.getContrast();
        int oldFontScale = u.getFontScale();
        u.setTtsSpeed(rgTtsSpeed.getCheckedRadioButtonId() == R.id.rbSpeedSlow ? 0.8f
                : rgTtsSpeed.getCheckedRadioButtonId() == R.id.rbSpeedFast ? 1.5f : 1.0f);
        int fid = rgFeedback.getCheckedRadioButtonId();
        u.setFeedbackMode(fid == R.id.rbFeedbackHaptic ? UserSettings.FEEDBACK_HAPTIC_ONLY
                : fid == R.id.rbFeedbackVoice ? UserSettings.FEEDBACK_VOICE_ONLY
                  : UserSettings.FEEDBACK_ALL);
        int cid = rgConfidence.getCheckedRadioButtonId();
        u.setConfidence(cid == R.id.rbConf40 ? 0.40f : cid == R.id.rbConf60 ? 0.60f : 0.50f);
        int aid = rgAiMode.getCheckedRadioButtonId();
        u.setAiMode(aid == R.id.rbAiOffline ? UserSettings.AI_OFFLINE
                : aid == R.id.rbAiCloud ? UserSettings.AI_CLOUD_PREFERRED : UserSettings.AI_HYBRID);
        u.setContrast(rgContrast.getCheckedRadioButtonId() == R.id.rbContrastExtreme
                ? UserSettings.CONTRAST_EXTREME : UserSettings.CONTRAST_HIGH);
        int fsid = rgFontSize.getCheckedRadioButtonId();
        u.setFontScale(fsid == R.id.rbFontLarge ? UserSettings.FONT_LARGE
                : fsid == R.id.rbFontXXLarge ? UserSettings.FONT_XXLARGE : UserSettings.FONT_XLARGE);
        u.setAutoTorch(swAutoTorch.isChecked());
        String phone = etSosPhone.getText() == null ? "" : etSosPhone.getText().toString().trim();
        if (!phone.isEmpty() && !phone.matches("[0-9+\\-\\s]{8,15}")) {
            Toast.makeText(requireContext(), R.string.settings_invalid_phone, Toast.LENGTH_SHORT).show();
            return;
        }
        u.setSosPhone(phone);
        repo.save(u);
        tts.setSpeed(u.getTtsSpeed());
        tts.speak(getString(R.string.settings_saved), true);
        Toast.makeText(requireContext(), R.string.settings_saved, Toast.LENGTH_SHORT).show();
        if (u.getContrast() != oldContrast || u.getFontScale() != oldFontScale) {
            requireActivity().recreate(); // áp dụng ngay cỡ chữ / tương phản mới
        }
    }
}