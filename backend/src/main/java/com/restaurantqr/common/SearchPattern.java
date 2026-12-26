package com.restaurantqr.common;

/** Builds patterns for SQL LIKE and ILIKE. */
public final class SearchPattern {

    private SearchPattern() {
    }

    /** Escapes % and _ so that they are searched for literally. */
    public static String contains(String search) {
        return "%" + search.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
