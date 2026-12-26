package com.restaurantqr.order.dto;

import com.restaurantqr.order.entity.CustomerOrder;
import com.restaurantqr.order.entity.OrderItem;
import com.restaurantqr.order.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** An order as the restaurant sees it. */
public record OrderResponse(Long id, long version, int orderNumber, LocalDate businessDate, String tableNumber,
                            OrderStatus status, String customerName, String customerPhone,
                            String specialInstructions, String currency, BigDecimal subtotal, BigDecimal taxPercent,
                            BigDecimal taxAmount, BigDecimal totalAmount, Instant createdAt, List<Item> items) {

    public record Item(String name, BigDecimal unitPrice, int quantity, BigDecimal lineTotal,
                       String specialInstructions) {

        static Item from(OrderItem item) {
            return new Item(item.getItemName(), item.getUnitPrice(), item.getQuantity(), item.getLineTotal(),
                    item.getSpecialInstructions());
        }
    }

    public static OrderResponse from(CustomerOrder order) {
        return new OrderResponse(order.getId(), order.getVersion(), order.getOrderNumber(), order.getBusinessDate(),
                order.getTable().getTableNumber(), order.getStatus(), order.getCustomerName(),
                order.getCustomerPhone(), order.getSpecialInstructions(), order.getCurrency(), order.getSubtotal(),
                order.getTaxPercent(), order.getTaxAmount(), order.getTotalAmount(), order.getCreatedAt(),
                order.getItems().stream().map(Item::from).toList());
    }
}
