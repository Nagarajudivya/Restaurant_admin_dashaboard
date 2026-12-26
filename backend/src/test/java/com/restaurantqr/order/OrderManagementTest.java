package com.restaurantqr.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

class OrderManagementTest extends OrderingTest {

    private Account owner;
    private String ordersUrl;
    private String token;
    private int soup;
    private String publicId;
    private int id;

    @BeforeEach
    void setUp() throws Exception {
        owner = newOwner();
        ordersUrl = owner.restaurantUrl() + "/orders";
        openAroundTheClock(owner);
        token = newToken(owner);
        soup = newItem(owner, JsonPath.read(create(owner, "/categories",
                "{\"name\":\"Starters\",\"displayOrder\":1,\"active\":true}"), "$.id"), "Soup", "90.50");
        id = newOrder();
    }

    @Test
    void staffTakeAnOrderThroughItsWholeLife() throws Exception {
        Account staff = newStaff(owner);
        int version = 0;
        for (String next : List.of("ACCEPTED", "PREPARING", "READY", "SERVED", "COMPLETED")) {
            change(staff, next, null, version++).andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(next))
                    .andExpect(jsonPath("$.version").value(version));
        }
        get(owner, ordersUrl + "/" + id).andExpect(status().isOk())
                .andExpect(jsonPath("$.order.items[0].name").value("Soup"))
                .andExpect(jsonPath("$.history[*].to",
                        contains("NEW", "ACCEPTED", "PREPARING", "READY", "SERVED", "COMPLETED")))
                .andExpect(jsonPath("$.history[0].changedBy").isEmpty())
                .andExpect(jsonPath("$.history[1].from").value("NEW"))
                .andExpect(jsonPath("$.history[1].changedBy").value("Test Staff"));
        change(owner, "CANCELLED", "Too late", version).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_CHANGE"));
    }

    @Test
    void stepsCannotBeSkipped() throws Exception {
        change(owner, "READY", null, 0).andExpect(status().isConflict());
        change(owner, "NEW", null, 0).andExpect(status().isConflict());
        change(owner, "NONSENSE", null, 0).andExpect(status().isBadRequest());
    }

    @Test
    void rejectingNeedsAReasonThatTheCustomerCanRead() throws Exception {
        change(owner, "REJECTED", " ", 0).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("reason"));
        change(owner, "REJECTED", "No soup today", 0).andExpect(status().isOk());
        String body = track().andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.history[1].reason").value("No soup today"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("Test Owner");
    }

    @Test
    void anOutdatedScreenCannotChangeAnOrder() throws Exception {
        change(owner, "ACCEPTED", null, 0).andExpect(status().isOk());
        change(owner, "CANCELLED", "Old screen", 0).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_CHANGED"));
    }

    @Test
    void onlyOneOfSeveralSimultaneousChangesSucceeds() throws Exception {
        List<MockHttpServletResponse> responses = together(6, () -> change(owner, "ACCEPTED", null, 0));
        assertThat(responses).extracting(MockHttpServletResponse::getStatus)
                .containsExactlyInAnyOrder(200, 409, 409, 409, 409, 409);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM order_status_history WHERE order_id = ?",
                Integer.class, id)).isEqualTo(2);
    }

    @Test
    void theCustomerCanCancelOnlyBeforeAcceptance() throws Exception {
        cancel().andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        cancel().andExpect(status().isConflict());

        id = newOrder();
        change(owner, "ACCEPTED", null, 0);
        cancel().andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CANNOT_CANCEL"));
        track().andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void listsNewestFirstWithFilters() throws Exception {
        int first = id;
        int second = newOrder();
        change(owner, "ACCEPTED", null, 0);
        int third = newOrder();
        jdbc.update("UPDATE orders SET business_date = '2026-01-15' WHERE id = ?", third);

        get(owner, ordersUrl).andExpect(jsonPath("$.content[*].id", contains(third, second, first)))
                .andExpect(jsonPath("$.content[0].items[0].quantity").value(1));
        get(owner, ordersUrl + "?status=ACCEPTED&status=READY")
                .andExpect(jsonPath("$.content[*].id", contains(second)));
        get(owner, ordersUrl + "?from=2026-01-15&to=2026-01-15")
                .andExpect(jsonPath("$.content[*].id", contains(third)));
        get(owner, ordersUrl + "?size=2&page=1").andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void otherRestaurantsCannotSeeOrChangeAnOrder() throws Exception {
        Account other = newOwner();
        for (String url : List.of(ordersUrl, other.restaurantUrl() + "/orders")) {
            get(other, url + "/" + id).andExpect(status().isNotFound());
            call(other, HttpMethod.PATCH, url + "/" + id + "/status", "{\"status\":\"ACCEPTED\",\"version\":0}")
                    .andExpect(status().isNotFound());
        }
        get(other, other.restaurantUrl() + "/orders").andExpect(jsonPath("$.content").isEmpty());
        track().andExpect(jsonPath("$.status").value("NEW"));
    }

    // ----- helpers -----

    private int newOrder() throws Exception {
        String body = place(UUID.randomUUID(), json(token, soup, 1, "90.50")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        publicId = JsonPath.read(body, "$.publicId");
        id = jdbc.queryForObject("SELECT id FROM orders WHERE public_id = ?::uuid", Integer.class, publicId);
        return id;
    }

    private ResultActions change(Account account, String status, String reason, int version) throws Exception {
        return call(account, HttpMethod.PATCH, ordersUrl + "/" + id + "/status",
                "{\"status\":\"%s\",\"reason\":%s,\"version\":%d}"
                        .formatted(status, reason == null ? "null" : "\"" + reason + "\"", version));
    }

    private ResultActions track() throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get(URL + "/" + publicId));
    }

    private ResultActions cancel() throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post(URL + "/" + publicId + "/cancel"));
    }
}
