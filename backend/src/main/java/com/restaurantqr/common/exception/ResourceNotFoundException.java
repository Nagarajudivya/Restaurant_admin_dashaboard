package com.restaurantqr.common.exception;

import org.springframework.http.HttpStatus;

/** Also used when a resource exists but belongs to another restaurant, so its existence is not revealed. */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String resource) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", resource + " not found");
    }
}
