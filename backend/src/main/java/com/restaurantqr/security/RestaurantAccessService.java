package com.restaurantqr.security;

import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.restaurant.repository.RestaurantUserRepository;
import com.restaurantqr.user.entity.RoleCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * The gate for every restaurant endpoint, used from {@code @PreAuthorize}. The restaurant ID in a URL
 * is only a request; membership in the database decides. Outsiders get 404, so they cannot learn
 * which restaurant IDs exist. Members with the wrong role get 403.
 */
@Service("restaurantAccess")
@RequiredArgsConstructor
public class RestaurantAccessService {

    private final RestaurantUserRepository memberships;

    public boolean isMember(Long restaurantId) {
        requireRole(restaurantId);
        return true;
    }

    public boolean isOwner(Long restaurantId) {
        return requireRole(restaurantId) == RoleCode.OWNER;
    }

    private RoleCode requireRole(Long restaurantId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CurrentUser user)) {
            throw new ResourceNotFoundException("Restaurant");
        }
        return memberships.findActiveRole(user.id(), restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant"));
    }
}
