package com.restaurantqr.publicmenu.dto;

import com.restaurantqr.common.storage.FileUrl;
import com.restaurantqr.menu.entity.FoodType;
import com.restaurantqr.menu.entity.MenuItem;
import java.math.BigDecimal;
import java.util.List;

/** The whole menu in one response. Searching and filtering then happen on the phone. */
public record PublicMenu(List<CategorySection> categories) {

    public record CategorySection(Long id, String name, List<Item> items) {
    }

    /** An item that is not available is still listed, so customers can see that it is sold out. */
    public record Item(Long id, String name, String description, BigDecimal price, FoodType foodType,
                       String imageUrl, boolean available) {

        public static Item from(MenuItem item) {
            return new Item(item.getId(), item.getName(), item.getDescription(), item.getPrice(),
                    item.getFoodType(), FileUrl.of(item.getImagePath()), item.isAvailable());
        }
    }
}
