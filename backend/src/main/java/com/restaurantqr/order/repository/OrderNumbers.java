package com.restaurantqr.order.repository;

import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OrderNumbers {

    private final JdbcClient jdbc;

    /**
     * One statement reads and increases the counter, so two orders never get the same number.
     * "SELECT max(number) + 1" would give simultaneous orders the same one.
     */
    public int next(Long restaurantId, LocalDate businessDate) {
        return jdbc.sql("""
                        INSERT INTO order_counters (restaurant_id, business_date, last_number)
                        VALUES (:restaurantId, :businessDate, 1)
                        ON CONFLICT (restaurant_id, business_date)
                        DO UPDATE SET last_number = order_counters.last_number + 1
                        RETURNING last_number
                        """)
                .param("restaurantId", restaurantId).param("businessDate", businessDate)
                .query(Integer.class).single();
    }
}
