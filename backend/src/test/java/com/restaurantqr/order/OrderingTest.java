package com.restaurantqr.order;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.restaurantqr.ApiIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Helpers for tests that need an open restaurant and orders. */
public abstract class OrderingTest extends ApiIntegrationTest {

    protected static final String URL = "/api/v1/public/orders";

    protected static String json(String qrToken, int item, int quantity, String expectedTotal) {
        return "{\"qrToken\":\"%s\",\"expectedTotal\":%s,\"items\":[{\"menuItemId\":%d,\"quantity\":%d}]}"
                .formatted(qrToken, expectedTotal, item, quantity);
    }

    protected ResultActions place(UUID key, String json) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post(URL).header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON).content(json)
                .with(request -> {
                    request.setRemoteAddr("test-" + UUID.randomUUID()); // avoids the limit per address
                    return request;
                }));
    }

    /** Starts all calls at the same moment. */
    protected static List<MockHttpServletResponse> together(int count, Callable<ResultActions> call) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(count);
        try {
            List<Future<MockHttpServletResponse>> results = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return call.call().andReturn().getResponse();
                }));
            }
            start.countDown();
            List<MockHttpServletResponse> responses = new ArrayList<>();
            for (Future<MockHttpServletResponse> result : results) {
                responses.add(result.get());
            }
            return responses;
        } finally {
            pool.shutdown();
        }
    }

    protected void openAroundTheClock(Account account) {
        for (int day = 1; day <= 7; day++) {
            jdbc.update("INSERT INTO restaurant_working_hours (restaurant_id, day_of_week, opens_at, closes_at) "
                    + "VALUES (?, ?, '00:00', '12:00'), (?, ?, '12:00', '00:00')",
                    account.restaurantId(), day, account.restaurantId(), day);
        }
    }

    protected String newToken(Account account) throws Exception {
        return newToken(account, "T1");
    }

    protected String newToken(Account account, String tableNumber) throws Exception {
        int table = JsonPath.read(create(account, "/tables",
                "{\"tableNumber\":\"%s\",\"active\":true}".formatted(tableNumber)), "$.id");
        return JsonPath.read(create(account, "/qr-codes", "{\"tableIds\":[" + table + "]}"), "$[0].token");
    }

    protected int newItem(Account account, int category, String name, String price) throws Exception {
        return JsonPath.read(create(account, "/menu-items", """
                {"categoryId":%d,"name":"%s","price":%s,"foodType":"VEG","available":true,"displayOrder":1}
                """.formatted(category, name, price)), "$.id");
    }

    protected String create(Account account, String path, String json) throws Exception {
        return call(account, HttpMethod.POST, account.restaurantUrl() + path, json)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    }
}
