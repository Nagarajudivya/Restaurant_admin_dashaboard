package com.restaurantqr;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Helpers for tests that call the real API as different users. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
public abstract class ApiIntegrationTest {

    protected static final String PASSWORD = "correct-horse-battery";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected JdbcTemplate jdbc;

    public record Account(String email, String token, int userId, int restaurantId) {
        public String restaurantUrl() {
            return "/api/v1/restaurants/" + restaurantId;
        }
    }

    protected Account newOwner() throws Exception {
        String email = newEmail();
        String body = authCall("register", """
                {"fullName":"Test Owner","email":"%s","password":"%s","restaurantName":"Green Leaf"}
                """.formatted(email, PASSWORD)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Account(email, JsonPath.read(body, "$.accessToken"), JsonPath.read(body, "$.user.id"),
                JsonPath.read(body, "$.user.memberships[0].restaurantId"));
    }

    /** A staff member who has already replaced the temporary password. */
    protected Account newStaff(Account owner) throws Exception {
        String email = newEmail();
        call(owner, HttpMethod.POST, owner.restaurantUrl() + "/staff", """
                {"fullName":"Test Staff","email":"%s","temporaryPassword":"%s"}""".formatted(email, PASSWORD))
                .andExpect(status().isCreated());
        jdbc.update("UPDATE users SET must_change_password = false WHERE email = ?", email);
        Integer userId = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Integer.class, email);
        return new Account(email, login(email, PASSWORD), userId, owner.restaurantId());
    }

    protected Account admin() throws Exception {
        String email = "admin@test.local";
        Integer id = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Integer.class, email);
        return new Account(email, login(email, "admin-test-password"), id, 0);
    }

    protected String login(String email, String password) throws Exception {
        return JsonPath.read(tryLogin(email, password).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
    }

    protected ResultActions tryLogin(String email, String password) throws Exception {
        return authCall("login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
    }

    protected ResultActions call(Account account, HttpMethod method, String url, String json) throws Exception {
        var request = request(method, url).header("Authorization", "Bearer " + account.token());
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    protected ResultActions get(Account account, String url) throws Exception {
        return call(account, HttpMethod.GET, url, null);
    }

    protected static String newEmail() {
        return "user-" + UUID.randomUUID() + "@test.local";
    }

    private ResultActions authCall(String action, String json) throws Exception {
        return mvc.perform(post("/api/v1/auth/" + action).contentType(MediaType.APPLICATION_JSON).content(json)
                .with(request -> {
                    request.setRemoteAddr("test-" + UUID.randomUUID()); // avoids the rate limit
                    return request;
                }));
    }
}
