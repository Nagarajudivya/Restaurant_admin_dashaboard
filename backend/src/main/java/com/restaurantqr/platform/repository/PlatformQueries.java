package com.restaurantqr.platform.repository;

import com.restaurantqr.common.SearchPattern;
import com.restaurantqr.platform.dto.PlatformRestaurant;
import com.restaurantqr.platform.dto.PlatformStatistics;
import com.restaurantqr.platform.dto.PlatformUser;
import com.restaurantqr.restaurant.entity.RestaurantStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Read-only overviews across all restaurants. Plain SQL fits these better than entities. */
@Repository
@RequiredArgsConstructor
public class PlatformQueries {

    private static final String RESTAURANT_COLUMNS = """
            SELECT r.id, r.name, r.slug, r.status,
                   (SELECT u.email FROM restaurant_users ru
                      JOIN roles ro ON ro.id = ru.role_id AND ro.code = 'OWNER'
                      JOIN users u ON u.id = ru.user_id
                     WHERE ru.restaurant_id = r.id ORDER BY ru.id LIMIT 1) AS owner_email,
                   (SELECT count(*) FROM orders o
                     WHERE o.restaurant_id = r.id AND o.created_at > now() - interval '30 days') AS recent_orders,
                   (SELECT max(o.created_at) FROM orders o WHERE o.restaurant_id = r.id) AS last_order_at
              FROM restaurants r
            """;
    private static final String RESTAURANT_FILTER = """
             WHERE r.name ILIKE :pattern AND (CAST(:status AS varchar) IS NULL OR r.status = :status)
            """;
    private static final String USER_FILTER = " WHERE u.email ILIKE :pattern OR u.full_name ILIKE :pattern ";

    private final JdbcClient jdbc;

    public List<PlatformRestaurant> findRestaurants(String search, RestaurantStatus status, int page, int size) {
        return jdbc.sql(RESTAURANT_COLUMNS + RESTAURANT_FILTER + " ORDER BY r.id DESC LIMIT :size OFFSET :offset")
                .param("pattern", SearchPattern.contains(search)).param("status", nameOf(status))
                .param("size", size).param("offset", (long) page * size)
                .query(PlatformQueries::toRestaurant).list();
    }

    public long countRestaurants(String search, RestaurantStatus status) {
        return jdbc.sql("SELECT count(*) FROM restaurants r" + RESTAURANT_FILTER)
                .param("pattern", SearchPattern.contains(search)).param("status", nameOf(status))
                .query(Long.class).single();
    }

    public Optional<PlatformRestaurant> findRestaurant(Long id) {
        return jdbc.sql(RESTAURANT_COLUMNS + " WHERE r.id = :id").param("id", id)
                .query(PlatformQueries::toRestaurant).optional();
    }

    public List<PlatformUser> findUsers(String search, int page, int size) {
        return jdbc.sql("SELECT u.id, u.full_name, u.email, u.active FROM users u" + USER_FILTER
                        + "ORDER BY u.id DESC LIMIT :size OFFSET :offset")
                .param("pattern", SearchPattern.contains(search)).param("size", size).param("offset", (long) page * size)
                .query((rs, row) -> new PlatformUser(rs.getLong("id"), rs.getString("full_name"),
                        rs.getString("email"), rs.getBoolean("active")))
                .list();
    }

    public long countUsers(String search) {
        return jdbc.sql("SELECT count(*) FROM users u" + USER_FILTER)
                .param("pattern", SearchPattern.contains(search)).query(Long.class).single();
    }

    /** "Today" is each restaurant's own date, because restaurants may be in different timezones. */
    public PlatformStatistics statistics() {
        return jdbc.sql("""
                SELECT (SELECT count(*) FROM restaurants) AS restaurants,
                       (SELECT count(*) FROM restaurants WHERE status = 'ACTIVE') AS active_restaurants,
                       (SELECT count(*) FROM users) AS users,
                       (SELECT count(*) FROM orders o JOIN restaurant_settings s USING (restaurant_id)
                         WHERE o.business_date = CAST(now() AT TIME ZONE s.timezone AS date)) AS orders_today
                """)
                .query((rs, row) -> new PlatformStatistics(rs.getLong("restaurants"),
                        rs.getLong("active_restaurants"), rs.getLong("users"), rs.getLong("orders_today")))
                .single();
    }

    private static PlatformRestaurant toRestaurant(ResultSet rs, int row) throws SQLException {
        Timestamp lastOrder = rs.getTimestamp("last_order_at");
        return new PlatformRestaurant(rs.getLong("id"), rs.getString("name"), rs.getString("slug"),
                RestaurantStatus.valueOf(rs.getString("status")), rs.getString("owner_email"),
                rs.getLong("recent_orders"), lastOrder == null ? null : lastOrder.toInstant());
    }

    private static String nameOf(RestaurantStatus status) {
        return status == null ? null : status.name();
    }
}
