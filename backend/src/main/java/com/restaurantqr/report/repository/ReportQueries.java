package com.restaurantqr.report.repository;

import com.restaurantqr.report.dto.CategorySales;
import com.restaurantqr.report.dto.DailySales;
import com.restaurantqr.report.dto.ItemSales;
import com.restaurantqr.report.dto.MonthlySales;
import com.restaurantqr.report.dto.SalesSummary;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * The database adds up the numbers, so no order has to be loaded into memory. business_date is
 * already the date at the restaurant, so no time zone conversion is needed.
 */
@Repository
@RequiredArgsConstructor
public class ReportQueries {

    private final JdbcClient jdbc;

    public SalesSummary summary(Long restaurantId, LocalDate from, LocalDate to) {
        return period("""
                SELECT count(*) AS orders,
                       count(*) FILTER (WHERE status = 'COMPLETED') AS completed,
                       count(*) FILTER (WHERE status = 'CANCELLED') AS cancelled,
                       count(*) FILTER (WHERE status = 'REJECTED') AS rejected,
                       coalesce(sum(total_amount) FILTER (WHERE status = 'COMPLETED'), 0) AS sales,
                       coalesce(round(avg(total_amount) FILTER (WHERE status = 'COMPLETED'), 2), 0)
                           AS average_order_value
                  FROM orders
                 WHERE restaurant_id = :restaurantId AND business_date BETWEEN :from AND :to
                """, restaurantId, from, to).query(SalesSummary.class).single();
    }

    /** generate_series also gives the days without orders, so a chart has no gaps. */
    public List<DailySales> daily(Long restaurantId, LocalDate from, LocalDate to) {
        return period("""
                SELECT day::date AS date, count(o.id) AS orders,
                       coalesce(sum(o.total_amount) FILTER (WHERE o.status = 'COMPLETED'), 0) AS sales
                  FROM generate_series(CAST(:from AS date), CAST(:to AS date), interval '1 day') AS day
                  LEFT JOIN orders o ON o.restaurant_id = :restaurantId AND o.business_date = day::date
                 GROUP BY day ORDER BY day
                """, restaurantId, from, to).query(DailySales.class).list();
    }

    public List<MonthlySales> monthly(Long restaurantId, LocalDate from, LocalDate to) {
        return period("""
                SELECT to_char(m, 'YYYY-MM') AS month, count(o.id) AS orders,
                       coalesce(sum(o.total_amount) FILTER (WHERE o.status = 'COMPLETED'), 0) AS sales
                  FROM generate_series(CAST(:from AS date), CAST(:to AS date), interval '1 month') AS m
                  LEFT JOIN orders o ON o.restaurant_id = :restaurantId
                       AND o.business_date >= m::date AND o.business_date < (m + interval '1 month')::date
                 GROUP BY m ORDER BY m
                """, restaurantId, from, to).query(MonthlySales.class).list();
    }

    /** Grouped by item, so a renamed dish stays one row and shows its current name. */
    public List<ItemSales> popularItems(Long restaurantId, LocalDate from, LocalDate to, int limit) {
        return period("""
                SELECT m.id AS menu_item_id, m.name, sum(i.quantity) AS quantity, sum(i.line_total) AS sales
                  FROM orders o
                  JOIN order_items i ON i.restaurant_id = o.restaurant_id AND i.order_id = o.id
                  JOIN menu_items m ON m.id = i.menu_item_id
                 WHERE o.restaurant_id = :restaurantId AND o.business_date BETWEEN :from AND :to
                   AND o.status = 'COMPLETED'
                 GROUP BY m.id, m.name
                 ORDER BY quantity DESC, sales DESC, m.id
                 LIMIT :limit
                """, restaurantId, from, to).param("limit", limit).query(ItemSales.class).list();
    }

    public List<CategorySales> categories(Long restaurantId, LocalDate from, LocalDate to) {
        return period("""
                SELECT i.category_name AS category, sum(i.quantity) AS quantity, sum(i.line_total) AS sales
                  FROM orders o
                  JOIN order_items i ON i.restaurant_id = o.restaurant_id AND i.order_id = o.id
                 WHERE o.restaurant_id = :restaurantId AND o.business_date BETWEEN :from AND :to
                   AND o.status = 'COMPLETED'
                 GROUP BY i.category_name
                 ORDER BY sales DESC, category
                """, restaurantId, from, to).query(CategorySales.class).list();
    }

    private JdbcClient.StatementSpec period(String sql, Long restaurantId, LocalDate from, LocalDate to) {
        return jdbc.sql(sql).param("restaurantId", restaurantId).param("from", from).param("to", to);
    }
}
