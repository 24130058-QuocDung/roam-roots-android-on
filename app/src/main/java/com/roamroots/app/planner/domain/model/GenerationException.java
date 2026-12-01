package com.roamroots.app.planner.domain.model;

/** Bộ sinh lịch (AI hoặc luật) không tạo được bản nháp hợp lệ. Mang mã lý do. */
public class GenerationException extends Exception {
    private final PlanError reason;

    public GenerationException(PlanError reason) {
        super(reason.name());
        this.reason = reason;
    }

    public GenerationException(PlanError reason, Throwable cause) {
        super(reason.name(), cause);
        this.reason = reason;
    }

    public PlanError getReason() { return reason; }
}
