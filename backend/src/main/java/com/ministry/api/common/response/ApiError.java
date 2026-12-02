package com.ministry.api.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(
        String code,
        String message,
        Map<String, String> fieldErrors,
        List<String> details
) {
    public static ApiError of(String code, String message) {
        return new ApiError(code, message, null, null);
    }

    public static ApiError withFieldErrors(String code, String message, Map<String, String> fieldErrors) {
        return new ApiError(code, message, fieldErrors, null);
    }

    public static ApiError withDetails(String code, String message, List<String> details) {
        return new ApiError(code, message, null, details);
    }
}
