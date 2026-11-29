package com.example.aivisionassistant.controller.voice;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.example.aivisionassistant.controller.accessibility.TTSManager;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Điều phối duy nhất giữa Speech Recognition và TTS.
 *
 * Quy tắc cốt lõi:
 *  1. Micro CHỈ mở sau khi TTS đã đọc xong (cộng thêm một khoảng trễ ngắn để hết dư âm).
 *  2. Khi micro đang mở (LISTENING) thì mọi yêu cầu đọc TTS đều bị từ chối.
 *  3. Mỗi lần start/stop/cancel/pause tăng "session"; callback của phiên cũ bị bỏ qua.
 *  4. Sau DỪNG/HỦY/tạm dừng, micro không bao giờ tự bật lại.
 *
 * Mọi hàm public phải gọi trên luồng chính.
 */
public class VoiceAssistantController {

    private static final String TAG = "VoiceAssistant";

    public static final String GREETING =
            "Xin chào! Bạn muốn tìm kiếm đồ vật nào? Hãy nói tên đồ vật bạn cần tìm.";

    private static final long LISTEN_DELAY_MS = 400;      // chờ dư âm TTS tan hết
    private static final long LISTEN_TIMEOUT_MS = 12000;  // quá thời gian không có kết quả
    private static final long DUPLICATE_WINDOW_MS = 2500; // chống nhận lặp cùng một lệnh

    /** Phản hồi về giao diện (luôn trên luồng chính). */
    public interface Listener {
        /** message == null nghĩa là giữ nguyên chữ hiện trên màn hình. */
        void onStateChanged(VoiceState state, String message);
        /** Một câu lệnh hợp lệ, đã lọc trùng và lọc tiếng vọng TTS. */
        void onCommand(String text);
        /** Dịch vụ nhận giọng nói trong app lỗi → mở hộp thoại của Google. */
        void onLaunchRecognizerDialog(Intent intent);
    }

    private static final Map<VoiceState, Set<VoiceState>> ALLOWED = new EnumMap<>(VoiceState.class);
    static {
        ALLOWED.put(VoiceState.IDLE, EnumSet.of(VoiceState.SPEAKING, VoiceState.LISTENING,
                VoiceState.STOPPED, VoiceState.PAUSED, VoiceState.ERROR, VoiceState.PROCESSING));
        ALLOWED.put(VoiceState.LISTENING, EnumSet.of(VoiceState.PROCESSING, VoiceState.IDLE,
                VoiceState.PAUSED, VoiceState.STOPPED, VoiceState.ERROR, VoiceState.SPEAKING));
        ALLOWED.put(VoiceState.PROCESSING, EnumSet.of(VoiceState.SPEAKING, VoiceState.IDLE,
                VoiceState.PAUSED, VoiceState.STOPPED, VoiceState.ERROR, VoiceState.LISTENING));
        ALLOWED.put(VoiceState.SPEAKING, EnumSet.of(VoiceState.LISTENING, VoiceState.IDLE,
                VoiceState.PAUSED, VoiceState.STOPPED, VoiceState.ERROR, VoiceState.PROCESSING));
        ALLOWED.put(VoiceState.PAUSED, EnumSet.of(VoiceState.LISTENING, VoiceState.IDLE,
                VoiceState.STOPPED, VoiceState.SPEAKING));
        ALLOWED.put(VoiceState.STOPPED, EnumSet.of(VoiceState.IDLE, VoiceState.SPEAKING));
        ALLOWED.put(VoiceState.ERROR, EnumSet.of(VoiceState.IDLE, VoiceState.SPEAKING,
                VoiceState.STOPPED, VoiceState.PAUSED, VoiceState.LISTENING));
    }

    private final Context ctx;
    private final TTSManager tts;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener listener;

    private VoiceState state = VoiceState.IDLE;
    private int session = 0;       // tăng mỗi khi huỷ/bắt đầu lại → vô hiệu hóa callback cũ
    private int speakToken = 0;    // chỉ câu TTS mới nhất được phép chuyển trạng thái

    private SpeechRecognizer recognizer;
    private boolean useDialog = false;     // sau lỗi 9/5/8 thì dùng hộp thoại Google
    private Runnable pendingListen;
    private Runnable listenTimeout;

