package com.boilerplate.app.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        boolean success,
        int status,
        String code,
        String message,
        String path,
        String correlationId,
        Instant timestamp,
        List<FieldValidationError> errors
) {
    public record FieldValidationError(String field, String message, Object rejectedValue) {}

    public static ErrorResponse of(int status, String code, String message, String path, String correlationId) {
        return new ErrorResponse(false, status, code, message, path, correlationId, Instant.now(), null);
    }

    public static ErrorResponse ofValidation(int status, String code, String message, String path, String correlationId,
                                             List<FieldValidationError> errors) {
        return new ErrorResponse(false, status, code, message, path, correlationId, Instant.now(), errors);
    }
}
