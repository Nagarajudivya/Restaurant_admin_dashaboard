package com.restaurantqr.order.dto;

import com.restaurantqr.order.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** version is the one the client last saw, so nobody acts on an outdated screen. */
public record ChangeStatusRequest(
        @NotNull OrderStatus status,
        @Size(max = 300) String reason,
        @NotNull Long version) {
}
