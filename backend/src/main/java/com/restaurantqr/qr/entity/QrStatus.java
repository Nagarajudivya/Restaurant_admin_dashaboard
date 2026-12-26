package com.restaurantqr.qr.entity;

public enum QrStatus {
    ACTIVE,
    /** Switched off by the owner; can be switched on again. */
    INACTIVE,
    /** Replaced by a newer code; never works again. */
    REPLACED
}
