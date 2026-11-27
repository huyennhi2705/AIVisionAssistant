package com.example.aivisionassistant.controller.ai;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.aivisionassistant.BuildConfig;
import com.example.aivisionassistant.callback.GeminiCallback;
import com.example.aivisionassistant.utils.ImageUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class GeminiHelper {

    private static final String TAG = "GeminiHelper";
    private static final String ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .build();
    private final Handler main = new Handler(Looper.getMainLooper());

    public boolean isConfigured() {
        String k = BuildConfig.GEMINI_API_KEY;
        return k != null && !k.trim().isEmpty();
    }

    public void askWithImage(String systemPrompt, String userPrompt, Bitmap bmp,
                             GeminiCallback cb) {
        if (!isConfigured()) {
            cb.onGeminiError("Chưa cấu hình Gemini API Key. Tính năng AI trực tuyến tạm thời bị vô hiệu hoá.");
            return;
        }
        try {
            JSONObject root = new JSONObject();
            JSONArray contents = new JSONArray();
            JSONObject content = new JSONObject();
            JSONArray parts = new JSONArray();

            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                JSONObject sysPart = new JSONObject();
                sysPart.put("text", systemPrompt);
                parts.put(sysPart);
            }
            if (userPrompt != null && !userPrompt.isEmpty()) {
                JSONObject up = new JSONObject();
                up.put("text", userPrompt);
                parts.put(up);
            }
            if (bmp != null) {
                JSONObject img = new JSONObject();
                JSONObject inline = new JSONObject();
                inline.put("mime_type", "image/jpeg");
                inline.put("data", ImageUtils.toBase64Jpeg(bmp, 70));
                img.put("inline_data", inline);
                parts.put(img);
            }
            content.put("parts", parts);
            contents.put(content);
            root.put("contents", contents);

            Request request = new Request.Builder()
                    .url(ENDPOINT)
                    .header("x-goog-api-key", BuildConfig.GEMINI_API_KEY.trim())
                    .post(RequestBody.create(root.toString(), JSON))
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override public void onFailure(Call call, IOException e) {
                    main.post(() -> cb.onGeminiError("Không thể kết nối Gemini: " + e.getMessage()));
                }
                @Override public void onResponse(Call call, Response response) throws IOException {
                    try {
                        String body = response.body() != null ? response.body().string() : "";
                        if (!response.isSuccessful()) {
                            int code = response.code();
                            Log.e(TAG, "HTTP " + code + ": " + body);
                            main.post(() -> cb.onGeminiError(describeError(code)));
                            return;
                        }
                        String text = parseResponse(body);
                        main.post(() -> cb.onGeminiSuccess(text));
                    } catch (Exception e) {
                        main.post(() -> cb.onGeminiError("Lỗi parse phản hồi: " + e.getMessage()));
                    }
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "build request failed", e);
            cb.onGeminiError("Không thể chuẩn bị yêu cầu Gemini: " + e.getMessage());
        }
    }

    private String describeError(int code) {
        String reason;
        switch (code) {
            case 400: reason = "Yêu cầu không hợp lệ hoặc API key sai."; break;
            case 401:
            case 403: reason = "API key không được phép sử dụng."; break;
            case 404: reason = "Không tìm thấy mô hình AI."; break;
            case 429: reason = "Đã hết lượt sử dụng. Hãy thử lại sau."; break;
            case 500:
            case 503: reason = "Máy chủ đang bận. Hãy thử lại sau."; break;
            default:  reason = "Không thể lấy phản hồi từ AI.";
        }
        return reason + " Mã lỗi " + code + ".";
    }

    private String parseResponse(String body) {
        try {
            JSONObject o = new JSONObject(body);
            JSONArray cands = o.optJSONArray("candidates");
            if (cands == null || cands.length() == 0) return "Không có phản hồi.";
            JSONObject c0 = cands.getJSONObject(0);
            JSONObject cont = c0.optJSONObject("content");
            if (cont == null) return "Không có nội dung.";
            JSONArray parts = cont.optJSONArray("parts");
            if (parts == null || parts.length() == 0) return "Không có nội dung.";
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                String t = parts.getJSONObject(i).optString("text", "");
                if (!t.isEmpty()) sb.append(t).append("\n");
            }
            return sb.toString().trim();
        } catch (Exception e) {
            return body;
        }
    }
}