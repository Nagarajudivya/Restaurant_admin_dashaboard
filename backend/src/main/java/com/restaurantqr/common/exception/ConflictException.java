package com.restaurantqr.common.exception;

import org.springframework.http.HttpStatus;

/** The request is valid but conflicts with current state, such as a duplicate table number. */
public class ConflictException extends ApiException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
