package com.restaurantqr.platform;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.restaurantqr.ApiIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;

class PlatformAdminTest extends ApiIntegrationTest {

    @ParameterizedTest
    @ValueSource(strings = {"/restaurants", "/users", "/statistics"})
    void ownersAreKeptOut(String path) throws Exception {
        get(newOwner(), "/api/v1/admin" + path).andExpect(status().isForbidden());
        get(admin(), "/api/v1/admin" + path).andExpect(status().isOk());
    }

    @Test
    void searchesAndDeactivatesARestaurant() throws Exception {
        Account owner = newOwner();
        String name = "100% " + UUID.randomUUID();
        call(owner, HttpMethod.PUT, owner.restaurantUrl(), "{\"name\":\"%s\"}".formatted(name));

        call(admin(), HttpMethod.PATCH, "/api/v1/admin/restaurants/" + owner.restaurantId() + "/status",
                "{\"status\":\"INACTIVE\"}").andExpect(jsonPath("$.status").value("INACTIVE"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/admin/restaurants")
                        .param("search", name).param("status", "INACTIVE")
                        .header("Authorization", "Bearer " + admin().token()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].ownerEmail").value(owner.email()))
                .andExpect(jsonPath("$.content[0].ordersLast30Days").value(0));
        get(owner, owner.restaurantUrl()).andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    void deactivatedUserIsLockedOut() throws Exception {
        Account owner = newOwner();
        call(admin(), HttpMethod.PATCH, "/api/v1/admin/users/" + owner.userId() + "/status", "{\"active\":false}")
                .andExpect(status().isOk());
        get(owner, owner.restaurantUrl()).andExpect(status().isUnauthorized());
        tryLogin(owner.email(), PASSWORD).andExpect(status().isUnauthorized());
        get(admin(), "/api/v1/admin/users?search=" + owner.email())
                .andExpect(jsonPath("$.content[0].active").value(false));
    }

    @Test
    void adminCannotLockThemselvesOut() throws Exception {
        Account admin = admin();
        call(admin, HttpMethod.PATCH, "/api/v1/admin/users/" + admin.userId() + "/status", "{\"active\":false}")
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsInvalidPaging() throws Exception {
        get(admin(), "/api/v1/admin/users?size=1000").andExpect(status().isBadRequest());
        get(admin(), "/api/v1/admin/users?page=-1").andExpect(status().isBadRequest());
        get(admin(), "/api/v1/admin/restaurants?status=NOPE").andExpect(status().isBadRequest());
    }
}
