package com.restaurantqr.order.entity;

import com.restaurantqr.menu.entity.MenuItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Copies the name, category and price, so editing the menu never changes a past order. */
@Getter
@Entity
@Table(name = "order_items")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long restaurantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", updatable = false)
    private CustomerOrder order;

    @Column(nullable = false, updatable = false)
    private Long menuItemId;

    @Column(nullable = false, updatable = false, length = 150)
    private String itemName;

    @Column(nullable = false, updatable = false, length = 100)
    private String categoryName;

    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal lineTotal;

    @Column(updatable = false, length = 300)
    private String specialInstructions;

    OrderItem(CustomerOrder order, MenuItem menuItem, int quantity, String specialInstructions) {
        this.order = order;
        this.restaurantId = order.getRestaurantId();
        this.menuItemId = menuItem.getId();
        this.itemName = menuItem.getName();
        this.categoryName = menuItem.getCategory().getName();
        this.unitPrice = menuItem.getPrice();
        this.quantity = quantity;
        this.lineTotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
        this.specialInstructions = specialInstructions;
    }
}
