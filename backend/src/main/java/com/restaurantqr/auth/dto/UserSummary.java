package com.restaurantqr.auth.dto;

import com.restaurantqr.restaurant.entity.RestaurantUser;
import com.restaurantqr.user.entity.RoleCode;
import com.restaurantqr.user.entity.User;
import java.util.List;

public record UserSummary(
        Long id,
        String fullName,
        String email,
        RoleCode platformRole,
        boolean mustChangePassword,
        List<Membership> memberships) {

    public record Membership(Long restaurantId, String restaurantName, String slug, RoleCode role) {
    }

    public static UserSummary from(User user, List<RestaurantUser> memberships) {
        List<Membership> items = memberships.stream()
                .map(m -> new Membership(m.getRestaurant().getId(), m.getRestaurant().getName(),
                        m.getRestaurant().getSlug(), m.getRole().getCode()))
                .toList();
        return new UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.platformRoleCode(),
                user.isMustChangePassword(), items);
    }
}
