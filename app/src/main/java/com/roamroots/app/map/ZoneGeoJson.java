package com.roamroots.app.map;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Đọc ranh giới khu vực (Polygon/MultiPolygon, chỉ vòng ngoài) từ GeoJSON trong assets. */
// GeoJSON là định dạng JSON chuẩn mô tả hình dạng trên bản đồ: một "features" gồm nhiều khu vực, mỗi
// khu có "properties" (zoneId, name) và "geometry" (loại hình + tọa độ).
public final class ZoneGeoJson {
    private ZoneGeoJson() { }

    /**
     * Đọc tệp GeoJSON trong thư mục assets và đổi thành danh sách hình khu vực.
     * @param context để mở assets
     * @param assetName tên tệp, ví dụ zones_hcm.geojson
     * @return mỗi phần tử là một đa giác (khu có nhiều mảnh sẽ cho nhiều phần tử cùng zoneId)
     * @throws IOException không đọc được tệp
     * @throws JSONException nội dung sai cú pháp GeoJSON
     */
    public static List<ZoneShape> load(Context context, String assetName) throws IOException, JSONException {
        // Toàn bộ nội dung tệp dưới dạng chuỗi.
        String text;
        // Mở tệp trong assets; try-with-resources tự đóng luồng.
        try (InputStream in = context.getAssets().open(assetName)) {
            // Bộ đệm gom các khúc dữ liệu đọc được.
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            // Đọc từng khúc 4 KB.
            byte[] buf = new byte[4096];
            int n;
            // Lặp đọc cho tới khi hết tệp, ghi từng khúc vào bộ đệm.
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            // Đổi byte sang chuỗi theo UTF-8 để giữ đúng chữ có dấu tiếng Việt.
            text = out.toString(StandardCharsets.UTF_8.name());
        }
        // Kết quả sẽ trả về.
        List<ZoneShape> shapes = new ArrayList<>();
        // Mảng các khu vực trong tệp.
        JSONArray features = new JSONObject(text).getJSONArray("features");
        // Duyệt từng khu vực.
        for (int i = 0; i < features.length(); i++) {
            JSONObject feature = features.getJSONObject(i);
            // Phần thuộc tính: mã khu và tên hiển thị.
            JSONObject props = feature.getJSONObject("properties");
            // Mã khu; thiếu thì rỗng (optString không ném lỗi).
            String zoneId = props.optString("zoneId", "");
            // Tên khu; thiếu thì dùng mã khu thay thế.
            String name = props.optString("name", zoneId);
            JSONObject geometry = feature.getJSONObject("geometry");
            // Loại hình: Polygon (một mảnh) hoặc MultiPolygon (nhiều mảnh, ví dụ khu có đảo).
            String type = geometry.getString("type");
            // Tọa độ lồng nhau; độ sâu phụ thuộc loại hình.
            JSONArray coords = geometry.getJSONArray("coordinates");
            // Một mảnh: coords[0] là vòng ngoài (các vòng sau là lỗ, bản đồ này bỏ qua).
            if ("Polygon".equalsIgnoreCase(type)) {
                shapes.add(new ZoneShape(zoneId, name, ring(coords.getJSONArray(0))));
            // Nhiều mảnh: lấy vòng ngoài của từng mảnh, mỗi mảnh thành một ZoneShape riêng cùng zoneId.
            } else if ("MultiPolygon".equalsIgnoreCase(type)) {
                for (int p = 0; p < coords.length(); p++) {
                    shapes.add(new ZoneShape(zoneId, name, ring(coords.getJSONArray(p).getJSONArray(0))));
                }
            }
        }
        return shapes;
    }

    /** GeoJSON lưu [kinh độ, vĩ độ]; GeoPoint nhận (vĩ độ, kinh độ). */
    // Đổi một vòng tọa độ JSON thành danh sách điểm.
    private static List<GeoPoint> ring(JSONArray ring) throws JSONException {
        // Danh sách điểm kết quả (biết trước số lượng nên cấp sẵn dung lượng).
        List<GeoPoint> pts = new ArrayList<>(ring.length());
        for (int i = 0; i < ring.length(); i++) {
            JSONArray c = ring.getJSONArray(i);
            // Đảo thứ tự: GeoJSON là [kinh độ, vĩ độ] còn GeoPoint cần (vĩ độ, kinh độ); đảo sai thì
            // khu vực sẽ nằm sai chỗ, thậm chí giữa biển.
            pts.add(new GeoPoint(c.getDouble(1), c.getDouble(0)));
        }
        return pts;
    }
}
