package com.roamroots.app.planner.data.llm;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mô tả cấu trúc JSON mong muốn, TRUNG LẬP với mọi SDK. Mỗi {@link LlmClient} tự đổi sang kiểu
 * của SDK mình dùng (Firebase AI Logic, REST, OpenAI...). Nhờ vậy PromptBuilder không dính vào SDK
 * và đổi nhà cung cấp AI không phải sửa nơi dựng schema.
 */
// Cây giản đồ: mỗi nút có kiểu (OBJECT, ARRAY, STRING, INTEGER); OBJECT có các thuộc tính con, ARRAY có
// kiểu phần tử. Bất biến.
public final class LlmSchema {
    // Bốn kiểu dữ liệu đủ dùng cho kết quả của Planner.
    public enum Type { OBJECT, ARRAY, STRING, INTEGER }

    // Kiểu của nút.
    private final Type type;
    // Các thuộc tính con (chỉ dùng với OBJECT; rỗng ở kiểu khác).
    private final Map<String, LlmSchema> properties;
    // Kiểu phần tử (chỉ dùng với ARRAY).
    private final LlmSchema items;

    // Private: tạo qua các hàm static string(), integer(), array(), object().
    private LlmSchema(Type type, Map<String, LlmSchema> properties, LlmSchema items) {
        this.type = type;
        this.properties = properties;
        this.items = items;
    }

    /** Nút kiểu chuỗi. */
    public static LlmSchema string() {
        return new LlmSchema(Type.STRING, Collections.<String, LlmSchema>emptyMap(), null);
    }

    /** Nút kiểu số nguyên. */
    public static LlmSchema integer() {
        return new LlmSchema(Type.INTEGER, Collections.<String, LlmSchema>emptyMap(), null);
    }

    /** Nút kiểu mảng. @param items kiểu của từng phần tử */
    public static LlmSchema array(LlmSchema items) {
        return new LlmSchema(Type.ARRAY, Collections.<String, LlmSchema>emptyMap(), items);
    }

    /** Đối tượng; mọi thuộc tính đều bắt buộc. Giữ thứ tự khai báo. */
    // Sao chép vào bản không sửa được; LinkedHashMap giữ thứ tự khai báo.
    public static LlmSchema object(LinkedHashMap<String, LlmSchema> properties) {
        return new LlmSchema(Type.OBJECT,
                Collections.unmodifiableMap(new LinkedHashMap<>(properties)), null);
    }

    public Type getType() { return type; }
    public Map<String, LlmSchema> getProperties() { return properties; }
    public LlmSchema getItems() { return items; }

    /** Dạng JSON kiểu OpenAPI (kiểu viết hoa) dùng cho client REST và bản ghi log. */
    // Đổi cả cây thành chuỗi JSON để gửi cho client REST hoặc ghi log.
    public String toJson() {
        StringBuilder sb = new StringBuilder();
        write(sb);
        return sb.toString();
    }

    // Ghi đệ quy: kiểu của nút; nếu là OBJECT thì ghi "properties" (từng thuộc tính) và "required" (mọi
    // thuộc tính đều bắt buộc); nếu là ARRAY thì ghi "items".
    private void write(StringBuilder sb) {
        sb.append("{\"type\":\"").append(type.name()).append('"');
        if (type == Type.OBJECT) {
            sb.append(",\"properties\":{");
            // Cờ để chỉ đặt dấu phẩy giữa các phần tử, không đặt trước phần tử đầu.
            boolean first = true;
            // Ghi từng thuộc tính: "tên": {giản đồ con}.
            for (Map.Entry<String, LlmSchema> e : properties.entrySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append('"').append(e.getKey()).append("\":");
                e.getValue().write(sb);
            }
            // Kết thúc danh sách thuộc tính và mở danh sách "required".
            sb.append("},\"required\":[");
            // Đặt lại cờ để ghi danh sách tên bắt buộc.
            first = true;
            for (String key : properties.keySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append('"').append(key).append('"');
            }
            sb.append(']');
        // Mảng: ghi giản đồ của phần tử.
        } else if (type == Type.ARRAY) {
            sb.append(",\"items\":");
            items.write(sb);
        }
        sb.append('}');
    }
}
