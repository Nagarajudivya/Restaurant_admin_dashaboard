package com.restaurantqr.order.service;

import com.restaurantqr.common.PageResponse;
import com.restaurantqr.common.Texts;
import com.restaurantqr.common.exception.ConflictException;
import com.restaurantqr.common.exception.InvalidFieldException;
import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.order.dto.ChangeStatusRequest;
import com.restaurantqr.order.dto.OrderDetails;
import com.restaurantqr.order.dto.OrderResponse;
import com.restaurantqr.order.entity.CustomerOrder;
import com.restaurantqr.order.entity.OrderStatus;
import com.restaurantqr.order.repository.OrderRepository;
import com.restaurantqr.user.repository.UserRepository;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Orders as handled by the restaurant's owner and staff. */
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final LocalDate FIRST_DAY = LocalDate.of(2000, 1, 1);
    private static final LocalDate LAST_DAY = LocalDate.of(2999, 12, 31);

    private final OrderRepository orders;
    private final UserRepository users;

    /** Newest first. Without statuses or dates, all orders are included. */
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> list(Long restaurantId, Collection<OrderStatus> statuses,
                                            LocalDate from, LocalDate to, int page, int size) {
        var wanted = statuses == null || statuses.isEmpty() ? List.of(OrderStatus.values()) : statuses;
        var found = orders.search(restaurantId, wanted, from == null ? FIRST_DAY : from, to == null ? LAST_DAY : to,
                PageRequest.of(page, size));
        return PageResponse.of(found.map(OrderResponse::from).getContent(), page, size, found.getTotalElements());
    }

    @Transactional(readOnly = true)
    public OrderDetails get(Long restaurantId, Long id) {
        return OrderDetails.from(require(restaurantId, id));
    }

    @Transactional
    public OrderResponse changeStatus(Long restaurantId, Long id, Long userId, ChangeStatusRequest request) {
        CustomerOrder order = require(restaurantId, id);
        if (order.getVersion() != request.version()) {
            throw new ConflictException("ORDER_CHANGED",
                    "Order %d was changed by someone else. Please check it again.".formatted(order.getOrderNumber()));
        }
        OrderStatus next = request.status();
        String reason = Texts.blankToNull(request.reason());
        if (reason == null && (next == OrderStatus.REJECTED || next == OrderStatus.CANCELLED)) {
            throw new InvalidFieldException("reason", "Enter a reason");
        }
        order.changeStatus(next, users.getReferenceById(userId), reason);
        // A loaded order is saved by itself. Flushing now gives the response the new version, and a
        // change made at the same moment fails here.
        orders.flush();
        return OrderResponse.from(order);
    }

    private CustomerOrder require(Long restaurantId, Long id) {
        return orders.findInRestaurant(id, restaurantId).orElseThrow(() -> new ResourceNotFoundException("Order"));
    }
}
