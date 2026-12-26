package com.restaurantqr.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.restaurantqr.ApiIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

@ActiveProfiles("demo")
@TestPropertySource(properties = "app.demo.password=" + DemoDataTest.DEMO_PASSWORD)
class DemoDataTest extends ApiIntegrationTest {

    static final String DEMO_PASSWORD = "demo-test-password";

    @Autowired
    private DemoData demo;

    private Account account(String email) throws Exception {
        String body = tryLogin(email, DEMO_PASSWORD).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new Account(email, JsonPath.read(body, "$.accessToken"), JsonPath.read(body, "$.user.id"),
                JsonPath.read(body, "$.user.memberships[0].restaurantId"));
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    @Test
    void showsAWorkingRestaurantAndCanBeRemovedWithoutTouchingOthers() throws Exception {
        Account real = newOwner();
        Account owner = account(DemoData.OWNER);
        String orders = owner.restaurantUrl() + "/orders";
        for (String status : new String[] {"NEW", "ACCEPTED", "PREPARING", "READY", "SERVED", "COMPLETED"}) {
            get(owner, orders + "?status=" + status).andExpect(jsonPath("$.content").isNotEmpty());
        }
        get(account(DemoData.STAFF), orders).andExpect(status().isOk());
        get(account(DemoData.OTHER_OWNER), orders).andExpect(status().isNotFound());
        call(account(DemoData.NEW_STAFF), HttpMethod.GET, orders, null).andExpect(status().isForbidden());
        // The next real order must continue the numbering.
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM order_counters c WHERE last_number <> (SELECT max(order_number) FROM orders o
                 WHERE o.restaurant_id = c.restaurant_id AND o.business_date = c.business_date)
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM order_status_history WHERE created_at > now()",
                Integer.class)).isZero();

        int before = count("orders");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_items WHERE image_path IS NULL", Integer.class)).isZero();
        jdbc.update("UPDATE menu_items SET image_path = NULL");
        demo.run(null); // a second start adds nothing, but renews the photos
        assertThat(count("orders")).isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_items WHERE image_path IS NULL", Integer.class)).isZero();

        Object target = AopTestUtils.getTargetObject(demo);
        ReflectionTestUtils.setField(target, "remove", true);
        demo.run(null);
        assertThat(count("orders")).isZero();
        assertThat(count("restaurants")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE email LIKE '%@demo.example'",
                Integer.class)).isZero();
        get(real, real.restaurantUrl()).andExpect(status().isOk());
        tryLogin(DemoData.OWNER, DEMO_PASSWORD).andExpect(status().isUnauthorized());
    }
}
