package com.restaurantqr.order.dto;

import com.restaurantqr.order.entity.CustomerOrder;
import com.restaurantqr.order.entity.OrderStatus;
import com.restaurantqr.order.entity.OrderStatusHistory;
import java.time.Instant;
import java.util.List;

/** One order with its history. The list leaves the history out, because it is loaded every few seconds. */
public record OrderDetails(OrderResponse order, List<StatusChange> history) {

    /** changedBy is null when the customer made the change. */
    public record StatusChange(OrderStatus from, OrderStatus to, String changedBy, String reason, Instant at) {

        static StatusChange from(OrderStatusHistory row) {
            String name = row.getChangedBy() == null ? null : row.getChangedBy().getFullName();
            return new StatusChange(row.getFromStatus(), row.getToStatus(), name, row.getReason(), row.getCreatedAt());
        }
    }

    public static OrderDetails from(CustomerOrder order) {
        return new OrderDetails(OrderResponse.from(order),
                order.getHistory().stream().map(StatusChange::from).toList());
    }
}
