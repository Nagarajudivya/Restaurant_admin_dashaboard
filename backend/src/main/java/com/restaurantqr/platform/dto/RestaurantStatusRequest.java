package com.restaurantqr.platform.dto;

import com.restaurantqr.restaurant.entity.RestaurantStatus;
import jakarta.validation.constraints.NotNull;

public record RestaurantStatusRequest(@NotNull RestaurantStatus status) {
}
