package com.example.aivisionassistant.model.repository;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.aivisionassistant.model.entity.UserSettings;

/**
 * Repository quản lý cấu hình người dùng (UserSettings).
 *
 * - Đọc/ghi trên SharedPreferences (tên file: "ai_vision_settings").
 * - Cache UserSettings trong RAM để tránh đọc SharedPreferences liên tục
 *   (đặc biệt hữu ích vì DetectionManager đọc confidence mỗi frame).
 * - Singleton: dùng SettingsRepository.getInstance(context).
 *
 * Lưu ý: getInstance() nhận Context nhưng chỉ dùng getApplicationContext(),
 * nên không gây memory leak.
 */
public class SettingsRepository {

    private static final String PREFS = "ai_vision_settings";

    // Khóa SharedPreferences
    private static final String K_TTS_SPEED     = "tts_speed";
    private static final String K_FEEDBACK      = "feedback";
    private static final String K_AUTO_TORCH    = "auto_torch";
    private static final String K_CONFIDENCE    = "confidence";
    private static final String K_SOS_PHONE     = "sos_phone";
    private static final String K_CONTRAST      = "contrast";
    private static final String K_FONT_SCALE    = "font_scale";
    private static final String K_AI_MODE       = "ai_mode";

    private static SettingsRepository instance;

    private final SharedPreferences sp;
    private UserSettings cached;

    /**
     * Lấy singleton. Context được chuyển sang getApplicationContext()
     * để tránh giữ Activity Context.
     */
    public static synchronized SettingsRepository getInstance(Context c) {
        if (instance == null) {
            instance = new SettingsRepository(c.getApplicationContext());
        }
        return instance;
    }

    private SettingsRepository(Context c) {
        sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * Trả về UserSettings hiện tại (có cache).
     * Lần đầu gọi sẽ đọc toàn bộ SharedPreferences; các lần sau trả cache.
     */
    public UserSettings get() {
        if (cached != null) return cached;

        UserSettings u = new UserSettings();
        u.setTtsSpeed(sp.getFloat(K_TTS_SPEED, 1.0f));
        u.setFeedbackMode(sp.getInt(K_FEEDBACK, UserSettings.FEEDBACK_ALL));
        u.setAutoTorch(sp.getBoolean(K_AUTO_TORCH, true));
        u.setConfidence(sp.getFloat(K_CONFIDENCE, 0.50f));
        u.setSosPhone(sp.getString(K_SOS_PHONE, ""));
        u.setContrast(sp.getInt(K_CONTRAST, UserSettings.CONTRAST_HIGH));
        u.setFontScale(sp.getInt(K_FONT_SCALE, UserSettings.FONT_XLARGE));
        u.setAiMode(sp.getInt(K_AI_MODE, UserSettings.AI_HYBRID));

        cached = u;
        return u;
    }

    /**
     * Ghi đè toàn bộ UserSettings xuống SharedPreferences.
     * Cập nhật cache trước khi ghi để các lần đọc sau (trong cùng process)
     * thấy giá trị mới ngay lập tức.
     */
    public void save(UserSettings u) {
        if (u == null) return;
        cached = u;
        sp.edit()
                .putFloat(K_TTS_SPEED, u.getTtsSpeed())
                .putInt(K_FEEDBACK, u.getFeedbackMode())
                .putBoolean(K_AUTO_TORCH, u.isAutoTorch())
                .putFloat(K_CONFIDENCE, u.getConfidence())
                .putString(K_SOS_PHONE, u.getSosPhone())
                .putInt(K_CONTRAST, u.getContrast())
                .putInt(K_FONT_SCALE, u.getFontScale())
                .putInt(K_AI_MODE, u.getAiMode())
                .apply();
    }

    /** Cập nhật từng trường riêng lẻ — hữu ích khi chỉ muốn đổi 1 setting. */
    public void setTtsSpeed(float v) {
        UserSettings u = get();
        u.setTtsSpeed(v);
        save(u);
    }

    public void setFeedbackMode(int mode) {
        UserSettings u = get();
        u.setFeedbackMode(mode);
        save(u);
    }

    public void setAutoTorch(boolean on) {
        UserSettings u = get();
        u.setAutoTorch(on);
        save(u);
    }

    public void setConfidence(float v) {
        UserSettings u = get();
        u.setConfidence(v);
        save(u);
    }

    public void setSosPhone(String phone) {
        UserSettings u = get();
        u.setSosPhone(phone == null ? "" : phone);
        save(u);
    }

    // ============ Shortcut getters — dùng trong Controller ============

    public boolean isAutoTorch()   { return get().isAutoTorch(); }
    public float getConfidence()   { return get().getConfidence(); }
    public int getFeedbackMode()   { return get().getFeedbackMode(); }
    public String getSosPhone()    { return get().getSosPhone(); }
    public int getAiMode()         { return get().getAiMode(); }
    public float getTtsSpeed()     { return get().getTtsSpeed(); }
    public int getContrast()       { return get().getContrast(); }
    public int getFontScale()      { return get().getFontScale(); }
}