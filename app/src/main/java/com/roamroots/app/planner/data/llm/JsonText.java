package com.roamroots.app.planner.data.llm;

/** Xử lý chuỗi trả về của mô hình trước khi parse JSON. */
public final class JsonText {
    private JsonText() { }

    /**
     * Mô hình đôi khi bọc JSON trong khối mã markdown (```json ... ```) dù đã yêu cầu JSON thuần.
     * Bóc lớp bọc đó; chuỗi không bọc được giữ nguyên.
     */
    public static String stripCodeFences(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim();
        if (s.startsWith("```")) {
            int firstNewline = s.indexOf('\n');
            s = firstNewline >= 0 ? s.substring(firstNewline + 1) : s.substring(3);
            int lastFence = s.lastIndexOf("```");
            if (lastFence >= 0) {
                s = s.substring(0, lastFence);
            }
        }
        return s.trim();
    }
}
