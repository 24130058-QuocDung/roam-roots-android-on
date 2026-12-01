package com.roamroots.app.catalog.data;

import android.content.Context;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/**
 * Nguồn "seed": file JSON đóng gói trong assets (ví dụ catalog/places_hcm.json).
 * Assets chỉ đọc nên dữ liệu được nạp vào Room, nơi mới sửa/ẩn được.
 */
// Dữ liệu đọc ở đây là CatalogSnapshot (danh sách địa điểm và sở thích); CatalogSync sẽ nạp nó vào
// Room.
public class AssetCatalogSource implements CatalogSource {
    // Để mở thư mục assets của app.
    private final Context context;
    // Đường dẫn tệp JSON trong assets (ví dụ "catalog/places_hcm.json").
    private final String assetName;
    // Bộ đọc JSON dùng chung toàn app.
    private final Gson gson;

    // Nhận các phụ thuộc từ DI.
    public AssetCatalogSource(Context context, String assetName, Gson gson) {
        this.context = context;
        this.assetName = assetName;
        this.gson = gson;
    }

    // Nhãn nguồn, lưu vào cột origin của mỗi địa điểm.
    @Override
    public String id() {
        return "seed";
    }

    // Đọc và phân tích tệp. Mọi lỗi (không có tệp, sai JSON, tệp rỗng) đều đổi thành IOException kèm
    // câu giải thích để nơi gọi xử lý một kiểu lỗi.
    @Override
    public CatalogSnapshot load() throws IOException {
        // Mở luồng và bộ đọc UTF-8 (giữ đúng chữ có dấu); cả hai tự đóng khi xong.
        try (InputStream in = openInputStream();
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {

            // Gson đổi JSON thành đối tượng CatalogSnapshot.
            CatalogSnapshot snapshot = gson.fromJson(reader, CatalogSnapshot.class);
            // Tệp rỗng: fromJson trả null chứ không ném lỗi, nên phải tự kiểm tra.
            if (snapshot == null) {
                throw new IOException("File danh mục rỗng: " + assetName);
            }
            return snapshot;

        // Không thấy tệp trong assets.
        } catch (FileNotFoundException e) {
            throw new IOException("Không tìm thấy file danh mục trong assets: " + assetName, e);
        // Nội dung JSON sai cú pháp.
        } catch (JsonSyntaxException e) {
            throw new IOException("File danh mục sai định dạng JSON: " + assetName, e);
        }
    }

    /**
     * Mở tệp có "khoan dung" với cách đặt đường dẫn: bỏ dấu "/" đầu, rồi thử lần lượt các vị trí khác
     * nếu không thấy.
     */
    private InputStream openInputStream() throws IOException {
        // Tên rỗng: lỗi cấu hình.
        if (assetName == null || assetName.trim().isEmpty()) {
            throw new FileNotFoundException("Tên asset rỗng hoặc null: " + assetName);
        }

        // Bỏ khoảng trắng hai đầu tên tệp.
        String trimmed = assetName.trim();
        // Đếm số dấu "/" ở đầu (assets không chấp nhận đường dẫn bắt đầu bằng "/").
        int startIndex = 0;
        while (startIndex < trimmed.length() && trimmed.charAt(startIndex) == '/') {
            startIndex++;
        }
        // Đường dẫn đã làm sạch.
        final String path = trimmed.substring(startIndex);

        try {
            // Thử mở đúng đường dẫn.
            return openAssetStream(path);
        // Không thấy: thử phương án dự phòng.
        } catch (FileNotFoundException primaryException) {
            // Có thư mục trong đường dẫn: thử chỉ lấy tên tệp ở gốc assets.
            if (path.contains("/")) {
                String fileNameOnly = path.substring(path.lastIndexOf('/') + 1);
                try {
                    return openAssetStream(fileNameOnly);
                } catch (FileNotFoundException ignored) {
                }
            // Không có thư mục: thử trong thư mục "catalog/".
            } else {
                try {
                    return openAssetStream("catalog/" + path);
                } catch (FileNotFoundException ignored) {
                }
            }
            // Mọi phương án đều thất bại: ném lỗi của lần thử đầu tiên (đúng đường dẫn người dùng cấu
            // hình).
            throw primaryException;
        }
    }

    // Tách riêng để unit test ghi đè mà không cần Android thật.
    protected InputStream openAssetStream(String path) throws IOException {
        return context.getAssets().open(path);
    }
}