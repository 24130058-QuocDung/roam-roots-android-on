package com.roamroots.app.planner.domain.model;

/** Nguồn chọn địa điểm của lịch trình: AI (Gemini) hay thuật toán nội bộ. */
public enum PlanSource {
    AI, RULE;

    public static PlanSource fromName(String name) {
        return "AI".equals(name) ? AI : RULE;
    }
}
