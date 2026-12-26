package com.restaurantqr.common.exception;

import java.time.Instant;
import java.util.List;

/** The single error format returned by every endpoint. */
public record ApiError(
        Instant timestamp,
        int status,
        String code,
        String message,
        String path,
        String requestId,
        List<FieldViolation> fieldErrors) {

    public record FieldViolation(String field, String message) {
    }
}
