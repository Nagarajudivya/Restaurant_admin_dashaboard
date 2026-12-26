package com.restaurantqr.common;

import jakarta.validation.constraints.NotNull;

/** Switches something on or off. */
public record ActiveRequest(@NotNull Boolean active) {
}
