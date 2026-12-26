package com.restaurantqr.platform.dto;

import com.restaurantqr.restaurant.entity.RestaurantStatus;
import java.time.Instant;

public record PlatformRestaurant(Long id, String name, String slug, RestaurantStatus status, String ownerEmail,
                                 long ordersLast30Days, Instant lastOrderAt) {
}
