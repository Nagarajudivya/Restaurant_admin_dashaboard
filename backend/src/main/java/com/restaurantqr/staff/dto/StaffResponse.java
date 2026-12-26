package com.restaurantqr.staff.dto;

import com.restaurantqr.restaurant.entity.RestaurantUser;
import com.restaurantqr.user.entity.RoleCode;

/** The ID is the membership's ID, because one person can work in several restaurants. */
public record StaffResponse(Long id, Long userId, String fullName, String email, RoleCode role, boolean active) {

    public static StaffResponse from(RestaurantUser m) {
        return new StaffResponse(m.getId(), m.getUser().getId(), m.getUser().getFullName(),
                m.getUser().getEmail(), m.getRole().getCode(), m.isActive());
    }
}
