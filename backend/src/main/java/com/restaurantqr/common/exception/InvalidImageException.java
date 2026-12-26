package com.restaurantqr.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidImageException extends ApiException {

    public InvalidImageException(String message) {
        super(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "INVALID_IMAGE", message);
    }
}
