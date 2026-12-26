package com.restaurantqr.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** A rule that annotations cannot express, reported in the same format as annotation failures. */
@Getter
public class InvalidFieldException extends ApiException {

    private final String field;

    public InvalidFieldException(String field, String message) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
        this.field = field;
    }
}
