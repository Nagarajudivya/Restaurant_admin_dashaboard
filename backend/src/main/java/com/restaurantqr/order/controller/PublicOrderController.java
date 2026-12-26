package com.restaurantqr.order.controller;

import com.restaurantqr.order.dto.PlaceOrderRequest;
import com.restaurantqr.order.dto.PublicOrder;
import com.restaurantqr.order.service.PublicOrderService;
import com.restaurantqr.order.service.PublicOrderService.Placed;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Open to everyone: SecurityConfig permits /api/v1/public/** without a login. */
@RestController
@RequestMapping("/api/v1/public/orders")
@RequiredArgsConstructor
public class PublicOrderController {

    private final PublicOrderService orderService;

    /** 201 for a new order; 200 when this checkout was already saved. */
    @PostMapping
    public ResponseEntity<PublicOrder> place(@RequestHeader("Idempotency-Key") UUID idempotencyKey,
                                             @Valid @RequestBody PlaceOrderRequest request) {
        Placed placed = orderService.place(idempotencyKey, request);
        return ResponseEntity.status(placed.created() ? HttpStatus.CREATED : HttpStatus.OK).body(placed.order());
    }

    @GetMapping("/{publicId}")
    public PublicOrder get(@PathVariable UUID publicId) {
        return orderService.get(publicId);
    }

    /** Possible only until the restaurant accepts the order. */
    @PostMapping("/{publicId}/cancel")
    public PublicOrder cancel(@PathVariable UUID publicId) {
        return orderService.cancel(publicId);
    }
}
