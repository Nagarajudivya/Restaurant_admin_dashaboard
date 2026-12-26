package com.restaurantqr.common.exception;

import org.springframework.http.HttpStatus;

/** Something that existed but has been withdrawn, such as a replaced QR code. */
public class GoneException extends ApiException {

    public GoneException(String code, String message) {
        super(HttpStatus.GONE, code, message);
    }
}
