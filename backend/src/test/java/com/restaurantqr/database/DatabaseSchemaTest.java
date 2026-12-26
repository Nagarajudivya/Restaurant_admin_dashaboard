package com.restaurantqr.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.restaurantqr.PostgresTestConfig;
import com.restaurantqr.restaurant.entity.Restaurant;
import com.restaurantqr.restaurant.entity.RestaurantStatus;
import com.restaurantqr.restaurant.repository.RestaurantRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Proves the rules PostgreSQL must enforce even if application code has a bug. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
@Transactional // each test is rolled back
class DatabaseSchemaTest {

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private RestaurantRepository restaurants;
    @Autowired
    private EntityManager entityManager;

    @Test
    void migrationsSeedTheThreeRoles() {
        assertThat(jdbc.queryForList("SELECT code FROM roles", String.class))
                .containsExactlyInAnyOrder("SUPER_ADMIN", "OWNER", "STAFF");
    }

    @Test
    void savesAndReloadsARestaurant() {
        Long id = newRestaurant("schema-test-leaf");
        entityManager.clear(); // forces a real SELECT instead of the cached object

        Restaurant found = restaurants.findById(id).orElseThrow();

        assertThat(found.getSlug()).isEqualTo("schema-test-leaf");
        assertThat(found.getStatus()).isEqualTo(RestaurantStatus.ACTIVE);
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
    }

    @Test
    void menuItemCannotUseAnotherRestaurantsCategory() {
        Long first = newRestaurant("first");
        Long second = newRestaurant("second");
        Long firstCategory = jdbc.queryForObject(
                "INSERT INTO categories (restaurant_id, name) VALUES (?, 'Starters') RETURNING id",
                Long.class, first);
        String insertItem = "INSERT INTO menu_items (restaurant_id, category_id, name, price, food_type) "
                + "VALUES (?, ?, 'Soup', 100, 'VEG')";

        assertThat(jdbc.update(insertItem, first, firstCategory)).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update(insertItem, second, firstCategory))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("foreign key");
    }

    @Test
    void tableNumberIsUniqueOnlyWithinARestaurant() {
        Long first = newRestaurant("first");
        Long second = newRestaurant("second");
        newTable(first, "T1");
        newTable(second, "T1");

        assertThatThrownBy(() -> newTable(first, "t1"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_tables_number");
    }

    @Test
    void tableHasOnlyOneCurrentQrCode() {
        Long restaurant = newRestaurant("first");
        Long table = newTable(restaurant, "T1");
        String insertQr = "INSERT INTO qr_codes (restaurant_id, table_id, token, status) VALUES (?, ?, ?, ?)";
        jdbc.update(insertQr, restaurant, table, "old", "REPLACED");
        jdbc.update(insertQr, restaurant, table, "current", "ACTIVE");

        assertThatThrownBy(() -> jdbc.update(insertQr, restaurant, table, "extra", "ACTIVE"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_qr_current_per_table");
    }

    private Long newRestaurant(String slug) {
        return restaurants.saveAndFlush(new Restaurant("Test " + slug, slug)).getId();
    }

    private Long newTable(Long restaurantId, String number) {
        return jdbc.queryForObject(
                "INSERT INTO restaurant_tables (restaurant_id, table_number) VALUES (?, ?) RETURNING id",
                Long.class, restaurantId, number);
    }
}
