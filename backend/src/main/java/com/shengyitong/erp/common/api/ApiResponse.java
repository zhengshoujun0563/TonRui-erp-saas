package com.shengyitong.erp.common.api;

import java.util.List;
import java.util.UUID;

public record ApiResponse<T>(
        String code,
        String message,
        T data,
        List<Object> details,
        String traceId
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(ErrorCode.OK.name(), "success", data, null, UUID.randomUUID().toString());
    }

    public static ApiResponse<Void> ok() {
        return ok(null);
    }

    public static ApiResponse<Void> error(ErrorCode errorCode, String message) {
        return new ApiResponse<>(
                errorCode.name(),
                message != null ? message : errorCode.getDefaultMessage(),
                null,
                null,
                UUID.randomUUID().toString()
        );
    }
}
