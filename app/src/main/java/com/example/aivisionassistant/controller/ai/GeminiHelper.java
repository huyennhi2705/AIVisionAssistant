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
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class GeminiHelper {

    private static final String TAG = "GeminiHelper";

    private static final String BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/";

    // Model chính
    private static final String PRIMARY_MODEL = "gemini-3.8-flash";

    // Model dự phòng cho lần thử cuối. Muốn dùng model nhẹ hơn (flash-lite)
    // thì thay tên ở đây. Để bằng PRIMARY_MODEL nếu chưa muốn fallback.
    private static final String FALLBACK_MODEL = PRIMARY_MODEL;

    // Tổng số lần thử (1 lần đầu + 2 lần retry)
    private static final int MAX_ATTEMPTS = 3;

    // Thời gian chờ cơ bản giữa các lần retry (ms): 800, 1600, ...
    private static final long RETRY_BASE_DELAY_MS = 800L;

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build();

    private final Handler main = new Handler(Looper.getMainLooper());

    // Chống gọi chồng: chỉ cho 1 request chạy cùng lúc
    private final AtomicBoolean inFlight = new AtomicBoolean(false);

    public boolean isConfigured() {
        String k = BuildConfig.GEMINI_API_KEY;
        return k != null && !k.trim().isEmpty();
    }

    public boolean isBusy() {
        return inFlight.get();
    }

    /**
     * Gửi câu hỏi kèm ảnh tới Gemini. Callback luôn được gọi trên main thread
     * (trừ trường hợp chưa cấu hình key thì gọi ngay trên thread hiện tại).
     */
    public void askWithImage(String systemPrompt, String userPrompt, Bitmap bmp,
                             GeminiCallback cb) {
        if (!isConfigured()) {
            cb.onGeminiError("Chưa cấu hình Gemini API Key. Tính năng AI trực tuyến tạm thời bị vô hiệu hoá.");
            return;
        }
        if (!inFlight.compareAndSet(false, true)) {
            cb.onGeminiError("Đang xử lý yêu cầu trước, vui lòng đợi.");
            return;
        }

        try {
            JSONObject root = new JSONObject();

            // System prompt đưa vào system_instruction để model tuân thủ tốt hơn
            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                JSONObject sys = new JSONObject();
                sys.put("parts", new JSONArray().put(new JSONObject().put("text", systemPrompt)));
                root.put("system_instruction", sys);
            }

            JSONArray parts = new JSONArray();
            if (userPrompt != null && !userPrompt.isEmpty()) {
                parts.put(new JSONObject().put("text", userPrompt));
            }
            if (bmp != null) {
                JSONObject inline = new JSONObject();
                inline.put("mime_type", "image/jpeg");
                inline.put("data", ImageUtils.toBase64Jpeg(bmp, 70));
                parts.put(new JSONObject().put("inline_data", inline));
            }

            JSONObject content = new JSONObject().put("parts", parts);
            root.put("contents", new JSONArray().put(content));

            send(root.toString(), 0, cb);
        } catch (Exception e) {
            Log.e(TAG, "build request failed", e);
            inFlight.set(false);
            cb.onGeminiError("Không thể chuẩn bị yêu cầu Gemini: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Gửi request (có retry + fallback model)
    // ------------------------------------------------------------------
    private void send(String bodyJson, int attempt, GeminiCallback cb) {
        // Lần cuối dùng model dự phòng
        String model = (attempt >= MAX_ATTEMPTS - 1) ? FALLBACK_MODEL : PRIMARY_MODEL;

        Request request = new Request.Builder()
                .url(BASE_URL + model + ":generateContent")
                .header("x-goog-api-key", BuildConfig.GEMINI_API_KEY.trim())
                .post(RequestBody.create(bodyJson, JSON))
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "network fail (" + model + ", attempt " + attempt + "): " + e);
                if (attempt < MAX_ATTEMPTS - 1) {
                    retryLater(bodyJson, attempt, cb);
                } else {
                    finishError(cb, "Không thể kết nối Gemini: " + e.getMessage());
                }
            }

            @Override
            public void onResponse(Call call, Response response) {
                // try-with-resources để luôn đóng response
                try (Response r = response) {
                    String body = r.body() != null ? r.body().string() : "";
                    int code = r.code();

                    if (r.isSuccessful()) {
                        String text = parseResponse(body);
                        finishSuccess(cb, text);
                        return;
                    }

                    Log.e(TAG, "HTTP " + code + " (" + model + ", attempt " + attempt + "): " + body);
                    if (code == 429) {
                        finishError(cb, "AI đang quá giới hạn lượt dùng. Hãy thử lại sau "
                                + parseRetrySeconds(body) + " giây.");
                        return;
                    }
                    boolean retryable = code == 500 || code == 503 || code == 504;
                    if (retryable && attempt < MAX_ATTEMPTS - 1) {
                        retryLater(bodyJson, attempt, cb);
                    } else {
                        finishError(cb, describeError(code));
                    }
                } catch (Exception e) {
                    Log.e(TAG, "parse failed", e);
                    finishError(cb, "Lỗi xử lý phản hồi: " + e.getMessage());
                }
            }
            private int parseRetrySeconds(String body) {
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("retryDelay\"\\s*:\\s*\"(\\d+)").matcher(body);
                return m.find() ? Integer.parseInt(m.group(1)) : 30;
            }
        });
    }

    private void retryLater(String bodyJson, int attempt, GeminiCallback cb) {
        long delay = RETRY_BASE_DELAY_MS * (1L << attempt);
        main.postDelayed(() -> send(bodyJson, attempt + 1, cb), delay);
    }

    // ------------------------------------------------------------------
    // Kết thúc: luôn nhả cờ inFlight rồi mới báo callback trên main thread
    // ------------------------------------------------------------------
    private void finishSuccess(GeminiCallback cb, String text) {
        inFlight.set(false);
        main.post(() -> cb.onGeminiSuccess(text));
    }

    private void finishError(GeminiCallback cb, String message) {
        inFlight.set(false);
        main.post(() -> cb.onGeminiError(message));
    }

    // ------------------------------------------------------------------
    // Mô tả lỗi cho người dùng
    // ------------------------------------------------------------------
    private String describeError(int code) {
        String reason;
        switch (code) {
            case 400: reason = "Yêu cầu không hợp lệ hoặc API key sai."; break;
            case 401:
            case 403: reason = "API key không được phép sử dụng."; break;
            case 404: reason = "Không tìm thấy mô hình AI."; break;
            case 429: reason = "Đã hết lượt sử dụng. Hãy thử lại sau."; break;
            case 500:
            case 503:
            case 504: reason = "Máy chủ AI đang bận. Hãy thử lại sau."; break;
            default:  reason = "Không thể lấy phản hồi từ AI.";
        }
        return reason + " Mã lỗi " + code + ".";
    }

    // ------------------------------------------------------------------
    // Parse phản hồi
    // ------------------------------------------------------------------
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