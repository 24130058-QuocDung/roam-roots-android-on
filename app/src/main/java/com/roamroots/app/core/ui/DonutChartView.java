package com.roamroots.app.core.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;

import com.roamroots.app.R;

import java.util.ArrayList;
import java.util.List;

/** Biểu đồ vành khuyên cho "Phân bổ chi phí". Không cần thư viện ngoài. */
// Cách vẽ: mỗi khoản chi là một cung tròn (arc); độ dài cung = tỉ lệ khoản đó trên tổng. Cung bắt đầu
// từ vị trí 12 giờ (-90 độ) và đi theo chiều kim đồng hồ.
// Nếu cung đủ lớn (>= 8%) thì ghi % ngay giữa cung.
public class DonutChartView extends View {
    // Một lát của biểu đồ.
    public static final class Segment {
        // Số tiền (VNĐ) của lát này; chỉ dùng để tính tỉ lệ nên không cần đúng đơn vị.
        final long value;
        // Màu của lát (mã ARGB).
        final int color;

        public Segment(long value, int color) {
            this.value = value;
            this.color = color;
        }
    }

    // Khe hở giữa hai lát (độ) để các lát tách nhau rõ.
    private static final float GAP_DEGREES = 3f;

    // Bút vẽ các cung. Tạo sẵn một lần, KHÔNG tạo trong onDraw vì onDraw chạy rất nhiều lần (tạo mới sẽ
    // gây giật).
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Bút vẽ chữ phần trăm.
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Hình chữ nhật bao quanh vòng tròn, dùng chung cho mọi cung; tính lại mỗi lần vẽ vì kích thước
    // View có thể đổi.
    private final RectF oval = new RectF();
    // Danh sách các lát hiện tại.
    private final List<Segment> segments = new ArrayList<>();

    // Hàm dựng khi tạo View bằng code.
    public DonutChartView(Context context) { this(context, null); }

    // Hàm dựng khi View được khai báo trong XML (hệ thống truyền attrs).
    public DonutChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        // Vẽ nét (viền) thay vì tô đặc: cung dày tạo thành hình vành khuyên.
        arcPaint.setStyle(Paint.Style.STROKE);
        // Đầu nét cắt thẳng (BUTT) để hai đầu mỗi lát phẳng, không bo tròn.
        arcPaint.setStrokeCap(Paint.Cap.BUTT);
        // Căn giữa chữ theo điểm vẽ.
        textPaint.setTextAlign(Paint.Align.CENTER);
        // Chữ màu trắng để nổi trên các lát màu.
        textPaint.setColor(0xFFFFFFFF);
        // In đậm giả cho dễ đọc.
        textPaint.setFakeBoldText(true);
        // Dùng phông Be Vietnam Pro đậm cho đồng bộ với app; nếu nạp không được thì giữ phông mặc định.
        android.graphics.Typeface face = ResourcesCompat.getFont(context, R.font.be_vietnam_pro_bold);
        if (face != null) textPaint.setTypeface(face);
    }

    /**
     * Thay toàn bộ các lát rồi vẽ lại.
     * @param newSegments danh sách lát mới, null nghĩa là xóa trống
     */
    public void setSegments(List<Segment> newSegments) {
        segments.clear();
        if (newSegments != null) segments.addAll(newSegments);
        // Báo hệ thống gọi lại onDraw ở lần vẽ kế tiếp.
        invalidate();
    }

    /** Vẽ biểu đồ. Chạy mỗi khi View cần vẽ lại nên chỉ làm phép tính nhẹ. */
    @Override
    protected void onDraw(Canvas canvas) {
        // Tổng các lát (bỏ qua giá trị âm) để tính tỉ lệ.
        long total = 0;
        for (Segment s : segments) total += Math.max(0, s.value);
        // Mật độ màn hình: đổi dp sang pixel để chữ có cùng kích thước thực trên mọi máy.
        float density = getResources().getDisplayMetrics().density;
        // Độ dày vành = 24% cạnh nhỏ của View.
        float stroke = Math.min(getWidth(), getHeight()) * 0.24f;
        arcPaint.setStrokeWidth(stroke);
        // Cỡ chữ 11dp đổi ra pixel.
        textPaint.setTextSize(11f * density);

        // Đường kính của đường tâm vành (trừ bề dày nét để vành không bị cắt mép).
        float size = Math.min(getWidth(), getHeight()) - stroke;
        // Tính góc trái-trên sao cho vòng tròn nằm giữa View.
        float left = (getWidth() - size) / 2f;
        float top = (getHeight() - size) / 2f;
        // Cập nhật hình chữ nhật bao quanh.
        oval.set(left, top, left + size, top + size);

        // Không có số liệu: không vẽ gì (View trống).
        if (total <= 0) return;
        // Góc bắt đầu. 0 độ của Android là hướng 3 giờ nên trừ 90 để bắt đầu từ 12 giờ.
        float start = -90f;
        for (Segment s : segments) {
            // Lát rỗng thì bỏ qua.
            if (s.value <= 0) continue;
            // Góc quét của lát = 360 độ x tỉ lệ.
            float sweep = 360f * s.value / total;
            arcPaint.setColor(s.color);
            // Trừ khe hở khỏi góc vẽ (không âm) để lát nhỏ không bị vẽ ngược.
            float drawSweep = Math.max(0f, sweep - GAP_DEGREES);
            // Vẽ cung; dịch điểm bắt đầu nửa khe hở để khe nằm đều hai bên.
            canvas.drawArc(oval, start + GAP_DEGREES / 2f, drawSweep, false, arcPaint);

            // Phần trăm làm tròn để ghi chữ.
            int percent = Math.round(100f * s.value / total);
            // Lát quá nhỏ (< 8%) thì không ghi chữ vì chật.
            if (percent >= 8) {
                // Góc giữa lát (radian), nơi đặt chữ.
                double mid = Math.toRadians(start + sweep / 2f);
                // Tọa độ x của chữ = tâm + cos(góc giữa) x bán kính.
                float cx = oval.centerX() + (float) Math.cos(mid) * size / 2f;
                // Tọa độ y của chữ.
                float cy = oval.centerY() + (float) Math.sin(mid) * size / 2f;
                // Điều chỉnh để chữ căn giữa theo chiều dọc (drawText vẽ theo đường nền chữ chứ không
                // theo tâm).
                float baseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f;
                // Ghi "NN%" vào giữa lát.
                canvas.drawText(percent + "%", cx, baseline, textPaint);
            }
            // Lát kế tiếp bắt đầu ngay sau lát này.
            start += sweep;
        }
    }
}
