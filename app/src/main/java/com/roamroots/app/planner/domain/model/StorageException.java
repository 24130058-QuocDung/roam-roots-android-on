package com.roamroots.app.planner.domain.model;

/** Lỗi khi ghi hoặc đọc cơ sở dữ liệu cục bộ. */
public class StorageException extends RuntimeException {
    public StorageException(Throwable cause) {
        super(cause);
    }
}
