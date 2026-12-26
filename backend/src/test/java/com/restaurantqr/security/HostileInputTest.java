package com.restaurantqr.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.restaurantqr.ApiIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** Input that no real screen sends must be refused calmly: no 500, and no unlimited memory use. */
class HostileInputTest extends ApiIntegrationTest {

    @Test
    void hugeRequestIsRefusedBeforeItIsReadCompletely() throws Exception {
        String lines = "{\"menuItemId\":1,\"quantity\":1},".repeat(60_000);
        mvc.perform(post("/api/v1/public/orders").header("Idempotency-Key", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[" + lines))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Failed to read request"));
    }

    @Test
    void textThatTheDatabaseCannotStoreIsABadRequest() throws Exception {
        Account owner = newOwner();
        call(owner, HttpMethod.POST, owner.restaurantUrl() + "/categories",
                "{\"name\":\"a\\u0000b\",\"displayOrder\":0,\"active\":true}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_VALUE"));
    }

    @Test
    void impossiblePageNumberIsABadRequest() throws Exception {
        Account owner = newOwner();
        for (String list : new String[] {"/orders", "/menu-items"}) {
            get(owner, owner.restaurantUrl() + list + "?page=2147483647&size=100").andExpect(status().isBadRequest());
        }
    }
}
