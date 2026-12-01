package com.roamroots.app.planner.data.llm;

import android.util.Log;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerationConfig;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.ai.type.Schema;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.PlanError;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Gọi Gemini qua Firebase AI Logic (SDK {@code firebase-ai}, backend Gemini Developer API).
 * Khóa API nằm phía Firebase, không nằm trong APK.
 *
 * <p>Thử lần lượt các model trong danh sách: model đầu bị ngừng hỗ trợ hoặc hết hạn mức thì tự
 * chuyển sang model kế. Mọi lỗi đều được ghi vào Logcat (tag {@code Planner}) kèm nguyên nhân thật
 * để biết vì sao AI không chạy (App Check, chưa bật API, sai tên model, mất mạng...).</p>
 *
 * <p>Toàn bộ phần dính SDK nằm gọn ở file này, các lớp khác không bị ảnh hưởng.</p>
 */
public class FirebaseAiLlmClient implements LlmClient {
    private static final String TAG = "Planner";

    private final String[] modelNames;
    private final long timeoutMs;

    /**
     * @param modelNames danh sách model Gemini, thử theo thứ tự
     * @param timeoutMs  thời gian chờ tối đa cho mỗi model; sinh lịch dài thường 10 đến 40 giây
     */
    public FirebaseAiLlmClient(String[] modelNames, long timeoutMs) {
        this.modelNames = modelNames;
        this.timeoutMs = timeoutMs;
    }

    @Override
    public String generateJson(String prompt, LlmSchema schema) throws GenerationException {
        GenerationException last = new GenerationException(PlanError.UNKNOWN);
        for (String name : modelNames) {
            try {
                String text = callModel(name, prompt, schema);
                Log.i(TAG, "AI trả lời thành công bằng model " + name);
                return text;
            } catch (GenerationException e) {
                last = e;
                Log.e(TAG, "AI lỗi với model " + name + ": " + e.getReason(), e.getCause() != null ? e.getCause() : e);
                // Hết giờ hoặc mất mạng thì đổi model cũng không giúp ích: dừng sớm.
                if (e.getReason() == PlanError.TIMEOUT || e.getReason() == PlanError.NO_NETWORK) break;
            }
        }
        throw last;
    }

    private String callModel(String modelName, String prompt, LlmSchema schema) throws GenerationException {
        ListenableFuture<GenerateContentResponse> future;
        try {
            GenerationConfig.Builder config = new GenerationConfig.Builder();
            config.responseMimeType = "application/json";
            config.responseSchema = toSdkSchema(schema);

            GenerativeModel model = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                    .generativeModel(modelName, config.build());
            GenerativeModelFutures futures = GenerativeModelFutures.from(model);
            Content content = new Content.Builder().addText(prompt).build();
            future = futures.generateContent(content);
        } catch (RuntimeException e) {
            // Khởi tạo SDK lỗi (ví dụ chưa cấu hình Firebase đúng).
            throw new GenerationException(PlanError.UNKNOWN, e);
        }

        try {
            GenerateContentResponse response = future.get(timeoutMs, TimeUnit.MILLISECONDS);
            String text = response.getText();
            if (text == null || text.trim().isEmpty()) {
                throw new GenerationException(PlanError.INVALID_RESPONSE);
            }
            return text;
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();     // giữ cờ ngắt cho tầng trên
            throw new CancellationException("Người dùng đã hủy");
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new GenerationException(PlanError.TIMEOUT, e);
        } catch (ExecutionException e) {
            throw new GenerationException(LlmErrorClassifier.classify(e), e);
        }
    }

    /** Đổi schema trung lập sang kiểu Schema của SDK. */
    private static Schema toSdkSchema(LlmSchema s) {
        switch (s.getType()) {
            case OBJECT:
                Map<String, Schema> props = new HashMap<>();
                for (Map.Entry<String, LlmSchema> e : s.getProperties().entrySet()) {
                    props.put(e.getKey(), toSdkSchema(e.getValue()));
                }
                return Schema.obj(props);
            case ARRAY:
                return Schema.array(toSdkSchema(s.getItems()));
            case INTEGER:
                return Schema.numInt();
            case STRING:
            default:
                return Schema.str();
        }
    }
}
