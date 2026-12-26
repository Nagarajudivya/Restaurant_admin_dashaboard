package com.restaurantqr.order.service;

import com.restaurantqr.common.Texts;
import com.restaurantqr.common.exception.BadRequestException;
import com.restaurantqr.common.exception.ConflictException;
import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.common.exception.TooManyRequestsException;
import com.restaurantqr.menu.entity.MenuItem;
import com.restaurantqr.menu.repository.MenuItemRepository;
import com.restaurantqr.order.dto.PlaceOrderRequest;
import com.restaurantqr.order.dto.PlaceOrderRequest.Line;
import com.restaurantqr.order.dto.PublicOrder;
import com.restaurantqr.order.entity.CustomerOrder;
import com.restaurantqr.order.entity.OrderAmounts;
import com.restaurantqr.order.entity.OrderStatus;
import com.restaurantqr.order.repository.OrderNumbers;
import com.restaurantqr.order.repository.OrderRepository;
import com.restaurantqr.publicmenu.dto.PublicContext.UnavailableReason;
import com.restaurantqr.publicmenu.service.TableScanService;
import com.restaurantqr.qr.entity.QrCode;
import com.restaurantqr.restaurant.entity.RestaurantSettings;
import com.restaurantqr.restaurant.repository.RestaurantSettingsRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Orders placed and viewed by customers, who are not logged in. */
@Service
@RequiredArgsConstructor
public class PublicOrderService {

    static final int MAX_ORDERS_PER_TABLE = 20;
    private static final Duration TABLE_WINDOW = Duration.ofMinutes(10);
    private static final BigDecimal MAX_TOTAL = new BigDecimal("9999999.99");

    private final TableScanService scans;
    private final MenuItemRepository menuItems;
    private final OrderRepository orders;
    private final OrderNumbers orderNumbers;
    private final RestaurantSettingsRepository settings;
    private final Clock clock;

    /** created is false when the same checkout was already saved, and order is then the saved one. */
    public record Placed(PublicOrder order, boolean created) {
    }

    /** Everything is saved in one transaction: the order, its items, its number and its history. */
    @Transactional
    public Placed place(UUID idempotencyKey, PlaceOrderRequest request) {
        // The lock makes a repeated request wait here, so it finds the order saved by the first one.
        QrCode code = scans.findForUpdate(request.qrToken());
        RestaurantSettings config = settings.findById(code.getRestaurantId()).orElseThrow();
        String restaurantName = config.getRestaurant().getName();
        Optional<CustomerOrder> earlier =
                orders.findByRestaurantIdAndIdempotencyKey(code.getRestaurantId(), idempotencyKey);
        if (earlier.isPresent()) {
            return new Placed(PublicOrder.from(earlier.get(), restaurantName), false);
        }

        requireOrdering(code, config);
        Map<Long, MenuItem> dishes = loadDishes(code.getRestaurantId(), request.items());
        OrderAmounts amounts = OrderAmounts.of(subtotal(request.items(), dishes), config.getTaxPercent());
        if (amounts.total().compareTo(MAX_TOTAL) > 0) {
            throw new BadRequestException("ORDER_TOO_LARGE", "This order is too large. Please ask the staff.");
        }
        if (amounts.total().compareTo(request.expectedTotal()) != 0) {
            throw new ConflictException("PRICE_CHANGED",
                    "Prices have changed. Please check the new total and order again.");
        }

        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of(config.getTimezone())));
        CustomerOrder order = new CustomerOrder(code.getTable(), config, amounts, today,
                orderNumbers.next(code.getRestaurantId(), today), idempotencyKey);
        order.setCustomerName(Texts.blankToNull(request.customerName()));
        order.setCustomerPhone(Texts.blankToNull(request.customerPhone()));
        order.setSpecialInstructions(Texts.blankToNull(request.specialInstructions()));
        request.items().forEach(line -> order.addItem(dishes.get(line.menuItemId()), line.quantity(),
                Texts.blankToNull(line.specialInstructions())));
        return new Placed(PublicOrder.from(orders.save(order), restaurantName), true);
    }

    @Transactional(readOnly = true)
    public PublicOrder get(UUID publicId) {
        return toPublicOrder(require(publicId));
    }

    /** If the restaurant accepts at the same moment, only one change succeeds and the other gets 409. */
    @Transactional
    public PublicOrder cancel(UUID publicId) {
        CustomerOrder order = require(publicId);
        if (order.getStatus() != OrderStatus.NEW) {
            throw new ConflictException("CANNOT_CANCEL",
                    "The restaurant has already answered this order. Please ask the staff.");
        }
        order.changeStatus(OrderStatus.CANCELLED, null, null);
        orders.flush();
        return toPublicOrder(order);
    }

    private CustomerOrder require(UUID publicId) {
        return orders.findByPublicId(publicId).orElseThrow(() -> new ResourceNotFoundException("Order"));
    }

    private PublicOrder toPublicOrder(CustomerOrder order) {
        String name = settings.findById(order.getRestaurantId()).orElseThrow().getRestaurant().getName();
        return PublicOrder.from(order, name);
    }

    private void requireOrdering(QrCode code, RestaurantSettings config) {
        scans.requireUsable(code);
        UnavailableReason reason = scans.unavailableReason(code, config);
        if (reason == UnavailableReason.CLOSED) {
            throw new ConflictException("RESTAURANT_CLOSED", "The restaurant is closed right now.");
        }
        if (reason != null) {
            throw new ConflictException("NOT_ACCEPTING_ORDERS",
                    "Orders cannot be placed here right now. Please ask the staff.");
        }
        // Anyone with a photo of the code can order, so one table cannot flood the kitchen.
        long recent = orders.countRecentOfTable(code.getRestaurantId(), code.getTable().getId(),
                clock.instant().minus(TABLE_WINDOW));
        if (recent >= MAX_ORDERS_PER_TABLE) {
            throw new TooManyRequestsException("Too many orders from this table. Please ask the staff.");
        }
    }

    /** Looks only inside this restaurant, so another restaurant's dish counts as unavailable. */
    private Map<Long, MenuItem> loadDishes(Long restaurantId, List<Line> lines) {
        var ids = lines.stream().map(Line::menuItemId).collect(Collectors.toSet());
        Map<Long, MenuItem> dishes = menuItems.findOrderable(restaurantId, ids).stream()
                .collect(Collectors.toMap(MenuItem::getId, Function.identity()));
        if (dishes.size() < ids.size()) {
            throw new ConflictException("ITEM_UNAVAILABLE",
                    "Some dishes are no longer available. Please check your cart.");
        }
        return dishes;
    }

    private static BigDecimal subtotal(List<Line> lines, Map<Long, MenuItem> dishes) {
        return lines.stream()
                .map(line -> dishes.get(line.menuItemId()).getPrice().multiply(BigDecimal.valueOf(line.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
