package com.restaurantqr.menu.dto;

import com.restaurantqr.menu.entity.FoodType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record MenuItemRequest(
        @NotNull Long categoryId,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @NotNull @DecimalMin("0")
        @Digits(integer = 5, fraction = 2, message = "must be at most 99999.99, with up to two decimals")
        BigDecimal price,
        @NotNull FoodType foodType,
        @NotNull Boolean available,
        @NotNull @Min(0) @Max(10_000) Integer displayOrder) {
}
