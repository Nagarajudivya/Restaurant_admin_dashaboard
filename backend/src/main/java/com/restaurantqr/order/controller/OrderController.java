package com.restaurantqr.order.controller;

import com.restaurantqr.common.PageResponse;
import com.restaurantqr.order.dto.ChangeStatusRequest;
import com.restaurantqr.order.dto.OrderDetails;
import com.restaurantqr.order.dto.OrderResponse;
import com.restaurantqr.order.entity.OrderStatus;
import com.restaurantqr.order.service.OrderService;
import com.restaurantqr.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** For the owner and the staff. */
@RestController
@RequestMapping("/api/v1/restaurants/{restaurantId}/orders")
@PreAuthorize("@restaurantAccess.isMember(#restaurantId)")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @GetMapping
    public PageResponse<OrderResponse> list(
            @PathVariable Long restaurantId,
            @RequestParam(required = false) List<OrderStatus> status,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return orderService.list(restaurantId, status, from, to, page, size);
    }

    @GetMapping("/{id}")
    public OrderDetails get(@PathVariable Long restaurantId, @PathVariable Long id) {
        return orderService.get(restaurantId, id);
    }

    @PatchMapping("/{id}/status")
    public OrderResponse changeStatus(@PathVariable Long restaurantId, @PathVariable Long id,
                                      @AuthenticationPrincipal CurrentUser user,
                                      @Valid @RequestBody ChangeStatusRequest request) {
        return orderService.changeStatus(restaurantId, id, user.id(), request);
    }
}
