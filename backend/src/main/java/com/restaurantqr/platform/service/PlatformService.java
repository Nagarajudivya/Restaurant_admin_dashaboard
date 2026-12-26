package com.restaurantqr.platform.service;

import com.restaurantqr.auth.service.RefreshTokenService;
import com.restaurantqr.common.PageResponse;
import com.restaurantqr.common.exception.ConflictException;
import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.platform.dto.PlatformRestaurant;
import com.restaurantqr.platform.dto.PlatformStatistics;
import com.restaurantqr.platform.dto.PlatformUser;
import com.restaurantqr.platform.repository.PlatformQueries;
import com.restaurantqr.restaurant.entity.RestaurantStatus;
import com.restaurantqr.restaurant.repository.RestaurantRepository;
import com.restaurantqr.user.entity.User;
import com.restaurantqr.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformService {

    private final PlatformQueries queries;
    private final RestaurantRepository restaurants;
    private final UserRepository users;
    private final RefreshTokenService refreshTokens;

    @Transactional(readOnly = true)
    public PageResponse<PlatformRestaurant> restaurants(String search, RestaurantStatus status, int page, int size) {
        return PageResponse.of(queries.findRestaurants(search, status, page, size), page, size,
                queries.countRestaurants(search, status));
    }

    @Transactional
    public PlatformRestaurant setRestaurantStatus(Long adminId, Long restaurantId, RestaurantStatus status) {
        restaurants.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant"))
                .setStatus(status);
        restaurants.flush(); // the query below reads the database directly
        log.info("Administrator {} set restaurant {} to {}", adminId, restaurantId, status);
        return queries.findRestaurant(restaurantId).orElseThrow();
    }

    @Transactional(readOnly = true)
    public PageResponse<PlatformUser> users(String search, int page, int size) {
        return PageResponse.of(queries.findUsers(search, page, size), page, size, queries.countUsers(search));
    }

    @Transactional
    public PlatformUser setUserActive(Long adminId, Long userId, boolean active) {
        if (adminId.equals(userId) && !active) {
            throw new ConflictException("OWN_ACCOUNT", "You cannot deactivate your own account");
        }
        User user = users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User"));
        user.setActive(active);
        PlatformUser response = new PlatformUser(user.getId(), user.getFullName(), user.getEmail(), active);
        if (!active) {
            refreshTokens.endAllSessions(userId);
        }
        log.info("Administrator {} set user {} active={}", adminId, userId, active);
        return response;
    }

    @Transactional(readOnly = true)
    public PlatformStatistics statistics() {
        return queries.statistics();
    }
}
