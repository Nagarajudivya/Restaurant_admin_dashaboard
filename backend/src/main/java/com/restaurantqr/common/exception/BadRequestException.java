package com.restaurantqr.common.exception;

import org.springframework.http.HttpStatus;

/** Input that passes field validation but is still wrong, such as an incorrect current password. */
public class BadRequestException extends ApiException {

    public BadRequestException(String code, String message) {
        super(HttpStatus.BAD_REQUEST, code, message);
    }
}
