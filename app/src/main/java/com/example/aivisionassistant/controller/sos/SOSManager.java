package com.example.aivisionassistant.controller.sos;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.controller.accessibility.TTSManager;
import com.example.aivisionassistant.model.repository.SettingsRepository;

public class SOSManager {

    private final Context ctx;
    private final SettingsRepository settings;
    private final TTSManager tts;

    public SOSManager(Context c, SettingsRepository s, TTSManager t) {
        this.ctx = c.getApplicationContext();
        this.settings = s;
        this.tts = t;
    }

    public void startSOSFlow(Activity activity) {
        String phone = settings.getSosPhone();
        if (phone == null || phone.trim().isEmpty()) {
            tts.speak(ctx.getString(R.string.camera_sos_no_number), true);
            Toast.makeText(ctx, R.string.camera_sos_no_number, Toast.LENGTH_LONG).show();
            return;
        }
        tts.speak(ctx.getString(R.string.camera_sos_confirm), true);
        new android.app.AlertDialog.Builder(activity)
                .setMessage(R.string.camera_sos_confirm)
                .setPositiveButton(R.string.common_yes, (d, w) -> {
                    tts.speak(ctx.getString(R.string.camera_sos_starting), true);
                    Intent i = new Intent(Intent.ACTION_DIAL);
                    i.setData(Uri.parse("tel:" + phone.trim()));
                    try { activity.startActivity(i); }
                    catch (Exception e) {
                        Toast.makeText(ctx, "Không mở được trình gọi", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(R.string.common_no, null)
                .show();
    }
}