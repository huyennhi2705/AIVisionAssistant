package com.example.aivisionassistant.logic;

import com.example.aivisionassistant.ml.VietnameseLabels;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Chuyển câu nói tiếng Việt ("tìm chuột") thành nhãn COCO cần tìm. */
public final class TargetParser {

    public static final class Result {
        public final Set<String> labels = new LinkedHashSet<>();
        public final List<String> names = new ArrayList<>();
        public boolean isEmpty() { return labels.isEmpty(); }
        public String displayName() { return String.join(", ", names); }
    }

    // {từ người dùng hay nói, nhãn COCO, tên đọc ra}
    private static final String[][] ALIAS = {
            {"chuột", "mouse", "chuột"}, {"laptop", "laptop", "máy tính xách tay"},
            {"điện thoại", "cell phone", "điện thoại"},
            {"cốc", "cup", "cái cốc"}, {"ly", "cup", "cái cốc"}, {"chai", "bottle", "chai"},
            {"sách", "book", "quyển sách"}, {"ghế", "chair", "cái ghế"},
            {"bàn phím", "keyboard", "bàn phím"}, {"điều khiển", "remote", "điều khiển"},
            {"tivi", "tv", "ti vi"}, {"ti vi", "tv", "ti vi"}
    };

    private TargetParser() {}

    public static Result parse(String raw) {
        Result res = new Result();
        if (raw == null) return res;
        String q = " " + raw.toLowerCase(Locale.ROOT).trim()
                .replace("của máy tính", " ").replace("trước mặt", " ") + " ";

        // Tên đầy đủ dài trước, xóa phần đã khớp để không khớp trùng
        List<Map.Entry<String, String>> entries = new ArrayList<>(VietnameseLabels.all().entrySet());
        entries.sort((x, y) -> y.getValue().length() - x.getValue().length());
        for (Map.Entry<String, String> e : entries) {
            if (e.getKey().equals("computer mouse")) continue;
            String vi = e.getValue().toLowerCase(Locale.ROOT);
            if (q.contains(vi)) {
                if (res.labels.add(e.getKey())) res.names.add(e.getValue());
                q = q.replace(vi, " ");
            }
        }
        for (String[] a : ALIAS) {
            String w = " " + a[0] + " ";
            if (q.contains(w)) {
                if (res.labels.add(a[1])) res.names.add(a[2]);
                q = q.replace(w, " ");
            }
        }
        return res;
    }
}