package com.ministry.api.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.slf4j.MDC;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        ApiError error,
        Instant timestamp,
        String path,
        String traceId
) {
    private static final String TRACE_ID_KEY = "traceId";

    public static <T> ApiResponse<T> ok(T data, String message) {
        return new ApiResponse<>(true, message, data, null, Instant.now(), null, MDC.get(TRACE_ID_KEY));
    }

    public static <T> ApiResponse<T> ok(T data) {
        return ok(data, "Request processed successfully");
    }

    public static ApiResponse<Void> okMessage(String message) {
        return new ApiResponse<>(true, message, null, null, Instant.now(), null, MDC.get(TRACE_ID_KEY));
    }

    public static <T> ApiResponse<T> error(ApiError error, String path) {
        return new ApiResponse<>(false, error.message(), null, error, Instant.now(), path, MDC.get(TRACE_ID_KEY));
    }
}
