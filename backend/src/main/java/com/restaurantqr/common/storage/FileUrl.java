package com.restaurantqr.common.storage;

/** Converts a stored file name into the address served by WebConfig. */
public final class FileUrl {

    private FileUrl() {
    }

    public static String of(String name) {
        return name == null ? null : "/files/" + name;
    }
}
