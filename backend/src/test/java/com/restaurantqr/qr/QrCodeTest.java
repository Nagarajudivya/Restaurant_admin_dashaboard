package com.restaurantqr.qr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.jayway.jsonpath.JsonPath;
import com.restaurantqr.ApiIntegrationTest;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

class QrCodeTest extends ApiIntegrationTest {

    private Account owner;
    private String url;

    @BeforeEach
    void setUp() throws Exception {
        owner = newOwner();
        url = owner.restaurantUrl() + "/qr-codes";
    }

    // ----- creating -----

    @Test
    void createsCodesForSeveralTables() throws Exception {
        String body = generate(newTable("T1"), newTable("T2")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        List<String> tokens = JsonPath.read(body, "$[*].token");
        assertThat(tokens).hasSize(2).doesNotHaveDuplicates().allMatch(token -> token.matches("[\\w-]{22}"));
        String slug = jdbc.queryForObject("SELECT slug FROM restaurants WHERE id = ?", String.class, owner.restaurantId());
        assertThat(JsonPath.<String>read(body, "$[0].url"))
                .isEqualTo("https://menu.test/r/" + slug + "/t/" + tokens.get(0));
        get(owner, owner.restaurantUrl() + "/tables").andExpect(jsonPath("$[0].qrStatus").value("ACTIVE"));
    }

    @Test
    void createsNothingWhenOneTableIsUnsuitable() throws Exception {
        int withCode = newTable("T1");
        int without = newTable("T2");
        generate(withCode).andExpect(status().isCreated());
        generate(without, withCode).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("QR_EXISTS"));
        generate(without, 999_999).andExpect(status().isNotFound());
        get(owner, url).andExpect(jsonPath("$.length()").value(1));
    }

    // ----- images: decoded again, as a phone would -----

    @Test
    void pngContainsTheAddress() throws Exception {
        String code = newCode();
        byte[] png = get(owner, url + "/" + id(code) + "/image?size=300").andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Content-Disposition", containsString("table-Patio-3.png")))
                .andReturn().getResponse().getContentAsByteArray();
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(image.getWidth()).isEqualTo(300);
        assertThat(decode(image)).isEqualTo(JsonPath.read(code, "$.url"));
    }

