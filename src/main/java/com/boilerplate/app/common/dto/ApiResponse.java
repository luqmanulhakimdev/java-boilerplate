package com.boilerplate.app.common.dto;

import com.boilerplate.app.common.constant.HeaderConstants;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.slf4j.MDC;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        String correlationId,
        Instant timestamp
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, "Success", data, MDC.get(HeaderConstants.MDC_CORRELATION_ID), Instant.now());
    }

    public static <T> ApiResponse<T> ok(String message, T data) {
        return new ApiResponse<>(true, message, data, MDC.get(HeaderConstants.MDC_CORRELATION_ID), Instant.now());
    }

    public static ApiResponse<Void> okMessage(String message) {
        return new ApiResponse<>(true, message, null, MDC.get(HeaderConstants.MDC_CORRELATION_ID), Instant.now());
    }
}
