package com.roamroots.app.planner.data.llm;

import com.roamroots.app.planner.domain.model.GenerationException;

/**
 * Cổng duy nhất tới một mô hình ngôn ngữ. Điểm mở rộng: thêm nhà cung cấp mới (OpenAI, mô hình tự
 * host...) chỉ cần một lớp hiện thực interface này.
 *
 * <p>Hiện thực phải: (1) CHẶN và trả chuỗi JSON thô (gọi ở luồng nền), (2) đổi mọi lỗi mạng/quota/
 * hết giờ thành {@link GenerationException} có mã PlanError tương ứng (dùng {@link LlmErrorClassifier}),
 * (3) khi luồng bị ngắt thì ném {@link java.util.concurrent.CancellationException}, KHÔNG nuốt.</p>
 */
public interface LlmClient {
    /** @return JSON thô của mô hình, theo đúng {@code schema} */
    String generateJson(String prompt, LlmSchema schema) throws GenerationException;
}
