package com.restaurantqr.restaurant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.restaurantqr.ApiIntegrationTest;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

class RestaurantManagementTest extends ApiIntegrationTest {

    @Test
    void updatesProfileButKeepsSlug() throws Exception {
        Account owner = newOwner();
        String slug = JsonPath.read(get(owner, owner.restaurantUrl()).andReturn().getResponse()
                .getContentAsString(), "$.slug");
        call(owner, HttpMethod.PUT, owner.restaurantUrl(),
                "{\"name\":\" New Name \",\"city\":\"Bengaluru\",\"phone\":\"+91 98000 00000\",\"email\":\"\"}")
                .andExpect(status().isOk());
        get(owner, owner.restaurantUrl())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.city").value("Bengaluru"))
                .andExpect(jsonPath("$.email").isEmpty())
                .andExpect(jsonPath("$.slug").value(slug));
    }

    @Test
    void rejectsInvalidProfile() throws Exception {
        Account owner = newOwner();
        call(owner, HttpMethod.PUT, owner.restaurantUrl(), "{\"name\":\"\",\"phone\":\"call me\",\"email\":\"x\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void ownerCanAddASecondRestaurant() throws Exception {
        Account owner = newOwner();
        call(owner, HttpMethod.POST, "/api/v1/restaurants", "{\"name\":\"Second Place\"}")
                .andExpect(status().isCreated());
        get(owner, "/api/v1/restaurants").andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void savesSettings() throws Exception {
        Account owner = newOwner();
        get(owner, owner.restaurantUrl() + "/settings").andExpect(jsonPath("$.currency").value("INR"));
        saveSettings(owner, "INR", "Asia/Kolkata", "5.25").andExpect(status().isOk());
        get(owner, owner.restaurantUrl() + "/settings").andExpect(jsonPath("$.taxPercent").value(5.25));
    }

    @ParameterizedTest
    @CsvSource({"XXQ, UTC, 5, currency", "INR, Mars/Base, 5, timezone", "INR, UTC, 101, taxPercent",
            "INR, UTC, 5.123, taxPercent"})
    void rejectsInvalidSettings(String currency, String timezone, String tax, String field) throws Exception {
        saveSettings(newOwner(), currency, timezone, tax)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field));
    }

    @Test
    void storesOpeningHoursAsWrittenAndReplacesTheWeek() throws Exception {
        Account owner = newOwner();
        saveHours(owner, """
                {"dayOfWeek":1,"opensAt":"18:00","closesAt":"02:00"},{"dayOfWeek":1,"opensAt":"11:00","closesAt":"15:00"}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.hours[0].opensAt").value("11:00"))
                .andExpect(jsonPath("$.hours[1].closesAt").value("02:00"));
        // Read without Hibernate, to prove no timezone shift happened on the way in.
        assertThat(jdbc.queryForList("SELECT opens_at::text FROM restaurant_working_hours "
                + "WHERE restaurant_id = ? ORDER BY 1", String.class, owner.restaurantId()))
                .containsExactly("11:00:00", "18:00:00");

        saveHours(owner, "{\"dayOfWeek\":2,\"opensAt\":\"09:00\",\"closesAt\":\"17:00\"}").andExpect(status().isOk());
        get(owner, owner.restaurantUrl() + "/working-hours").andExpect(jsonPath("$.hours.length()").value(1));
    }

    @Test
    void uploadedLogoIsServedAndReplacesTheOldFile() throws Exception {
        Account owner = newOwner();
        String first = logoUrl(uploadLogo(owner, image("png")).andExpect(status().isOk()));
        mvc.perform(MockMvcRequestBuilders.get(first))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("Cache-Control", containsString("immutable")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        String second = logoUrl(uploadLogo(owner, image("jpg")).andExpect(status().isOk()));
        assertThat(second).isNotEqualTo(first);
        mvc.perform(MockMvcRequestBuilders.get(first)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsFilesThatAreNotJpegOrPng() throws Exception {
        Account owner = newOwner();
        uploadLogo(owner, "<script>alert(1)</script>".getBytes()).andExpect(status().isUnsupportedMediaType());
        uploadLogo(owner, image("gif")).andExpect(status().isUnsupportedMediaType());
        byte[] truncated = java.util.Arrays.copyOf(image("png"), 40);
        uploadLogo(owner, truncated).andExpect(status().isUnsupportedMediaType());
    }

    private ResultActions saveSettings(Account owner, String currency, String timezone, String tax) throws Exception {
        return call(owner, HttpMethod.PUT, owner.restaurantUrl() + "/settings",
                "{\"currency\":\"%s\",\"timezone\":\"%s\",\"taxPercent\":%s,\"acceptingOrders\":false}"
                        .formatted(currency, timezone, tax));
    }

    private ResultActions saveHours(Account owner, String periods) throws Exception {
        return call(owner, HttpMethod.PUT, owner.restaurantUrl() + "/working-hours", "{\"hours\":[" + periods + "]}");
    }

    private ResultActions uploadLogo(Account owner, byte[] file) throws Exception {
        return mvc.perform(multipart(HttpMethod.PUT, owner.restaurantUrl() + "/logo").file("file", file)
                .header("Authorization", "Bearer " + owner.token()));
    }

    private static String logoUrl(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.logoUrl");
    }

    private static byte[] image(String format) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(60, 40, BufferedImage.TYPE_INT_RGB), format, output);
        return output.toByteArray();
    }
}
