package com.restaurantqr.menu.dto;

import com.restaurantqr.common.storage.FileUrl;
import com.restaurantqr.menu.entity.FoodType;
import com.restaurantqr.menu.entity.MenuItem;
import java.math.BigDecimal;

public record MenuItemResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String name,
        String description,
        BigDecimal price,
        FoodType foodType,
        String imageUrl,
        boolean available,
        int displayOrder) {

    public static MenuItemResponse from(MenuItem i) {
        return new MenuItemResponse(i.getId(), i.getCategory().getId(), i.getCategory().getName(), i.getName(),
                i.getDescription(), i.getPrice(), i.getFoodType(), FileUrl.of(i.getImagePath()),
                i.isAvailable(), i.getDisplayOrder());
    }
}
