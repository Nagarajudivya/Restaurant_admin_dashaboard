package com.restaurantqr.order.entity;

import com.restaurantqr.common.exception.ConflictException;
import com.restaurantqr.common.persistence.BaseEntity;
import com.restaurantqr.menu.entity.MenuItem;
import com.restaurantqr.restaurant.entity.RestaurantSettings;
import com.restaurantqr.table.entity.RestaurantTable;
import com.restaurantqr.user.entity.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Not called Order, because ORDER is a reserved word in SQL and in JPQL. */
@Getter
@Entity
@Table(name = "orders")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CustomerOrder extends BaseEntity {

    /** Given to the customer. Random, so nobody can find other orders by counting. */
    @Column(nullable = false, unique = true, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(nullable = false, updatable = false)
    private Long restaurantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "table_id", updatable = false)
    private RestaurantTable table;

    /** The date at the restaurant. Order numbers start from 1 again on each date. */
    @Column(nullable = false, updatable = false)
    private LocalDate businessDate;

    @Column(nullable = false, updatable = false)
    private int orderNumber;

    /** Chosen by the browser for each checkout. A repeated request carries the same key. */
    @Column(nullable = false, updatable = false)
    private UUID idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.NEW;

    @Setter
    @Column(length = 100)
    private String customerName;

    @Setter
    @Column(length = 20)
    private String customerPhone;

    @Setter
    @Column(length = 500)
    private String specialInstructions;

    // Currency, tax rate and amounts are copies, so later changes never alter an old order.
    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal subtotal;

    @Column(nullable = false, updatable = false, precision = 5, scale = 2)
    private BigDecimal taxPercent;

    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal taxAmount;

    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    /** Optimistic locking: an update based on old data fails instead of overwriting a newer one. */
    @Version
    private long version;

    @OrderBy("id")
    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
    private List<OrderItem> items = new ArrayList<>();

    @OrderBy("id")
    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
    private List<OrderStatusHistory> history = new ArrayList<>();

    public CustomerOrder(RestaurantTable table, RestaurantSettings settings, OrderAmounts amounts,
                         LocalDate businessDate, int orderNumber, UUID idempotencyKey) {
        this.restaurantId = table.getRestaurantId();
        this.table = table;
        this.currency = settings.getCurrency();
        this.taxPercent = settings.getTaxPercent();
        this.subtotal = amounts.subtotal();
        this.taxAmount = amounts.tax();
        this.totalAmount = amounts.total();
        this.businessDate = businessDate;
        this.orderNumber = orderNumber;
        this.idempotencyKey = idempotencyKey;
        this.history.add(new OrderStatusHistory(this, null, OrderStatus.NEW, null, null));
    }

    public void addItem(MenuItem menuItem, int quantity, String instructions) {
        items.add(new OrderItem(this, menuItem, quantity, instructions));
    }

    /** The only way to change the status, so every change is checked and recorded. A null user is the customer. */
    public void changeStatus(OrderStatus next, User changedBy, String reason) {
        if (!status.canBecome(next)) {
            throw new ConflictException("INVALID_STATUS_CHANGE",
                    "Order %d can no longer be changed this way.".formatted(orderNumber));
        }
        history.add(new OrderStatusHistory(this, status, next, changedBy, reason));
        status = next;
    }
}
