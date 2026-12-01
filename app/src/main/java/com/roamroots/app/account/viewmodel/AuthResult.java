package com.roamroots.app.account.viewmodel;

/** Kết quả một thao tác của màn tài khoản/hồ sơ: đang chạy, thành công hoặc lỗi kèm thông điệp. */
public class AuthResult {
    public enum Status { LOADING, SUCCESS, ERROR }

    public final Status status;
    public final String message;

    private AuthResult(Status status, String message) {
        this.status = status;
        this.message = message;
    }

    public static AuthResult loading() {
        return new AuthResult(Status.LOADING, null);
    }

    public static AuthResult success(String message) {
        return new AuthResult(Status.SUCCESS, message);
    }

    public static AuthResult error(String message) {
        return new AuthResult(Status.ERROR, message);
    }
}
