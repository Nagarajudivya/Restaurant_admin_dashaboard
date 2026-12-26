package com.restaurantqr.publicmenu.dto;

import java.math.BigDecimal;

/** What a customer sees after scanning. Contains only information meant for the public. */
public record PublicContext(RestaurantInfo restaurant, TableInfo table, boolean canOrder,
                            UnavailableReason unavailableReason) {

    public record RestaurantInfo(String name, String slug, String description, String logoUrl, String coverUrl,
                                 String currency, BigDecimal taxPercent) {
    }

    public record TableInfo(String tableNumber) {
    }

    /** Why ordering is off. The menu can still be read. */
    public enum UnavailableReason {
        RESTAURANT_INACTIVE,
        TABLE_INACTIVE,
        NOT_ACCEPTING_ORDERS,
        CLOSED
    }
}
