package com.restaurantqr.table;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.restaurantqr.ApiIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

class TableManagementTest extends ApiIntegrationTest {

    @Test
    void createsUpdatesAndDeactivatesATable() throws Exception {
        Account owner = newOwner();
        int id = newTable(owner, " T1 ");
        save(owner, HttpMethod.PUT, "/" + id, "Patio 1", "null", false).andExpect(status().isOk());
        get(owner, owner.restaurantUrl() + "/tables")
                .andExpect(jsonPath("$[*].tableNumber", contains("Patio 1")))
                .andExpect(jsonPath("$[0].capacity").isEmpty())
                .andExpect(jsonPath("$[0].active").value(false));
    }

    @Test
    void tableNumbersAreUniqueWithinARestaurant() throws Exception {
        Account owner = newOwner();
        int id = newTable(owner, "T1");
        int other = newTable(owner, "T2");
        save(owner, HttpMethod.POST, "", "t1", "4", true).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_TABLE"));
        save(owner, HttpMethod.PUT, "/" + other, "T1", "4", true).andExpect(status().isConflict());
        save(owner, HttpMethod.PUT, "/" + id, "t1", "4", true).andExpect(status().isOk());
        newTable(newOwner(), "T1");
    }

    @ParameterizedTest
    @CsvSource({"'', 4", "T1, 0", "T1, 101", "a-name-longer-than-20-characters, 4"})
    void rejectsInvalidInput(String number, String capacity) throws Exception {
        save(newOwner(), HttpMethod.POST, "", number, capacity, true).andExpect(status().isBadRequest());
    }

    @Test
    void onlyTablesWithoutOrdersCanBeDeleted() throws Exception {
        Account owner = newOwner();
        int unused = newTable(owner, "T1");
        int used = newTable(owner, "T2");
        jdbc.update("""
                INSERT INTO orders (restaurant_id, table_id, business_date, order_number, idempotency_key,
                                    currency, subtotal, tax_percent, tax_amount, total_amount)
                VALUES (?, ?, current_date, 1, ?, 'INR', 0, 0, 0, 0)""",
                owner.restaurantId(), used, UUID.randomUUID());

        delete(owner, unused).andExpect(status().isNoContent());
        delete(owner, used).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TABLE_IN_USE"));
        get(owner, owner.restaurantUrl() + "/tables").andExpect(jsonPath("$[*].tableNumber", contains("T2")));
    }

    @Test
    void anotherRestaurantsTableCannotBeReachedThroughOwnUrl() throws Exception {
        int table = newTable(newOwner(), "T1");
        Account intruder = newOwner();
        save(intruder, HttpMethod.PUT, "/" + table, "Stolen", "4", true).andExpect(status().isNotFound());
        delete(intruder, table).andExpect(status().isNotFound());
    }

    private int newTable(Account owner, String number) throws Exception {
        return JsonPath.read(save(owner, HttpMethod.POST, "", number, "4", true).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions save(Account owner, HttpMethod method, String path, String number, String capacity,
                               boolean active) throws Exception {
        return call(owner, method, owner.restaurantUrl() + "/tables" + path,
                "{\"tableNumber\":\"%s\",\"capacity\":%s,\"active\":%s}".formatted(number, capacity, active));
    }

    private ResultActions delete(Account owner, int id) throws Exception {
        return call(owner, HttpMethod.DELETE, owner.restaurantUrl() + "/tables/" + id, null);
    }
}
