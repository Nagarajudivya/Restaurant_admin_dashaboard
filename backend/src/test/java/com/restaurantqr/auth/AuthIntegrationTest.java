package com.restaurantqr.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.restaurantqr.PostgresTestConfig;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** Real HTTP layer, security filters and PostgreSQL. Each test registers its own users. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class AuthIntegrationTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private JwtEncoder jwtEncoder;

    private record Account(String email, String accessToken, Cookie refresh, int userId, int restaurantId) {
    }

    // ----- registration -----

    @Test
    void registrationCreatesOwnerRestaurantAndSettings() throws Exception {
        String email = newEmail();
        register(email, PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresInSeconds").value(900))
                .andExpect(jsonPath("$.user.memberships[0].role").value("OWNER"))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().secure("refresh_token", true))
                .andExpect(cookie().path("refresh_token", "/api/v1/auth"))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")));

        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM users u
                JOIN restaurant_users ru ON ru.user_id = u.id
                JOIN restaurant_settings s ON s.restaurant_id = ru.restaurant_id
                WHERE u.email = ? AND u.password_hash LIKE '$2%'""", Integer.class, email)).isEqualTo(1);
    }

    @Test
    void emailIsUniqueRegardlessOfCase() throws Exception {
        String email = newEmail();
        register(email, PASSWORD).andExpect(status().isCreated());
        register(email.toUpperCase(), PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_IN_USE"));
    }

    @Test
    void registrationRejectsBadInput() throws Exception {
        register("not-an-email", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
        register(newEmail(), "x".repeat(73)).andExpect(status().isBadRequest());
    }

    // ----- login -----

    @Test
    void loginAcceptsCorrectPasswordOnly() throws Exception {
        Account account = newAccount();
        login(account.email(), PASSWORD).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("refresh"))));

        String wrongPassword = login(account.email(), "wrong-password").andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = login(newEmail(), PASSWORD).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String message = JsonPath.read(wrongPassword, "$.message");
        assertThat(message).isEqualTo(JsonPath.<String>read(unknownEmail, "$.message"));
    }

    @Test
    void disabledUserLosesAccessImmediately() throws Exception {
        Account account = newAccount();
        jdbc.update("UPDATE users SET active = false WHERE id = ?", account.userId());

        me(account.accessToken()).andExpect(status().isUnauthorized());
        refresh(account.refresh()).andExpect(status().isUnauthorized());
        login(account.email(), PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void repeatedAttemptsFromOneAddressAreLimited() throws Exception {
        String address = randomAddress();
        ResultActions last = loginFrom(address, "nobody@test.local", "wrong-password");
        // Up to 21 attempts, because the count restarts if the clock enters a new minute meanwhile.
        // AuthRateLimitFilterTest checks the exact limit.
        for (int i = 0; i < 20 && last.andReturn().getResponse().getStatus() == 401; i++) {
            last = loginFrom(address, "nobody@test.local", "wrong-password");
        }
        last
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }

    // ----- access tokens -----

    @Test
    void protectedEndpointNeedsAValidToken() throws Exception {
        mvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.requestId").isNotEmpty());
        String valid = newAccount().accessToken();
        me(valid).andExpect(status().isOk());
        String tampered = valid.substring(0, valid.lastIndexOf('.') + 1) + "A".repeat(43);
        me(tampered).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        Account account = newAccount();
        var now = java.time.Instant.now();
        var claims = JwtClaimsSet.builder().subject(String.valueOf(account.userId()))
                .issuedAt(now.minusSeconds(3600)).expiresAt(now.minusSeconds(1800)).build();
        String expired = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        me(expired).andExpect(status().isUnauthorized());
    }

    // ----- refresh tokens -----

    @Test
    void refreshReplacesTheToken() throws Exception {
        Account account = newAccount();
        MvcResult result = refresh(account.refresh()).andExpect(status().isOk()).andReturn();
        Cookie next = result.getResponse().getCookie("refresh_token");

        assertThat(next.getValue()).isNotEqualTo(account.refresh().getValue());
        refresh(next).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    void twoTabsRefreshingTogetherBothStayLoggedIn() throws Exception {
        Account account = newAccount();
        refresh(account.refresh()).andExpect(status().isOk());
        refresh(account.refresh()).andExpect(status().isOk());
    }

    @Test
    void reusingAnOldTokenEndsTheWholeSession() throws Exception {
        Account account = newAccount();
        Cookie next = refresh(account.refresh()).andReturn().getResponse().getCookie("refresh_token");
        jdbc.update("UPDATE refresh_tokens SET revoked_at = revoked_at - interval '1 minute' "
                + "WHERE user_id = ? AND revoked_at IS NOT NULL", account.userId());

        refresh(account.refresh()).andExpect(status().isUnauthorized());
        refresh(next).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        Account account = newAccount();
        mvc.perform(post("/api/v1/auth/logout").cookie(account.refresh()))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("refresh_token", 0));
        refresh(account.refresh()).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshFromAnotherWebsiteIsRejected() throws Exception {
        Account account = newAccount();
        mvc.perform(post("/api/v1/auth/refresh").cookie(account.refresh()).header("Origin", "https://evil.example"))
                .andExpect(status().isForbidden());
    }

    @Test
    void changingPasswordEndsAllSessions() throws Exception {
        Account account = newAccount();
        changePassword(account, "wrong-password").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_PASSWORD"));
        changePassword(account, PASSWORD).andExpect(status().isNoContent());

        refresh(account.refresh()).andExpect(status().isUnauthorized());
        login(account.email(), PASSWORD).andExpect(status().isUnauthorized());
        login(account.email(), "a-brand-new-password").andExpect(status().isOk());
    }

    // ----- restaurant isolation -----

    @Test
    void ownerCannotSeeAnotherRestaurant() throws Exception {
        Account first = newAccount();
        Account second = newAccount();

        restaurant(first, first.restaurantId()).andExpect(status().isOk());
        String forbidden = restaurant(first, second.restaurantId()).andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        String missing = restaurant(first, 999_999).andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<String>read(forbidden, "$.message")).isEqualTo(JsonPath.read(missing, "$.message"));
    }

    @Test
    void removedMemberLosesAccessImmediately() throws Exception {
        Account account = newAccount();
        jdbc.update("UPDATE restaurant_users SET active = false WHERE user_id = ?", account.userId());
        restaurant(account, account.restaurantId()).andExpect(status().isNotFound());
    }

    // ----- platform administrator -----

    @Test
    void onlySuperAdminPassesTheAdminGate() throws Exception {
        String body = login("admin@test.local", "admin-test-password").andExpect(status().isOk())
                .andExpect(jsonPath("$.user.platformRole").value("SUPER_ADMIN"))
                .andReturn().getResponse().getContentAsString();
        // The admin API arrives in Phase 7, so passing the gate currently means 404 instead of 403.
        mvc.perform(get("/api/v1/admin/none").header("Authorization", "Bearer " + JsonPath.read(body, "$.accessToken")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/admin/none").header("Authorization", "Bearer " + newAccount().accessToken()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    // ----- helpers -----

    private Account newAccount() throws Exception {
        String email = newEmail();
        var response = register(email, PASSWORD).andExpect(status().isCreated()).andReturn().getResponse();
        String body = response.getContentAsString();
        return new Account(email, JsonPath.read(body, "$.accessToken"), response.getCookie("refresh_token"),
                JsonPath.read(body, "$.user.id"), JsonPath.read(body, "$.user.memberships[0].restaurantId"));
    }

    private ResultActions register(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/register").with(from(randomAddress()))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName":"Test Owner","email":"%s","password":"%s","restaurantName":"Green Leaf"}
                        """.formatted(email, password)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return loginFrom(randomAddress(), email, password);
    }

    private ResultActions loginFrom(String address, String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").with(from(address))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }

    private ResultActions refresh(Cookie cookie) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").cookie(cookie));
    }

    private ResultActions me(String token) throws Exception {
        return mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token));
    }

    private ResultActions changePassword(Account account, String currentPassword) throws Exception {
        return mvc.perform(post("/api/v1/auth/change-password")
                .header("Authorization", "Bearer " + account.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"%s\",\"newPassword\":\"a-brand-new-password\"}"
                        .formatted(currentPassword)));
    }

    private ResultActions restaurant(Account account, int restaurantId) throws Exception {
        return mvc.perform(get("/api/v1/restaurants/" + restaurantId)
                .header("Authorization", "Bearer " + account.accessToken()));
    }

    private static String newEmail() {
        return "user-" + UUID.randomUUID() + "@test.local";
    }

    /** A different address per call keeps the rate limit out of unrelated tests. */
    private static String randomAddress() {
        return "test-" + UUID.randomUUID();
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }
}
