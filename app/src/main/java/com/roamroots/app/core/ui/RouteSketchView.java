package com.roamroots.app.core.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.roamroots.app.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Phác họa lộ trình các điểm trong ngày từ tọa độ (không dùng bản đồ thật nên không cần API key và chạy được khi
 * mất mạng). Vẽ đường nối theo thứ tự đi và các ghim đánh số. Muốn bản đồ thật thì thay bằng Maps SDK sau.
 */
// Cách vẽ: tìm khung chữ nhật nhỏ nhất chứa mọi điểm, co giãn vừa View (giữ đúng tỉ lệ), đổi từng tọa
// độ ra pixel,
// nối các điểm theo thứ tự đi rồi vẽ ghim đánh số 1, 2, 3...
public class RouteSketchView extends View {
    // Bút vẽ đường nối các điểm (xanh teal, nét dày, đầu bo tròn).
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Bút vẽ các "con đường" trang trí nền.
    private final Paint roadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Bút tô hình tròn của ghim (màu san hô).
    private final Paint pinPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Bút vẽ số thứ tự trong ghim.
    private final Paint numberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Bút vẽ tên địa điểm dưới ghim.
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Đường gấp khúc nối các ghim; tạo sẵn để tái sử dụng, không tạo mới trong onDraw.
    private final Path path = new Path();

    // Tọa độ các điểm, mỗi phần tử {vĩ độ, kinh độ}, theo thứ tự đi.
    private final List<double[]> points = new ArrayList<>();
    // Tên các điểm theo cùng thứ tự (có thể ít hơn points).
    private final List<String> labels = new ArrayList<>();

    // Hàm dựng khi tạo bằng code.
    public RouteSketchView(Context context) { this(context, null); }

    // Hàm dựng khi khai báo trong XML.
    public RouteSketchView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        // Mật độ màn hình để đổi dp ra pixel.
        float d = getResources().getDisplayMetrics().density;

        // Cấu hình bút đường nối: vẽ nét, dày 3dp, đầu và khớp nối bo tròn cho mượt.
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(3f * d);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        // Lấy màu từ tài nguyên để đổi theme không cần sửa code.
        linePaint.setColor(ContextCompat.getColor(context, R.color.rr_teal));

        // Bút đường nền: nét dày 6dp, màu viền thẻ nhạt.
        roadPaint.setStyle(Paint.Style.STROKE);
        roadPaint.setStrokeWidth(6f * d);
        roadPaint.setStrokeCap(Paint.Cap.ROUND);
        roadPaint.setColor(ContextCompat.getColor(context, R.color.rr_card_stroke));

        // Màu ghim.
        pinPaint.setColor(ContextCompat.getColor(context, R.color.rr_coral));

        // Màu số trên ghim (tương phản với màu ghim).
        numberPaint.setColor(ContextCompat.getColor(context, R.color.rr_on_coral));
        // Căn giữa số trong ghim.
        numberPaint.setTextAlign(Paint.Align.CENTER);
        numberPaint.setTextSize(11f * d);

        // Màu chữ tên địa điểm.
        labelPaint.setColor(ContextCompat.getColor(context, R.color.rr_text_primary));
        labelPaint.setTextSize(10f * d);

