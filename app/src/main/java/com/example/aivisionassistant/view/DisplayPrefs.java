package com.example.aivisionassistant.view;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.model.entity.UserSettings;
import com.example.aivisionassistant.model.repository.SettingsRepository;

/** Áp dụng tuỳ chọn "Cỡ chữ" và "Chế độ tương phản" cho mọi Activity. */
public final class DisplayPrefs {

    private DisplayPrefs() {}

    /** Gọi trong attachBaseContext. Nhân với cỡ chữ hệ thống, tối đa 2.0. */
    public static Context wrap(Context base) {
        int choice = SettingsRepository.getInstance(base).getFontScale();
        float factor = choice == UserSettings.FONT_XXLARGE ? 1.3f
                : choice == UserSettings.FONT_XLARGE ? 1.15f : 1.0f;
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.fontScale = Math.min(2.0f, config.fontScale * factor);
        return base.createConfigurationContext(config);
    }

    /** Gọi trong onCreate, trước setContentView. */
    public static void applyTheme(Activity activity) {
        boolean extreme = SettingsRepository.getInstance(activity).getContrast()
                == UserSettings.CONTRAST_EXTREME;
        activity.setTheme(extreme
                ? R.style.Theme_AIVisionAssistant_Extreme
                : R.style.Theme_AIVisionAssistant);
    }
}