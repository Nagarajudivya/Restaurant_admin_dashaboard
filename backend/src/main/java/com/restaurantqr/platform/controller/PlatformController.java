package com.restaurantqr.platform.controller;

import com.restaurantqr.common.ActiveRequest;
import com.restaurantqr.common.PageResponse;
import com.restaurantqr.platform.dto.PlatformRestaurant;
import com.restaurantqr.platform.dto.PlatformStatistics;
import com.restaurantqr.platform.dto.PlatformUser;
import com.restaurantqr.platform.dto.RestaurantStatusRequest;
import com.restaurantqr.platform.service.PlatformService;
import com.restaurantqr.restaurant.entity.RestaurantStatus;
import com.restaurantqr.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** SecurityConfig allows /api/v1/admin/** only for super administrators. */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class PlatformController {

    private final PlatformService platformService;

    @GetMapping("/restaurants")
    public PageResponse<PlatformRestaurant> restaurants(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) RestaurantStatus status,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return platformService.restaurants(search, status, page, size);
    }

    @PatchMapping("/restaurants/{id}/status")
    public PlatformRestaurant setRestaurantStatus(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id,
                                                  @Valid @RequestBody RestaurantStatusRequest request) {
        return platformService.setRestaurantStatus(admin.id(), id, request.status());
    }

    @GetMapping("/users")
    public PageResponse<PlatformUser> users(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return platformService.users(search, page, size);
    }

    @PatchMapping("/users/{id}/status")
    public PlatformUser setUserActive(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id,
                                      @Valid @RequestBody ActiveRequest request) {
        return platformService.setUserActive(admin.id(), id, request.active());
    }

    @GetMapping("/statistics")
    public PlatformStatistics statistics() {
        return platformService.statistics();
    }
}