    private String lastSpokenNorm = "";
    private String lastCommandNorm = "";
    private long lastCommandTime = 0;

    public VoiceAssistantController(Context c, TTSManager tts, Listener l) {
        this.ctx = c.getApplicationContext();
        this.tts = tts;
        this.listener = l;
    }

    // ===================== API công khai =====================

    public VoiceState getState() { return state; }

    public boolean isListening() { return state == VoiceState.LISTENING; }

    /** Bắt đầu: đọc lời chào, đọc xong mới mở micro. */
    public void start() {
        if (state == VoiceState.LISTENING) return;
        resetInternal();
        final int s = session;
        speakThen(GREETING, GREETING, () -> beginListening(s), s);
    }

    /** Tiếp tục nghe sau khi tạm dừng (chỉ khi người dùng chủ động gọi). */
    public void resume() {
        if (state != VoiceState.PAUSED) return;
        resetInternal();
        setState(VoiceState.IDLE, null);
        beginListening(session);
    }

    /** Tạm dừng: tắt micro và TTS, giữ nguyên để có thể resume/start. */
    public void pause() {
        if (state == VoiceState.IDLE || state == VoiceState.STOPPED || state == VoiceState.PAUSED) return;
        resetInternal();
        setState(VoiceState.PAUSED, "Đã tạm dừng. Bấm ĐỌC ĐỂ TÌM KIẾM để nói lại.");
    }

    /** DỪNG: ngừng hẳn nhận diện + TTS, giải phóng micro. Không tự bật lại. */
    public void stop() {
        resetInternal();
        setState(VoiceState.STOPPED, "Đã dừng. Bấm ĐỌC ĐỂ TÌM KIẾM để bắt đầu lại.");
    }

    /** HỦY: bỏ thao tác hiện tại, câu đang nhận diện sẽ không được thực thi. */
    public void cancel() {
        resetInternal();
        setState(VoiceState.IDLE, "Đã hủy.");
    }

    /** Giải phóng hoàn toàn (gọi ở onDestroyView). */
    public void release() {
        resetInternal();
        listener = null;
        state = VoiceState.IDLE;
    }

    /**
     * Đọc một câu thông báo. Trả về false (và không đọc) nếu đang LISTENING / PAUSED / STOPPED,
     * hoặc đang đọc dở mà interrupt == false.
     */
    public boolean say(String text, boolean interrupt) {
        if (text == null || text.isEmpty()) return false;
        switch (state) {
            case LISTENING:
            case PAUSED:
            case STOPPED:
                return false;
            case SPEAKING:
                if (!interrupt) return false;
                break;
            default:
                break;
        }
        final int s = session;
        speakThen(text, text, () -> { if (s == session && state == VoiceState.SPEAKING) setState(VoiceState.IDLE, null); }, s);
        return true;
    }

    /** Kết quả trả về từ hộp thoại nhận giọng nói của Google. */
    public void handleDialogResult(int resultCode, Intent data) {
        if (state != VoiceState.LISTENING) {
            Log.d(TAG, "Bỏ qua kết quả hộp thoại vì không còn LISTENING (state=" + state + ")");
            return;
        }
        final int s = session;
        if (resultCode == Activity.RESULT_OK && data != null) {
            ArrayList<String> m = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (m != null && !m.isEmpty()) { handleResult(s, m.get(0)); return; }
            handleNoSpeech(s);
        } else if (resultCode == Activity.RESULT_CANCELED) {
            setState(VoiceState.IDLE, "Đã hủy nghe.");
        } else {
            handleNoSpeech(s);
        }
    }

    /** Fragment gọi khi không mở được hộp thoại. */
    public void onDialogUnavailable() {
        failWithSpeech(session, "Thiết bị không có dịch vụ nhận giọng nói. "
                + "Hãy cài hoặc cập nhật ứng dụng Google rồi thử lại.");
    }

    /** Fragment gọi khi người dùng từ chối quyền micro. */
    public void onPermissionDenied() {
        failWithSpeech(session, "Ứng dụng chưa có quyền micro. "
                + "Hãy vào Cài đặt, chọn Ứng dụng, mở quyền và bật Micro, rồi thử lại.");
    }