    @Test
    void svgContainsTheAddress() throws Exception {
        String code = newCode();
        String svg = get(owner, url + "/" + id(code) + "/image?format=svg").andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/svg+xml"))
                .andReturn().getResponse().getContentAsString();
        Matcher box = Pattern.compile("viewBox=\"0 0 (\\d+)").matcher(svg);
        assertThat(box.find()).isTrue();
        int scale = 4;
        int side = Integer.parseInt(box.group(1)) * scale;
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, side, side);
        graphics.setColor(Color.BLACK);
        Matcher bars = Pattern.compile("M(\\d+) (\\d+)h(\\d+)v1h").matcher(svg);
        while (bars.find()) {
            graphics.fillRect(Integer.parseInt(bars.group(1)) * scale, Integer.parseInt(bars.group(2)) * scale,
                    Integer.parseInt(bars.group(3)) * scale, scale);
        }
        assertThat(decode(image)).isEqualTo(JsonPath.read(code, "$.url"));
    }

    @Test
    void rejectsInvalidImageOptions() throws Exception {
        int id = id(newCode());
        get(owner, url + "/" + id + "/image?format=gif").andExpect(status().isBadRequest());
        get(owner, url + "/" + id + "/image?size=100000").andExpect(status().isBadRequest());
    }

    // ----- scanning -----

    @Test
    void scanningIdentifiesRestaurantAndTableWithoutLogin() throws Exception {
        String body = scan(newCode()).andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurant.name").value("Green Leaf"))
                .andExpect(jsonPath("$.table.tableNumber").value("Patio 3"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain(owner.email()).doesNotContain("\"id\"");
        scanToken("unknown").andExpect(status().isNotFound());
    }

    @Test
    void explainsWhyOrderingIsOff() throws Exception {
        String code = newCode();
        scan(code).andExpect(jsonPath("$.canOrder").value(false))
                .andExpect(jsonPath("$.unavailableReason").value("CLOSED"));

        for (int day = 1; day <= 7; day++) { // open around the clock
            jdbc.update("INSERT INTO restaurant_working_hours (restaurant_id, day_of_week, opens_at, closes_at) "
                    + "VALUES (?, ?, '00:00', '12:00'), (?, ?, '12:00', '00:00')",
                    owner.restaurantId(), day, owner.restaurantId(), day);
        }
        scan(code).andExpect(jsonPath("$.canOrder").value(true)).andExpect(jsonPath("$.unavailableReason").isEmpty());

        jdbc.update("UPDATE restaurant_settings SET accepting_orders = false WHERE restaurant_id = ?", owner.restaurantId());
        scan(code).andExpect(jsonPath("$.unavailableReason").value("NOT_ACCEPTING_ORDERS"));
        jdbc.update("UPDATE restaurant_tables SET active = false WHERE restaurant_id = ?", owner.restaurantId());
        scan(code).andExpect(jsonPath("$.unavailableReason").value("TABLE_INACTIVE"));
        jdbc.update("UPDATE restaurants SET status = 'INACTIVE' WHERE id = ?", owner.restaurantId());
        scan(code).andExpect(jsonPath("$.unavailableReason").value("RESTAURANT_INACTIVE"));
    }

    @Test
    void inactiveCodeStopsWorkingAndCanReturn() throws Exception {
        String code = newCode();
        setStatus(code, "INACTIVE").andExpect(status().isOk());
        scan(code).andExpect(status().isGone()).andExpect(jsonPath("$.code").value("QR_INACTIVE"));
        setStatus(code, "ACTIVE").andExpect(status().isOk());
        scan(code).andExpect(status().isOk());
        setStatus(code, "REPLACED").andExpect(status().isBadRequest());
    }

    @Test
    void replacedCodeNeverWorksAgain() throws Exception {
        String old = newCode();
        String fresh = regenerate(old).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        scan(old).andExpect(status().isGone());
        scan(fresh).andExpect(status().isOk()).andExpect(jsonPath("$.table.tableNumber").value("Patio 3"));
        setStatus(old, "ACTIVE").andExpect(status().isConflict());
        regenerate(old).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("QR_REPLACED"));
        get(owner, url).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void expiredCodeStopsWorking() throws Exception {
        String code = newCode();
        jdbc.update("UPDATE qr_codes SET expires_at = now() - interval '1 second' WHERE id = ?", id(code));
        scan(code).andExpect(status().isGone());
        call(owner, HttpMethod.POST, url,
                "{\"tableIds\":[%d],\"expiresAt\":\"2020-01-01T00:00:00Z\"}".formatted(newTable("T9")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deletingATableDeletesItsCodes() throws Exception {
        String code = newCode();
        regenerate(code);
        call(owner, HttpMethod.DELETE, owner.restaurantUrl() + "/tables/" + JsonPath.read(code, "$.tableId"), null)
                .andExpect(status().isNoContent());
        scan(code).andExpect(status().isNotFound());
    }

    @Test
    void anotherRestaurantsCodesCannotBeReachedThroughOwnUrl() throws Exception {
        int table = newTable("T1");
        String code = newCode();
        owner = newOwner();
        url = owner.restaurantUrl() + "/qr-codes";
        generate(table).andExpect(status().isNotFound());
        setStatus(code, "INACTIVE").andExpect(status().isNotFound());
        regenerate(code).andExpect(status().isNotFound());
        get(owner, url + "/" + id(code) + "/image").andExpect(status().isNotFound());
    }

    // ----- helpers -----

    private int newTable(String number) throws Exception {
        return id(call(owner, HttpMethod.POST, owner.restaurantUrl() + "/tables",
                "{\"tableNumber\":\"%s\",\"active\":true}".formatted(number)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    /** Returns the JSON of a new code. */
    private String newCode() throws Exception {
        String list = generate(newTable("Patio 3")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return list.substring(1, list.length() - 1);
    }

    private ResultActions generate(Integer... tableIds) throws Exception {
        return call(owner, HttpMethod.POST, url, "{\"tableIds\":" + List.of(tableIds) + "}");
    }

    private ResultActions setStatus(String code, String status) throws Exception {
        return call(owner, HttpMethod.PATCH, url + "/" + id(code), "{\"status\":\"" + status + "\"}");
    }

    private ResultActions regenerate(String code) throws Exception {
        return call(owner, HttpMethod.POST, url + "/" + id(code) + "/regenerate", null);
    }

    private ResultActions scan(String code) throws Exception {
        return scanToken(JsonPath.read(code, "$.token"));
    }

    private ResultActions scanToken(String token) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/v1/public/qr/" + token));
    }

    private static int id(String json) {
        return JsonPath.read(json, "$.id");
    }

    private static String decode(BufferedImage image) throws Exception {
        int width = image.getWidth();
        int height = image.getHeight();
        int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
        return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(
                new RGBLuminanceSource(width, height, pixels)))).getText();
    }
}
