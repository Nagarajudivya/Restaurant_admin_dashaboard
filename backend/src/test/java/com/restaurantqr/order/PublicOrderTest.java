package com.restaurantqr.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

class PublicOrderTest extends OrderingTest {

    private Account owner;
    private String token;
    private int tikka;
    private int soup;

    @BeforeEach
    void setUp() throws Exception {
        owner = newOwner();
        openAroundTheClock(owner);
        jdbc.update("UPDATE restaurant_settings SET tax_percent = 5 WHERE restaurant_id = ?", owner.restaurantId());
        token = newToken(owner);
        int starters = JsonPath.read(create(owner, "/categories",
                "{\"name\":\"Starters\",\"displayOrder\":1,\"active\":true}"), "$.id");
        tikka = newItem(owner, starters, "Paneer Tikka", "240.00");
        soup = newItem(owner, starters, "Soup", "90.50");
    }

    @Test
    void savesTheOrderWithPricesFromTheDatabase() throws Exception {
        String body = place(UUID.randomUUID(), """
                {"qrToken":"%s","customerName":" Meera ","specialInstructions":"Less spicy",
                 "expectedTotal":599.03,"items":[
                   {"menuItemId":%d,"quantity":2,"specialInstructions":"No onion","unitPrice":1},
                   {"menuItemId":%d,"quantity":1}]}""".formatted(token, tikka, soup))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderNumber").value(1))
                .andExpect(jsonPath("$.tableNumber").value("T1"))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.subtotal").value(570.5))
                .andExpect(jsonPath("$.taxAmount").value(28.53))
                .andExpect(jsonPath("$.totalAmount").value(599.03))
                .andExpect(jsonPath("$.items[*].name", contains("Paneer Tikka", "Soup")))
                .andExpect(jsonPath("$.items[0].lineTotal").value(480.0))
                .andExpect(jsonPath("$.items[0].specialInstructions").value("No onion"))
                .andExpect(jsonPath("$.history[*].status", contains("NEW")))
                .andReturn().getResponse().getContentAsString();
        assertThat(jdbc.queryForObject("SELECT customer_name FROM orders WHERE restaurant_id = ?", String.class,
                owner.restaurantId())).isEqualTo("Meera");

        String publicId = JsonPath.read(body, "$.publicId");
        String later = mvc.perform(MockMvcRequestBuilders.get(URL + "/" + publicId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(599.03))
                .andReturn().getResponse().getContentAsString();
        assertThat(later).doesNotContain("Meera", "\"id\"", "restaurantId", "idempotencyKey");
        mvc.perform(MockMvcRequestBuilders.get(URL + "/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void anOldOrderKeepsItsNameAndPrice() throws Exception {
        String publicId = JsonPath.read(order(UUID.randomUUID(), tikka, 1, "252.00")
                .andReturn().getResponse().getContentAsString(), "$.publicId");
        jdbc.update("UPDATE menu_items SET name = 'Renamed', price = 1, deleted_at = now() WHERE id = ?", tikka);
        mvc.perform(MockMvcRequestBuilders.get(URL + "/" + publicId))
                .andExpect(jsonPath("$.items[0].name").value("Paneer Tikka"))
                .andExpect(jsonPath("$.totalAmount").value(252.0));
    }

    // ----- one checkout, one order -----

    @Test
    void repeatingARequestReturnsTheFirstOrder() throws Exception {
        UUID key = UUID.randomUUID();
        String first = order(key, soup, 1, "95.03").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        // Even when the code was replaced and the price changed before the phone tried again.
        jdbc.update("UPDATE qr_codes SET status = 'REPLACED' WHERE token = ?", token);
        jdbc.update("UPDATE menu_items SET price = 500 WHERE id = ?", soup);
        order(key, soup, 1, "95.03").andExpect(status().isOk())
                .andExpect(jsonPath("$.publicId").value(JsonPath.<String>read(first, "$.publicId")));
        assertThat(savedOrders()).isEqualTo(1);
    }

    @Test
    void simultaneousIdenticalRequestsCreateOneOrder() throws Exception {
        UUID key = UUID.randomUUID();
        List<MockHttpServletResponse> responses = together(6, () -> order(key, soup, 1, "95.03"));
        assertThat(responses).extracting(MockHttpServletResponse::getStatus)
                .containsExactlyInAnyOrder(201, 200, 200, 200, 200, 200);
        assertThat(savedOrders()).isEqualTo(1);
    }

    @Test
    void simultaneousOrdersFromDifferentTablesGetDifferentNumbers() throws Exception {
        List<String> tokens = new ArrayList<>(List.of(token));
        for (int i = 2; i <= 6; i++) {
            tokens.add(newToken(owner, "T" + i));
        }
        var next = tokens.iterator();
        List<MockHttpServletResponse> responses = together(6, () -> {
            String own;
            synchronized (next) {
                own = next.next();
            }
            return place(UUID.randomUUID(), json(own, soup, 1, "95.03"));
        });
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
        assertThat(jdbc.queryForList("SELECT order_number FROM orders WHERE restaurant_id = ? ORDER BY 1",
                Integer.class, owner.restaurantId())).containsExactly(1, 2, 3, 4, 5, 6);
    }

    // ----- refused orders -----

    @Test
    void refusesATotalThatDiffersFromTheRealPrices() throws Exception {
        order(UUID.randomUUID(), tikka, 2, "1.00").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRICE_CHANGED"));
        assertThat(savedOrders()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "UPDATE menu_items SET available = false WHERE restaurant_id = ?",
            "UPDATE menu_items SET deleted_at = now() WHERE restaurant_id = ?",
            "UPDATE categories SET active = false WHERE restaurant_id = ?"})
    void refusesDishesThatAreNotOnTheMenu(String change) throws Exception {
        jdbc.update(change, owner.restaurantId());
        order(UUID.randomUUID(), soup, 1, "95.03").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ITEM_UNAVAILABLE"));
    }

    @Test
    void refusesAnotherRestaurantsDish() throws Exception {
        Account other = newOwner();
        int category = JsonPath.read(create(other, "/categories",
                "{\"name\":\"Starters\",\"displayOrder\":1,\"active\":true}"), "$.id");
        int foreign = newItem(other, category, "Foreign dish", "10.00");
        order(UUID.randomUUID(), foreign, 1, "10.50").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ITEM_UNAVAILABLE"));
        assertThat(savedOrders()).isZero();
    }

    @Test
    void refusesOrdersWhileOrderingIsOff() throws Exception {
        jdbc.update("UPDATE restaurant_tables SET active = false WHERE restaurant_id = ?", owner.restaurantId());
        refused("NOT_ACCEPTING_ORDERS", 409);
        jdbc.update("UPDATE restaurant_tables SET active = true WHERE restaurant_id = ?", owner.restaurantId());
        jdbc.update("UPDATE restaurant_settings SET accepting_orders = false WHERE restaurant_id = ?",
                owner.restaurantId());
        refused("NOT_ACCEPTING_ORDERS", 409);
        jdbc.update("UPDATE restaurant_settings SET accepting_orders = true WHERE restaurant_id = ?",
                owner.restaurantId());
        jdbc.update("DELETE FROM restaurant_working_hours WHERE restaurant_id = ?", owner.restaurantId());
        refused("RESTAURANT_CLOSED", 409);
        jdbc.update("UPDATE qr_codes SET status = 'INACTIVE' WHERE token = ?", token);
        refused("QR_INACTIVE", 410);
        token = "unknown";
        refused("NOT_FOUND", 404);
    }

    @Test
    void limitsOrdersFromOneTable() throws Exception {
        for (int i = 0; i < 20; i++) {
            order(UUID.randomUUID(), soup, 1, "95.03").andExpect(status().isCreated());
        }
        refused("TOO_MANY_REQUESTS", 429);
        token = newToken(owner, "T2");
        order(UUID.randomUUID(), soup, 1, "95.03").andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderNumber").value(21));
    }

    @Test
    void validatesTheRequest() throws Exception {
        order(UUID.randomUUID(), soup, 0, "0").andExpect(status().isBadRequest());
        order(UUID.randomUUID(), soup, 51, "0").andExpect(status().isBadRequest());
        place(UUID.randomUUID(), "{\"qrToken\":\"%s\",\"expectedTotal\":0,\"items\":[]}".formatted(token))
                .andExpect(status().isBadRequest());
        place(UUID.randomUUID(), json(token, soup, 1, "95.03").replace("{\"qr", "{\"customerPhone\":\"abc\",\"qr"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("customerPhone"));
        mvc.perform(MockMvcRequestBuilders.post(URL).contentType(MediaType.APPLICATION_JSON)
                .content(json(token, soup, 1, "95.03"))).andExpect(status().isBadRequest());
    }

    // ----- helpers -----

    private void refused(String code, int status) throws Exception {
        order(UUID.randomUUID(), soup, 1, "95.03").andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code));
    }

    private ResultActions order(UUID key, int item, int quantity, String expectedTotal) throws Exception {
        return place(key, json(token, item, quantity, expectedTotal));
    }

    private int savedOrders() {
        return jdbc.queryForObject("SELECT count(*) FROM orders WHERE restaurant_id = ?", Integer.class,
                owner.restaurantId());
    }
}
