package com.restaurantqr.restaurant.dto;

import com.restaurantqr.common.storage.FileUrl;
import com.restaurantqr.restaurant.entity.Restaurant;
import com.restaurantqr.restaurant.entity.RestaurantStatus;

public record RestaurantResponse(
        Long id,
        String slug,
        String name,
        String description,
        String phone,
        String email,
        String addressLine,
        String city,
        String state,
        String postalCode,
        String logoUrl,
        String coverUrl,
        RestaurantStatus status) {

    public static RestaurantResponse from(Restaurant r) {
        return new RestaurantResponse(r.getId(), r.getSlug(), r.getName(), r.getDescription(), r.getPhone(),
                r.getEmail(), r.getAddressLine(), r.getCity(), r.getState(), r.getPostalCode(),
                FileUrl.of(r.getLogoPath()), FileUrl.of(r.getCoverPath()), r.getStatus());
    }
}
