package com.restaurantqr.demo;

import com.restaurantqr.menu.entity.MenuItem;
import com.restaurantqr.order.entity.OrderAmounts;
import com.restaurantqr.order.entity.OrderStatus;
import com.restaurantqr.order.repository.OrderNumbers;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Writes orders of the past month. The ordering service always uses the current time, so these rows
 * are inserted directly. The database still checks every total and every link.
 */
@Component
@Profile("demo")
@RequiredArgsConstructor
class DemoOrders {

    private static final int DAYS = 30;
    private static final List<OrderStatus> WAY = List.of(OrderStatus.NEW, OrderStatus.ACCEPTED,
            OrderStatus.PREPARING, OrderStatus.READY, OrderStatus.SERVED, OrderStatus.COMPLETED);
    /** Minutes after ordering at which each step of WAY happens. */
    private static final int[] MINUTES = {0, 2, 4, 20, 23, 50};
    private static final int[] HOURS = {12, 13, 13, 14, 19, 20, 20, 21};
    private static final String[] CUSTOMERS = {"Meera", "Arjun", "Fatima", "Rahul", "Divya", "Joseph", null, null};

    private final JdbcClient jdbc;
    private final OrderNumbers numbers;
    private final Random random = new Random(42); // the same demo every time

    record Shop(Long restaurantId, ZoneId zone, BigDecimal taxPercent, List<Long> tableIds, List<MenuItem> dishes,
                Long staffUserId) {
    }

    void addPastMonth(Shop shop, Instant now) {
        LocalDate today = LocalDate.ofInstant(now, shop.zone());
        for (int day = DAYS - 1; day >= 0; day--) {
            LocalDate date = today.minusDays(day);
            int count = 5 + random.nextInt(5) + (date.getDayOfWeek().getValue() >= 6 ? 4 : 0);
            List<Instant> times = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                times.add(date.atTime(HOURS[random.nextInt(HOURS.length)], random.nextInt(60))
                        .atZone(shop.zone()).toInstant());
            }
            Collections.sort(times); // so that order numbers follow the time
            for (Instant time : times) {
                if (time.plus(Duration.ofHours(1)).isBefore(now)) {
                    int dice = random.nextInt(20);
                    add(shop, time, dice == 0 ? OrderStatus.CANCELLED
                            : dice == 1 ? OrderStatus.REJECTED : OrderStatus.COMPLETED);
                }
            }
        }
    }

    /** Orders in every column of the live page. */
    void addOpenOrders(Shop shop, Instant now) {
        for (OrderStatus status : List.of(OrderStatus.SERVED, OrderStatus.READY, OrderStatus.PREPARING,
                OrderStatus.ACCEPTED, OrderStatus.NEW, OrderStatus.NEW)) {
            add(shop, now.minus(Duration.ofMinutes(MINUTES[WAY.indexOf(status)] + 1L)), status);
        }
    }

    private void add(Shop shop, Instant time, OrderStatus status) {
        List<MenuItem> dishes = new ArrayList<>(shop.dishes());
        Collections.shuffle(dishes, random);
        // The first dishes of the menu are ordered more often, so the reports show favourites.
        dishes.set(0, shop.dishes().get(random.nextInt(4)));
        List<MenuItem> chosen = dishes.stream().distinct().limit(1 + random.nextInt(3)).toList();
        int[] quantities = chosen.stream().mapToInt(dish -> 1 + random.nextInt(3)).toArray();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (int i = 0; i < quantities.length; i++) {
            subtotal = subtotal.add(chosen.get(i).getPrice().multiply(BigDecimal.valueOf(quantities[i])));
        }
        OrderAmounts amounts = OrderAmounts.of(subtotal, shop.taxPercent());
        LocalDate date = LocalDate.ofInstant(time, shop.zone());

        Long orderId = jdbc.sql("""
                        INSERT INTO orders (restaurant_id, table_id, business_date, order_number, idempotency_key,
                            status, customer_name, currency, subtotal, tax_percent, tax_amount, total_amount,
                            created_at, updated_at)
                        VALUES (:restaurant, :table, :date, :number, :key, :status, :customer, 'INR', :subtotal,
                            :taxPercent, :tax, :total, :time, :time)
                        RETURNING id
                        """)
                .param("restaurant", shop.restaurantId())
                .param("table", shop.tableIds().get(random.nextInt(shop.tableIds().size())))
                .param("date", date).param("number", numbers.next(shop.restaurantId(), date))
                .param("key", UUID.randomUUID()).param("status", status.name())
                .param("customer", CUSTOMERS[random.nextInt(CUSTOMERS.length)])
                .param("subtotal", amounts.subtotal()).param("taxPercent", shop.taxPercent())
                .param("tax", amounts.tax()).param("total", amounts.total()).param("time", Timestamp.from(time))
                .query(Long.class).single();

        for (int i = 0; i < quantities.length; i++) {
            MenuItem dish = chosen.get(i);
            jdbc.sql("""
                            INSERT INTO order_items (restaurant_id, order_id, menu_item_id, item_name, category_name,
                                unit_price, quantity, line_total, special_instructions)
                            VALUES (:restaurant, :order, :dish, :name, :category, :price, :quantity,
                                :price * :quantity, :note)
                            """)
                    .param("restaurant", shop.restaurantId()).param("order", orderId).param("dish", dish.getId())
                    .param("name", dish.getName()).param("category", dish.getCategory().getName())
                    .param("price", dish.getPrice()).param("quantity", quantities[i])
                    .param("note", random.nextInt(8) == 0 ? "Less spicy, please" : null).update();
        }
        addHistory(shop, orderId, time, status);
    }

    private void addHistory(Shop shop, Long orderId, Instant time, OrderStatus status) {
        addStep(orderId, null, OrderStatus.NEW, null, null, time);
        if (status == OrderStatus.CANCELLED) {
            addStep(orderId, OrderStatus.NEW, status, null, null, time.plusSeconds(60)); // by the customer
        } else if (status == OrderStatus.REJECTED) {
            addStep(orderId, OrderStatus.NEW, status, "The kitchen is very busy right now", shop.staffUserId(),
                    time.plusSeconds(120));
        } else {
            for (int step = 1; step <= WAY.indexOf(status); step++) {
                addStep(orderId, WAY.get(step - 1), WAY.get(step), null, shop.staffUserId(),
                        time.plus(Duration.ofMinutes(MINUTES[step])));
            }
        }
    }

    private void addStep(Long orderId, OrderStatus from, OrderStatus to, String reason, Long userId, Instant time) {
        jdbc.sql("""
                        INSERT INTO order_status_history
                            (order_id, from_status, to_status, reason, changed_by_user_id, created_at)
                        VALUES (:order, :from, :to, :reason, :user, :time)
                        """)
                .param("order", orderId).param("from", from == null ? null : from.name()).param("to", to.name())
                .param("reason", reason).param("user", userId).param("time", Timestamp.from(time)).update();
    }
}