    // ===================== Nội bộ: TTS =====================

    private void speakThen(String text, String ui, Runnable onDone, int s) {
        removeTimers();
        destroyRecognizer();                 // chắc chắn micro đã đóng trước khi đọc
        setState(VoiceState.SPEAKING, ui);
        final int tok = ++speakToken;
        lastSpokenNorm = normalize(text);
        final AtomicBoolean fired = new AtomicBoolean(false);
        final Runnable once = () -> {
            if (!fired.compareAndSet(false, true)) return;
            if (tok != speakToken || s != session) return;   // đã bị câu mới / huỷ thay thế
            onDone.run();
        };
        tts.speak(text, true, once);
        // Phòng khi TTS không bao giờ báo xong (lỗi engine): vẫn không để treo ở SPEAKING
        main.postDelayed(once, 4000L + 90L * text.length());
    }

    // ===================== Nội bộ: nhận diện =====================

    private void beginListening(final int s) {
        if (s != session) return;
        pendingListen = () -> startRecognizer(s);
        main.postDelayed(pendingListen, LISTEN_DELAY_MS);
    }

    private void startRecognizer(final int s) {
        if (s != session || state == VoiceState.STOPPED || state == VoiceState.PAUSED) return;
        pendingListen = null;

        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            onPermissionDenied();
            return;
        }
        if (tts.isSpeaking()) {              // TTS còn đang đọc → chờ thêm, tuyệt đối không mở micro
            beginListening(s);
            return;
        }

        if (useDialog || !SpeechRecognizer.isRecognitionAvailable(ctx)) {
            launchDialog(s);
            return;
        }

