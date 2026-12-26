package com.restaurantqr.security;

import com.restaurantqr.user.entity.RoleCode;

/** The authenticated user. Controllers receive it with {@code @AuthenticationPrincipal}. */
public record CurrentUser(Long id, RoleCode platformRole) {
}