        // Nạp hai phông của app; nếu nạp không được thì giữ phông mặc định.
        android.graphics.Typeface bold = ResourcesCompat.getFont(context, R.font.be_vietnam_pro_bold);
        android.graphics.Typeface medium = ResourcesCompat.getFont(context, R.font.be_vietnam_pro_medium);
        if (bold != null) numberPaint.setTypeface(bold);
        if (medium != null) labelPaint.setTypeface(medium);
    }

    /** Mỗi phần tử points là {vĩ độ, kinh độ}. labels cùng thứ tự (có thể ngắn hơn). */
    // Đặt lộ trình rồi vẽ lại.
    // @param latLngs danh sách {vĩ độ, kinh độ} theo thứ tự đi
    // @param names tên tương ứng từng điểm, có thể null
    public void setRoute(List<double[]> latLngs, List<String> names) {
        points.clear();
        labels.clear();
        if (latLngs != null) points.addAll(latLngs);
        if (names != null) labels.addAll(names);
        // Yêu cầu vẽ lại.
        invalidate();
    }

    /** Vẽ phác họa lộ trình. Không có điểm thì chỉ vẽ nền. */
    @Override
    protected void onDraw(Canvas canvas) {
        float d = getResources().getDisplayMetrics().density;
        // Kích thước View hiện tại (pixel).
        float w = getWidth();
        float h = getHeight();

        // Vài "con đường" trang trí cho giống bản đồ
        // Ba đường thẳng trang trí để nền trông giống bản đồ.
        canvas.drawLine(0, h * 0.30f, w, h * 0.55f, roadPaint);
        canvas.drawLine(w * 0.25f, 0, w * 0.45f, h, roadPaint);
        canvas.drawLine(w * 0.75f, 0, w * 0.6f, h, roadPaint);

        // Không có điểm nào: dừng sau khi vẽ nền.
        if (points.isEmpty()) return;

        // Lề ngang 28dp để ghim không sát mép.
        float padX = 28f * d;
        // Lề dọc 24dp.
        float padY = 24f * d;
        // Khung nhỏ nhất chứa mọi điểm: cực tiểu/đại của vĩ độ và kinh độ (khởi tạo bằng giá trị cực
        // đoan để so sánh đúng).
        double minLat = Double.MAX_VALUE, maxLat = -Double.MAX_VALUE;
        double minLng = Double.MAX_VALUE, maxLng = -Double.MAX_VALUE;
        // Duyệt các điểm để cập nhật khung.
        for (double[] p : points) {
            minLat = Math.min(minLat, p[0]);
            maxLat = Math.max(maxLat, p[0]);
            minLng = Math.min(minLng, p[1]);
            maxLng = Math.max(maxLng, p[1]);
        }
        // Bù độ co của kinh tuyến theo vĩ độ để hình không bị méo
        // Một độ kinh tuyến ngắn hơn một độ vĩ tuyến khi xa xích đạo (nhân với cos vĩ độ). Bù bằng hệ
        // số này để hình không bị méo ngang.
        double cos = Math.cos(Math.toRadians((minLat + maxLat) / 2.0));
        // Bề rộng khung (đã bù), tối thiểu 1e-6 để tránh chia cho 0 khi chỉ có một điểm hoặc các điểm
        // trùng nhau.
        double spanX = Math.max((maxLng - minLng) * cos, 1e-6);
        // Bề cao khung, cũng chặn chia cho 0.
        double spanY = Math.max(maxLat - minLat, 1e-6);
        // Vùng vẽ thực sau khi trừ lề.
        float availW = w - 2 * padX;
        float availH = h - 2 * padY;
        // Tỉ lệ pixel trên đơn vị: lấy cái nhỏ hơn giữa chiều rộng và chiều cao để vừa cả hai.
        double scale = Math.min(availW / spanX, availH / spanY);
        // Độ lệch để căn giữa hình theo chiều ngang trong vùng vẽ.
        float offX = (float) (padX + (availW - spanX * scale) / 2.0);
        float offY = (float) (padY + (availH - spanY * scale) / 2.0);

        // Tọa độ pixel x của từng điểm.
        float[] xs = new float[points.size()];
        // Tọa độ pixel y của từng điểm.
        float[] ys = new float[points.size()];
        for (int i = 0; i < points.size(); i++) {
            double[] p = points.get(i);
            // Một điểm duy nhất: đặt giữa View. Nhiều điểm: đổi kinh độ ra x theo tỉ lệ.
            xs[i] = points.size() == 1 ? w / 2f : offX + (float) ((p[1] - minLng) * cos * scale);
            // Trục y của màn hình hướng xuống còn vĩ độ tăng lên phía bắc nên lấy (maxLat - lat) để bắc
            // nằm trên.
            ys[i] = points.size() == 1 ? h / 2f : offY + (float) ((maxLat - p[0]) * scale);
        }

        // Xóa đường cũ trước khi dựng lại.
        path.reset();
        for (int i = 0; i < xs.length; i++) {
            // Điểm đầu: đặt bút xuống; các điểm sau: kẻ đường tới điểm đó.
            if (i == 0) path.moveTo(xs[i], ys[i]); else path.lineTo(xs[i], ys[i]);
        }
        // Vẽ đường nối trước để ghim nằm đè lên trên.
        canvas.drawPath(path, linePaint);

        // Bán kính ghim 10dp.
        float r = 10f * d;
        for (int i = 0; i < xs.length; i++) {
            // Vẽ hình tròn của ghim.
            canvas.drawCircle(xs[i], ys[i], r, pinPaint);
            // Căn số vào giữa ghim theo chiều dọc (drawText dùng đường nền chữ).
            float base = ys[i] - (numberPaint.descent() + numberPaint.ascent()) / 2f;
            // Ghi số thứ tự (bắt đầu từ 1).
            canvas.drawText(String.valueOf(i + 1), xs[i], base, numberPaint);
            // Chỉ ghi tên nếu có tên cho điểm này.
            if (i < labels.size() && labels.get(i) != null) {
                // Rút gọn tên dài.
                String text = shorten(labels.get(i));
                // Chiều rộng chữ để căn giữa.
                float tw = labelPaint.measureText(text);
                // Căn chữ giữa dưới ghim nhưng kẹp trong [2dp, w - tw - 2dp] để không tràn ra ngoài
                // View.
                float tx = Math.max(2f * d, Math.min(xs[i] - tw / 2f, w - tw - 2f * d));
                // Đặt chữ dưới ghim.
                float ty = ys[i] + r + 12f * d;
                // Ghim sát đáy, chữ sẽ bị cắt: chuyển lên phía trên ghim.
                if (ty > h - 2f * d) ty = ys[i] - r - 4f * d;
                canvas.drawText(text, tx, ty, labelPaint);
            }
        }
    }

    /** Cắt tên quá 14 ký tự: lấy 13 ký tự đầu rồi thêm dấu "…". @param s tên đầy đủ */
    private static String shorten(String s) {
        return s.length() <= 14 ? s : s.substring(0, 13) + "…";
    }
}