        try {
            recognizer = SpeechRecognizer.createSpeechRecognizer(ctx);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle p) {}
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {
                    if (isActive(s) && state == VoiceState.LISTENING) {
                        setState(VoiceState.PROCESSING, "Đang nhận diện giọng nói...");
                    }
                }
                @Override public void onError(int error) { handleError(s, error); }
                @Override public void onResults(Bundle results) {
                    if (!isActive(s)) return;
                    ArrayList<String> m = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (m != null && !m.isEmpty()) handleResult(s, m.get(0));
                    else handleNoSpeech(s);
                }
                @Override public void onPartialResults(Bundle partialResults) {}
                @Override public void onEvent(int eventType, Bundle params) {}
            });
            setState(VoiceState.LISTENING, "Đang lắng nghe...");
            recognizer.startListening(buildIntent());
            armTimeout(s);
        } catch (Exception e) {
            Log.e(TAG, "Không khởi động được SpeechRecognizer", e);
            destroyRecognizer();
            useDialog = true;
            launchDialog(s);
        }
    }

    private void launchDialog(int s) {
        if (listener == null) return;
        setState(VoiceState.LISTENING, "Đang lắng nghe...");
        listener.onLaunchRecognizerDialog(buildIntent());
    }

    private Intent buildIntent() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN");
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName());
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 900);
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 900);
        return i;
    }

    private boolean isActive(int s) {
        return s == session && (state == VoiceState.LISTENING || state == VoiceState.PROCESSING);
    }

    private void handleError(int s, int code) {
        if (!isActive(s)) return;
        removeTimers();
        destroyRecognizer();
        Log.w(TAG, "SpeechRecognizer error=" + code);
        switch (code) {
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:   // 9
                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO)
                        != PackageManager.PERMISSION_GRANTED) {
                    onPermissionDenied();
                } else {
                    // App đã có quyền, lỗi do dịch vụ nhận giọng nói của máy → dùng hộp thoại Google
                    useDialog = true;
                    launchDialog(s);
                }
                break;
            case SpeechRecognizer.ERROR_CLIENT:                     // 5
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:            // 8
                useDialog = true;
                launchDialog(s);
                break;
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:             // 6
            case SpeechRecognizer.ERROR_NO_MATCH:                   // 7
                handleNoSpeech(s);
                break;
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
            case SpeechRecognizer.ERROR_SERVER:
                failWithSpeech(s, "Không kết nối được dịch vụ nhận giọng nói. "
                        + "Hãy kiểm tra mạng rồi bấm ĐỌC ĐỂ TÌM KIẾM để thử lại.");
                break;
            case SpeechRecognizer.ERROR_AUDIO:
                failWithSpeech(s, "Micro đang bận hoặc bị lỗi. Hãy đóng ứng dụng khác đang dùng micro rồi thử lại.");
                break;
            default:
                failWithSpeech(s, "Có lỗi khi nhận giọng nói. Hãy bấm ĐỌC ĐỂ TÌM KIẾM và thử lại.");
        }
    }

    private void handleNoSpeech(int s) {
        failWithSpeech(s, "Mình chưa nghe thấy bạn nói. Hãy bấm nút ĐỌC ĐỂ TÌM KIẾM, "
                + "rồi nói rõ tên đồ vật, ví dụ: tìm chuột.");
    }

    private void failWithSpeech(int s, String msg) {
        if (s != session) return;
        removeTimers();
        destroyRecognizer();
        setState(VoiceState.ERROR, msg);
        speakThen(msg, msg, () -> setState(VoiceState.IDLE, null), s);
    }

    private void handleResult(int s, String raw) {
        if (!isActive(s)) return;
        removeTimers();
        destroyRecognizer();
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) { handleNoSpeech(s); return; }

        String norm = normalize(text);
        // Chống tiếng vọng: kết quả nằm trọn trong câu TTS vừa đọc → không phải lệnh người dùng
        if (norm.length() >= 8 && lastSpokenNorm.contains(norm)) {
            Log.w(TAG, "Bỏ qua kết quả trùng nội dung TTS: " + text);
            handleNoSpeech(s);
            return;
        }
        // Chống trùng lệnh
        long now = System.currentTimeMillis();
        if (norm.equals(lastCommandNorm) && now - lastCommandTime < DUPLICATE_WINDOW_MS) {
            Log.w(TAG, "Bỏ qua lệnh trùng: " + text);
            setState(VoiceState.IDLE, null);
            return;
        }
        lastCommandNorm = norm;
        lastCommandTime = now;

        setState(VoiceState.PROCESSING, "Đang xử lý: " + text);
        if (listener != null) listener.onCommand(text);
        // Nếu bên xử lý không đọc gì (không chuyển sang SPEAKING) thì trở về IDLE
        if (s == session && state == VoiceState.PROCESSING) setState(VoiceState.IDLE, null);
    }

    private void armTimeout(final int s) {
        removeTimers();
        listenTimeout = () -> {
            if (isActive(s)) {
                Log.w(TAG, "Hết thời gian chờ nhận giọng nói");
                destroyRecognizer();
                handleNoSpeech(s);
            }
        };
        main.postDelayed(listenTimeout, LISTEN_TIMEOUT_MS);
    }

    // ===================== Nội bộ: dọn dẹp / trạng thái =====================

    /** Huỷ mọi thứ đang chạy và vô hiệu hóa callback cũ. */
    private void resetInternal() {
        session++;
        speakToken++;
        removeTimers();
        main.removeCallbacksAndMessages(null);
        destroyRecognizer();
        tts.stop();
    }

    private void removeTimers() {
        if (pendingListen != null) { main.removeCallbacks(pendingListen); pendingListen = null; }
        if (listenTimeout != null) { main.removeCallbacks(listenTimeout); listenTimeout = null; }
    }

    private void destroyRecognizer() {
        if (recognizer != null) {
            try { recognizer.setRecognitionListener(null); } catch (Exception ignored) {}
            try { recognizer.cancel(); } catch (Exception ignored) {}
            try { recognizer.destroy(); } catch (Exception ignored) {}
            recognizer = null;
        }
    }

    private void setState(VoiceState next, String message) {
        if (next != state) {
            Set<VoiceState> ok = ALLOWED.get(state);
            if (ok == null || !ok.contains(next)) {
                Log.w(TAG, "Chuyển trạng thái không hợp lệ: " + state + " -> " + next);
                return;
            }
            Log.d(TAG, state + " -> " + next);
            state = next;
        }
        if (listener != null) listener.onStateChanged(state, message);
    }

    private static String normalize(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[\\p{Punct}\\s]+", " ").trim();
    }
}