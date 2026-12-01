package com.roamroots.app.core.permission;

public enum PermissionResult {
    /** Có quyền vị trí chính xác và GPS đang bật. Thiếu quyền thông báo vẫn là GRANTED. */
    GRANTED,
    DENIED_LOCATION,
    GPS_DISABLED
}
