package com.restaurantqr.report;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.restaurantqr.order.OrderingTest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

class ReportTest extends OrderingTest {

    private static final String JANUARY = "?from=2026-01-01&to=2026-01-03";

    private Account owner;
    private String token;
    private int soup;
    private int kulfi;

    @BeforeEach
    void setUp() throws Exception {
        owner = newOwner();
        openAroundTheClock(owner);
        jdbc.update("UPDATE restaurant_settings SET tax_percent = 10 WHERE restaurant_id = ?", owner.restaurantId());
        token = newToken(owner);
        soup = newItem(owner, category("Starters"), "Soup", "100.00");
        kulfi = newItem(owner, category("Desserts"), "Kulfi", "50.00");
        order(soup, 2, "COMPLETED", "2026-01-01"); // 200 + 20 tax
        order(kulfi, 3, "COMPLETED", "2026-01-03"); // 150 + 15 tax
        order(soup, 1, "CANCELLED", "2026-01-03");
        order(soup, 1, "REJECTED", "2026-01-03");
        order(soup, 1, "NEW", "2026-01-03");
        order(soup, 9, "COMPLETED", "2026-02-10"); // outside January; 900 + 90 tax
    }

    @Test
    void summaryCountsOnlyCompletedOrdersAsSales() throws Exception {
        report("/summary" + JANUARY)
                .andExpect(jsonPath("$.orders").value(5))
                .andExpect(jsonPath("$.completed").value(2))
                .andExpect(jsonPath("$.cancelled").value(1))
                .andExpect(jsonPath("$.rejected").value(1))
                .andExpect(jsonPath("$.sales").value(385.0))
                .andExpect(jsonPath("$.averageOrderValue").value(192.5));
        report("/summary?from=2025-01-01&to=2025-01-31")
                .andExpect(jsonPath("$.orders").value(0)).andExpect(jsonPath("$.averageOrderValue").value(0));
    }

    @Test
    void dailyAndMonthlyIncludeEmptyPeriods() throws Exception {
        report("/daily" + JANUARY)
                .andExpect(jsonPath("$[*].date", contains("2026-01-01", "2026-01-02", "2026-01-03")))
                .andExpect(jsonPath("$[*].orders", contains(1, 0, 4)))
                .andExpect(jsonPath("$[0].sales").value(220.0)).andExpect(jsonPath("$[1].sales").value(0));
        report("/monthly?year=2026").andExpect(jsonPath("$.length()").value(12))
                .andExpect(jsonPath("$[0].month").value("2026-01")).andExpect(jsonPath("$[0].sales").value(385.0))
                .andExpect(jsonPath("$[1].sales").value(990.0)).andExpect(jsonPath("$[11].orders").value(0));
    }

    @Test
    void itemsAndCategoriesExcludeTax() throws Exception {
        jdbc.update("UPDATE menu_items SET name = 'Mango kulfi' WHERE id = ?", kulfi);
        report("/popular-items" + JANUARY)
                .andExpect(jsonPath("$[*].name", contains("Mango kulfi", "Soup")))
                .andExpect(jsonPath("$[*].quantity", contains(3, 2)))
                .andExpect(jsonPath("$[0].sales").value(150.0));
        report("/popular-items" + JANUARY + "&limit=1").andExpect(jsonPath("$.length()").value(1));
        report("/categories" + JANUARY).andExpect(jsonPath("$[*].category", contains("Starters", "Desserts")))
                .andExpect(jsonPath("$[0].sales").value(200.0));
    }

    @Test
    void neverIncludesAnotherRestaurant() throws Exception {
        owner = newOwner();
        report("/summary" + JANUARY).andExpect(jsonPath("$.orders").value(0));
        report("/daily" + JANUARY).andExpect(jsonPath("$[*].orders", contains(0, 0, 0)));
        report("/monthly?year=2026").andExpect(jsonPath("$[0].orders").value(0));
        report("/popular-items" + JANUARY).andExpect(jsonPath("$").isEmpty());
        report("/categories" + JANUARY).andExpect(jsonPath("$").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"?from=2026-01-02&to=2026-01-01", "?from=2024-01-01&to=2026-01-01", "?from=x&to=y", ""})
    void rejectsInvalidPeriods(String period) throws Exception {
        get(owner, owner.restaurantUrl() + "/reports/summary" + period).andExpect(status().isBadRequest());
    }

    private ResultActions report(String path) throws Exception {
        return get(owner, owner.restaurantUrl() + "/reports" + path).andExpect(status().isOk());
    }

    private int category(String name) throws Exception {
        return JsonPath.read(create(owner, "/categories",
                "{\"name\":\"%s\",\"displayOrder\":1,\"active\":true}".formatted(name)), "$.id");
    }

    private void order(int item, int quantity, String status, String date) throws Exception {
        String total = new BigDecimal(item == soup ? 110 : 55).multiply(BigDecimal.valueOf(quantity)).toString();
        String id = JsonPath.read(place(UUID.randomUUID(), json(token, item, quantity, total))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.publicId");
        jdbc.update("UPDATE orders SET status = ?, business_date = ?::date WHERE public_id = ?::uuid", status, date, id);
    }
}
