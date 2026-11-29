package com.example.aivisionassistant.ml;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class VietnameseLabels {

    private static final Map<String, String> MAP;
    static {
        Map<String, String> m = new HashMap<>(96);

        // ==== 1–13: Phương tiện & biển báo ====
        m.put("person",        "người");
        m.put("bicycle",       "xe đạp");
        m.put("car",           "ô tô");
        m.put("motorcycle",    "xe máy");
        m.put("airplane",      "máy bay");
        m.put("bus",           "xe buýt");
        m.put("train",         "tàu hỏa");
        m.put("truck",         "xe tải");
        m.put("boat",          "thuyền");
        m.put("traffic light", "đèn giao thông");
        m.put("fire hydrant",  "trụ nước chữa cháy");
        m.put("stop sign",     "biển báo dừng");
        m.put("parking meter", "đồng hồ đỗ xe");

        // ==== 14–24: Động vật ====
        m.put("bench",         "ghế băng");
        m.put("bird",          "con chim");
        m.put("cat",           "con mèo");
        m.put("dog",           "con chó");
        m.put("horse",         "con ngựa");
        m.put("sheep",         "con cừu");
        m.put("cow",           "con bò");
        m.put("elephant",      "con voi");
        m.put("bear",          "con gấu");
        m.put("zebra",         "con ngựa vằn");
        m.put("giraffe",       "hươu cao cổ");

        // ==== 25–39: Phụ kiện & thể thao ====
        m.put("backpack",      "ba lô");
        m.put("umbrella",      "ô");
        m.put("handbag",       "túi xách");
        m.put("tie",           "cà vạt");
        m.put("suitcase",      "vali");
        m.put("frisbee",       "đĩa bay");
        m.put("skis",          "ván trượt tuyết");
        m.put("snowboard",     "ván trượt tuyết");
        m.put("sports ball",   "bóng thể thao");
        m.put("kite",          "cánh diều");
        m.put("baseball bat",  "gậy bóng chày");
        m.put("baseball glove","găng bóng chày");
        m.put("skateboard",    "ván trượt");
        m.put("surfboard",     "ván lướt sóng");
        m.put("tennis racket", "vợt tennis");

        // ==== 40–60: Đồ ăn, thức uống, dụng cụ nhà bếp ====
        m.put("bottle",        "chai");
        m.put("wine glass",    "ly rượu");
        m.put("cup",           "cái cốc");
        m.put("fork",          "cái dĩa");
        m.put("knife",         "con dao");
        m.put("spoon",         "cái thìa");
        m.put("bowl",          "cái bát");
        m.put("banana",        "quả chuối");
        m.put("apple",         "quả táo");
        m.put("sandwich",      "bánh sandwich");
        m.put("orange",        "quả cam");
        m.put("broccoli",      "bông cải xanh");
        m.put("carrot",        "củ cà rốt");
        m.put("hot dog",       "bánh mì xúc xích");
        m.put("pizza",         "bánh pizza");
        m.put("donut",         "bánh vòng");
        m.put("cake",          "bánh ngọt");

        // ==== 57–62: Nội thất ====
        m.put("chair",         "cái ghế");
        m.put("couch",         "ghế sofa");
        m.put("potted plant",  "chậu cây");
        m.put("bed",           "cái giường");
        m.put("dining table",  "bàn ăn");
        m.put("toilet",        "bồn cầu");

        // ==== 63–73: Thiết bị điện tử & gia dụng ====
        m.put("tv",            "ti vi");
        m.put("tvmonitor",     "ti vi");          // alias COCO gốc
        m.put("laptop",        "máy tính xách tay");
        m.put("mouse",         "chuột máy tính");
        m.put("computer mouse","chuột máy tính"); // alias custom
        m.put("remote",        "điều khiển");
        m.put("keyboard",      "bàn phím");
        m.put("cell phone",    "điện thoại");
        m.put("microwave",     "lò vi sóng");
        m.put("oven",          "lò nướng");
        m.put("toaster",       "máy nướng bánh");
        m.put("sink",          "bồn rửa");
        m.put("refrigerator",  "tủ lạnh");

        // ==== 74–80: Đồ dùng cá nhân ====
        m.put("book",          "quyển sách");
        m.put("clock",         "đồng hồ");
        m.put("vase",          "lọ hoa");
        m.put("scissors",      "cái kéo");
        m.put("teddy bear",    "gấu bông");
        m.put("hair drier",    "máy sấy tóc");
        m.put("toothbrush",    "bàn chải đánh răng");

        MAP = Collections.unmodifiableMap(m);
    }

    private VietnameseLabels() {}

    public static String toVietnamese(String englishLabel) {
        if (englishLabel == null) return "";
        String key = englishLabel.trim().toLowerCase(Locale.ROOT);
        return MAP.getOrDefault(key, englishLabel);
    }


    public static boolean isKnown(String englishLabel) {
        if (englishLabel == null) return false;
        return MAP.containsKey(englishLabel.trim().toLowerCase(Locale.ROOT));
    }


    public static Map<String, String> all() {
        return MAP;
    }
}