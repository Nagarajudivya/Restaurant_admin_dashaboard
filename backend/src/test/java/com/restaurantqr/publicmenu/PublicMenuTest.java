package com.restaurantqr.publicmenu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.restaurantqr.ApiIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

class PublicMenuTest extends ApiIntegrationTest {

    private Account owner;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        owner = newOwner();
        token = newToken(owner);
    }

    @Test
    void showsTheMenuInDisplayOrderWithoutLogin() throws Exception {
        int desserts = newCategory(owner, "Desserts", 2, true);
        int starters = newCategory(owner, "Starters", 1, true);
        newItem(owner, desserts, "Kulfi", 1, true);
        newItem(owner, starters, "Soup", 2, true);
        newItem(owner, starters, "Paneer Tikka", 1, true);

        String body = menu(token).andExpect(status().isOk())
                .andExpect(jsonPath("$.categories[*].name", contains("Starters", "Desserts")))
                .andExpect(jsonPath("$.categories[0].items[*].name", contains("Paneer Tikka", "Soup")))
                .andExpect(jsonPath("$.categories[0].items[0].price").value(120.5))
                .andExpect(jsonPath("$.categories[0].items[0].foodType").value("VEG"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("restaurantId", "createdAt", "deletedAt", "displayOrder");
    }

    @Test
    void hidesInactiveEmptyAndDeletedEntries() throws Exception {
        newItem(owner, newCategory(owner, "Hidden", 1, false), "Secret dish", 1, true);
        newCategory(owner, "Empty", 2, true);
        int starters = newCategory(owner, "Starters", 3, true);
        newItem(owner, starters, "Soup", 1, true);
        int old = newItem(owner, starters, "Old dish", 2, true);
        call(owner, HttpMethod.DELETE, owner.restaurantUrl() + "/menu-items/" + old, null)
                .andExpect(status().isNoContent());

        menu(token).andExpect(jsonPath("$.categories[*].name", contains("Starters")))
                .andExpect(jsonPath("$.categories[0].items[*].name", contains("Soup")));
    }

    @Test
    void soldOutItemsStayVisible() throws Exception {
        newItem(owner, newCategory(owner, "Starters", 1, true), "Soup", 1, false);
        menu(token).andExpect(jsonPath("$.categories[0].items[0].available").value(false));
    }

    @Test
    void aNewRestaurantHasAnEmptyMenu() throws Exception {
        menu(token).andExpect(status().isOk()).andExpect(jsonPath("$.categories").isEmpty());
    }

    @Test
    void neverShowsAnotherRestaurantsItems() throws Exception {
        Account other = newOwner();
        newItem(other, newCategory(other, "Other starters", 1, true), "Other soup", 1, true);
        newItem(owner, newCategory(owner, "Starters", 1, true), "Soup", 1, true);

        menu(token).andExpect(jsonPath("$.categories[*].name", contains("Starters")));
        menu(newToken(other)).andExpect(jsonPath("$.categories[*].name", contains("Other starters")));
    }

    @Test
    void needsAWorkingCode() throws Exception {
        menu("unknown").andExpect(status().isNotFound());
        jdbc.update("UPDATE qr_codes SET status = 'INACTIVE' WHERE token = ?", token);
        menu(token).andExpect(status().isGone()).andExpect(jsonPath("$.code").value("QR_INACTIVE"));
    }

    @Test
    void staysReadableWhileOrderingIsOff() throws Exception {
        newItem(owner, newCategory(owner, "Starters", 1, true), "Soup", 1, true);
        jdbc.update("UPDATE restaurants SET status = 'INACTIVE' WHERE id = ?", owner.restaurantId());
        jdbc.update("UPDATE restaurant_tables SET active = false WHERE restaurant_id = ?", owner.restaurantId());
        menu(token).andExpect(status().isOk()).andExpect(jsonPath("$.categories.length()").value(1));
    }

    // ----- helpers -----

    private ResultActions menu(String qrToken) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/v1/public/qr/" + qrToken + "/menu"));
    }

    private String newToken(Account account) throws Exception {
        int table = JsonPath.read(create(account, "/tables", "{\"tableNumber\":\"T1\",\"active\":true}"), "$.id");
        return JsonPath.read(create(account, "/qr-codes", "{\"tableIds\":[" + table + "]}"), "$[0].token");
    }

    private int newCategory(Account account, String name, int order, boolean active) throws Exception {
        return JsonPath.read(create(account, "/categories",
                "{\"name\":\"%s\",\"displayOrder\":%d,\"active\":%b}".formatted(name, order, active)), "$.id");
    }

    private int newItem(Account account, int category, String name, int order, boolean available) throws Exception {
        return JsonPath.read(create(account, "/menu-items", """
                {"categoryId":%d,"name":"%s","price":120.50,"foodType":"VEG","available":%b,"displayOrder":%d}
                """.formatted(category, name, available, order)), "$.id");
    }

    private String create(Account account, String path, String json) throws Exception {
        return call(account, HttpMethod.POST, account.restaurantUrl() + path, json)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    }
}
