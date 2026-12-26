package com.restaurantqr.order.dto;

import com.restaurantqr.order.entity.CustomerOrder;
import com.restaurantqr.order.entity.OrderItem;
import com.restaurantqr.order.entity.OrderStatus;
import com.restaurantqr.order.entity.OrderStatusHistory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** An order as its customer sees it. The name and phone number are left out, since links get shared. */
public record PublicOrder(UUID publicId, int orderNumber, String tableNumber, String restaurantName,
                          OrderStatus status, String currency, BigDecimal subtotal, BigDecimal taxPercent,
                          BigDecimal taxAmount, BigDecimal totalAmount, String specialInstructions,
                          List<Item> items, List<StatusChange> history) {

    public record Item(String name, BigDecimal unitPrice, int quantity, BigDecimal lineTotal,
                       String specialInstructions) {

        static Item from(OrderItem item) {
            return new Item(item.getItemName(), item.getUnitPrice(), item.getQuantity(), item.getLineTotal(),
                    item.getSpecialInstructions());
        }
    }

    public record StatusChange(OrderStatus status, String reason, Instant at) {

        static StatusChange from(OrderStatusHistory row) {
            return new StatusChange(row.getToStatus(), row.getReason(), row.getCreatedAt());
        }
    }

    public static PublicOrder from(CustomerOrder order, String restaurantName) {
        return new PublicOrder(order.getPublicId(), order.getOrderNumber(), order.getTable().getTableNumber(),
                restaurantName, order.getStatus(), order.getCurrency(), order.getSubtotal(), order.getTaxPercent(),
                order.getTaxAmount(), order.getTotalAmount(), order.getSpecialInstructions(),
                order.getItems().stream().map(Item::from).toList(),
                order.getHistory().stream().map(StatusChange::from).toList());
    }
}
