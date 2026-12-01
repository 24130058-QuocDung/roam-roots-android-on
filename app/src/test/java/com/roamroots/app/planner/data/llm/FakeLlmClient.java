package com.roamroots.app.planner.data.llm;

import com.roamroots.app.planner.domain.model.GenerationException;

/**
 * Client giả: trả một chuỗi JSON cố định hoặc ném lỗi định sẵn, không cần mạng.
 * Dùng cho unit test và để chạy thử giao diện trên máy ảo khi chưa có khóa API.
 */
public class FakeLlmClient implements LlmClient {
    private final String response;
    private final GenerationException error;
    private int calls;
    private String lastPrompt;

    private FakeLlmClient(String response, GenerationException error) {
        this.response = response;
        this.error = error;
    }

    public static FakeLlmClient returning(String json) {
        return new FakeLlmClient(json, null);
    }

    public static FakeLlmClient failing(GenerationException error) {
        return new FakeLlmClient(null, error);
    }

    @Override
    public String generateJson(String prompt, LlmSchema schema) throws GenerationException {
        calls++;
        lastPrompt = prompt;
        if (error != null) {
            throw error;
        }
        return response;
    }

    public int getCalls() { return calls; }
    public String getLastPrompt() { return lastPrompt; }
}
