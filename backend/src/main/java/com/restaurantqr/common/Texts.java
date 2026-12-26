package com.restaurantqr.common;

public final class Texts {

    private Texts() {
    }

    /** Optional text is stored either as real text or as NULL, never as an empty string. */
    public static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
