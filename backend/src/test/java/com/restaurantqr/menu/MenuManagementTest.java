package com.restaurantqr.menu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.restaurantqr.ApiIntegrationTest;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

class MenuManagementTest extends ApiIntegrationTest {

    private Account owner;
    private String categoriesUrl;
    private String itemsUrl;

    @BeforeEach
    void setUp() throws Exception {
        owner = newOwner();
        categoriesUrl = owner.restaurantUrl() + "/categories";
        itemsUrl = owner.restaurantUrl() + "/menu-items";
    }

    // ----- categories -----

    @Test
    void listsCategoriesInDisplayOrderWithItemCounts() throws Exception {
        newCategory("Desserts", 2);
        int starters = newCategory("Starters", 1);
        newItem(starters, "Soup", "90");
        deleteItem(newItem(starters, "Old soup", "80"));

        get(owner, categoriesUrl)
                .andExpect(jsonPath("$[*].name", contains("Starters", "Desserts")))
                .andExpect(jsonPath("$[*].itemCount", contains(1, 0)));
    }

    @Test
    void categoryNamesAreUniqueUntilDeleted() throws Exception {
        int id = newCategory("Starters", 1);
        saveCategory(HttpMethod.POST, "", " starters ", 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_CATEGORY"));
        saveCategory(HttpMethod.PUT, "/" + id, "STARTERS", 5).andExpect(status().isOk());

        call(owner, HttpMethod.DELETE, categoriesUrl + "/" + id, null).andExpect(status().isNoContent());
        saveCategory(HttpMethod.POST, "", "Starters", 1).andExpect(status().isCreated());
    }

    @Test
    void categoryWithItemsCannotBeDeleted() throws Exception {
        int category = newCategory("Starters", 1);
        int item = newItem(category, "Soup", "90");
        String url = categoriesUrl + "/" + category;
        call(owner, HttpMethod.DELETE, url, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_NOT_EMPTY"));

        deleteItem(item);
        call(owner, HttpMethod.DELETE, url, null).andExpect(status().isNoContent());
        saveItem(HttpMethod.POST, "", category, "Late soup", "90").andExpect(status().isNotFound());
    }

    // ----- items -----

    @Test
    void createsAndUpdatesAnItem() throws Exception {
        int starters = newCategory("Starters", 1);
        int mains = newCategory("Mains", 2);
        int id = newItem(starters, "Paneer Tikka", "240");
        get(owner, itemsUrl + "/" + id)
                .andExpect(jsonPath("$.categoryName").value("Starters"))
                .andExpect(content().string(containsString("\"price\":240.00")));

        saveItem(HttpMethod.PUT, "/" + id, mains, "Paneer Tikka Large", "310.50").andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryName").value("Mains"))
                .andExpect(jsonPath("$.price").value(310.5));
        call(owner, HttpMethod.PATCH, itemsUrl + "/" + id + "/availability", "{\"available\":false}")
                .andExpect(jsonPath("$.available").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "10.999", "100000", "null", "\"abc\""})
    void rejectsInvalidPrices(String price) throws Exception {
        int category = newCategory("Starters", 1);
        saveItem(HttpMethod.POST, "", category, "Soup", price).andExpect(status().isBadRequest());
    }

    @Test
    void filtersSearchesAndPages() throws Exception {
        int starters = newCategory("Starters", 1);
        int mains = newCategory("Mains", 2);
        newItem(mains, "Veg Soup Bowl", "150");
        newItem(starters, "Tomato Soup", "90");
        newItem(starters, "100% Mango", "80");

        get(owner, itemsUrl).andExpect(jsonPath("$.totalElements").value(3));
        get(owner, itemsUrl + "?search=SOUP")
                .andExpect(jsonPath("$.content[*].name", contains("Tomato Soup", "Veg Soup Bowl")));
        get(owner, itemsUrl + "?search=soup&categoryId=" + mains).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(MockMvcRequestBuilders.get(itemsUrl).param("search", "0%")
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(jsonPath("$.content[*].name", contains("100% Mango")));
        get(owner, itemsUrl + "?size=2&page=1")
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void deletingAnItemHidesItButKeepsTheRowAndRemovesThePhoto() throws Exception {
        int id = newItem(newCategory("Starters", 1), "Soup", "90");
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB), "png", png);
        String body = mvc.perform(multipart(HttpMethod.PUT, itemsUrl + "/" + id + "/image")
                        .file("file", png.toByteArray()).header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String imageUrl = JsonPath.read(body, "$.imageUrl");
        mvc.perform(MockMvcRequestBuilders.get(imageUrl)).andExpect(status().isOk());

        deleteItem(id);
        get(owner, itemsUrl + "/" + id).andExpect(status().isNotFound());
        get(owner, itemsUrl).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(MockMvcRequestBuilders.get(imageUrl)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM menu_items WHERE id = ?", Integer.class, id)).isEqualTo(1);
    }

    // ----- isolation: the caller owns the restaurant in the URL, but not the IDs -----

    @Test
    void anotherRestaurantsMenuCannotBeReachedThroughOwnUrl() throws Exception {
        int category = newCategory("Starters", 1);
        int item = newItem(category, "Soup", "90");

        owner = newOwner();
        categoriesUrl = owner.restaurantUrl() + "/categories";
        itemsUrl = owner.restaurantUrl() + "/menu-items";
        int ownCategory = newCategory("Mains", 1);

        saveCategory(HttpMethod.PUT, "/" + category, "Stolen", 1).andExpect(status().isNotFound());
        call(owner, HttpMethod.DELETE, categoriesUrl + "/" + category, null).andExpect(status().isNotFound());
        saveItem(HttpMethod.POST, "", category, "Intruder", "1").andExpect(status().isNotFound());
        get(owner, itemsUrl + "/" + item).andExpect(status().isNotFound());
        saveItem(HttpMethod.PUT, "/" + item, ownCategory, "Stolen", "1").andExpect(status().isNotFound());
        call(owner, HttpMethod.PATCH, itemsUrl + "/" + item + "/availability", "{\"available\":false}")
                .andExpect(status().isNotFound());
        call(owner, HttpMethod.DELETE, itemsUrl + "/" + item, null).andExpect(status().isNotFound());
        get(owner, itemsUrl + "?categoryId=" + category).andExpect(jsonPath("$.totalElements").value(0));
    }

    // ----- helpers -----

    private int newCategory(String name, int order) throws Exception {
        return idOf(saveCategory(HttpMethod.POST, "", name, order).andExpect(status().isCreated()));
    }

    private ResultActions saveCategory(HttpMethod method, String path, String name, int order) throws Exception {
        return call(owner, method, categoriesUrl + path,
                "{\"name\":\"%s\",\"displayOrder\":%d,\"active\":true}".formatted(name, order));
    }

    private int newItem(int categoryId, String name, String price) throws Exception {
        return idOf(saveItem(HttpMethod.POST, "", categoryId, name, price).andExpect(status().isCreated()));
    }

    private ResultActions saveItem(HttpMethod method, String path, int categoryId, String name, String price)
            throws Exception {
        return call(owner, method, itemsUrl + path, """
                {"categoryId":%d,"name":"%s","price":%s,"foodType":"VEG","available":true,"displayOrder":0}
                """.formatted(categoryId, name, price));
    }

    private void deleteItem(int id) throws Exception {
        call(owner, HttpMethod.DELETE, itemsUrl + "/" + id, null).andExpect(status().isNoContent());
    }

    private static int idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
