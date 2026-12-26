package com.restaurantqr.order.entity;

import java.util.Set;

/** The life of an order. The allowed next steps are listed here and nowhere else. */
public enum OrderStatus {
    NEW,
    ACCEPTED,
    PREPARING,
    READY,
    SERVED,
    COMPLETED,
    REJECTED,
    CANCELLED;

    private Set<OrderStatus> next() {
        return switch (this) {
            case NEW -> Set.of(ACCEPTED, REJECTED, CANCELLED);
            case ACCEPTED -> Set.of(PREPARING, CANCELLED);
            case PREPARING -> Set.of(READY, CANCELLED);
            case READY -> Set.of(SERVED);
            case SERVED -> Set.of(COMPLETED);
            case COMPLETED, REJECTED, CANCELLED -> Set.of();
        };
    }

    public boolean canBecome(OrderStatus status) {
        return next().contains(status);
    }
}
