package com.restaurantqr.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.restaurantqr.ApiIntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;

/** Every restaurant endpoint belongs in this list. Add a line for each new one. */
class TenantIsolationTest extends ApiIntegrationTest {

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "GET   |                         | MEMBER |",
            "PUT   |                         | OWNER  | {\"name\":\"Hacked\"}",
            "GET   | /settings               | MEMBER |",
            "PUT   | /settings               | OWNER  | {\"currency\":\"INR\",\"timezone\":\"UTC\",\"taxPercent\":0,\"acceptingOrders\":true}",
            "GET   | /working-hours          | MEMBER |",
            "PUT   | /working-hours          | OWNER  | {\"hours\":[]}",
            "GET   | /staff                  | OWNER  |",
            "POST  | /staff                  | OWNER  | {\"fullName\":\"Spy\",\"email\":\"spy@test.local\",\"temporaryPassword\":\"long-password\"}",
            "GET    | /categories            | MEMBER |",
            "POST   | /categories            | OWNER  | {\"name\":\"X\",\"displayOrder\":0,\"active\":true}",
            "PUT    | /categories/1          | OWNER  | {\"name\":\"X\",\"displayOrder\":0,\"active\":true}",
            "DELETE | /categories/1          | OWNER  |",
            "GET    | /menu-items            | MEMBER |",
            "POST   | /menu-items            | OWNER  | {\"categoryId\":1,\"name\":\"X\",\"price\":1,\"foodType\":\"VEG\",\"available\":true,\"displayOrder\":0}",
            "PUT    | /menu-items/1          | OWNER  | {\"categoryId\":1,\"name\":\"X\",\"price\":1,\"foodType\":\"VEG\",\"available\":true,\"displayOrder\":0}",
            "PATCH  | /menu-items/1/availability | OWNER | {\"available\":false}",
            "DELETE | /menu-items/1          | OWNER  |",
            "GET    | /tables                | MEMBER |",
            "POST   | /tables                | OWNER  | {\"tableNumber\":\"T1\",\"capacity\":4,\"active\":true}",
            "PUT    | /tables/1              | OWNER  | {\"tableNumber\":\"T1\",\"capacity\":4,\"active\":true}",
            "DELETE | /tables/1              | OWNER  |",
            "GET    | /qr-codes              | OWNER  |",
            "POST   | /qr-codes              | OWNER  | {\"tableIds\":[1]}",
            "PATCH  | /qr-codes/1            | OWNER  | {\"status\":\"INACTIVE\"}",
            "POST   | /qr-codes/1/regenerate | OWNER  |",
            "GET    | /qr-codes/1/image      | OWNER  |",
            "GET    | /orders                | MEMBER |",
            "GET    | /reports/summary?from=2026-01-01&to=2026-01-31 | OWNER |",
            "GET    | /reports/daily?from=2026-01-01&to=2026-01-31 | OWNER |",
            "GET    | /reports/monthly?year=2026 | OWNER |",
            "GET    | /reports/popular-items?from=2026-01-01&to=2026-01-31 | OWNER |",
            "GET    | /reports/categories?from=2026-01-01&to=2026-01-31 | OWNER |",
            "PATCH | /staff/1                | OWNER  | {\"active\":false}",
            "POST  | /staff/1/reset-password | OWNER  | {\"temporaryPassword\":\"long-password\"}",
    })
    void outsidersGet404AndStaffGet403OnOwnerEndpoints(String method, String path, String access, String json)
            throws Exception {
        Account owner = newOwner();
        Account outsider = newOwner();
        Account staff = newStaff(owner);
        String url = owner.restaurantUrl() + (path == null ? "" : path);
        HttpMethod httpMethod = HttpMethod.valueOf(method);

        call(outsider, httpMethod, url, json).andExpect(status().isNotFound());
        call(staff, httpMethod, url, json)
                .andExpect(access.equals("OWNER") ? status().isForbidden() : status().isOk());
        mvc.perform(request(httpMethod, url)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/logo", "/cover", "/menu-items/1/image"})
    void uploadsFollowTheSameRules(String path) throws Exception {
        Account owner = newOwner();
        for (Account account : new Account[] {newOwner(), newStaff(owner)}) {
            var expected = account.restaurantId() == owner.restaurantId()
                    ? status().isForbidden() : status().isNotFound();
            mvc.perform(multipart(HttpMethod.PUT, owner.restaurantUrl() + path).file("file", new byte[] {1})
                    .header("Authorization", "Bearer " + account.token())).andExpect(expected);
        }
    }

    @Test
    void ownerCannotReachAnotherRestaurantsStaffThroughTheirOwnUrl() throws Exception {
        Account owner = newOwner();
        Account otherStaff = newStaff(newOwner());
        Integer staffId = jdbc.queryForObject(
                "SELECT id FROM restaurant_users WHERE user_id = ?", Integer.class, otherStaff.userId());

        call(owner, HttpMethod.PATCH, owner.restaurantUrl() + "/staff/" + staffId, "{\"active\":false}")
                .andExpect(status().isNotFound());
        call(owner, HttpMethod.POST, owner.restaurantUrl() + "/staff/" + staffId + "/reset-password",
                "{\"temporaryPassword\":\"long-password\"}").andExpect(status().isNotFound());
    }
}
