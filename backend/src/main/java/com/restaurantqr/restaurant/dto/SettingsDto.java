package com.restaurantqr.restaurant.dto;

import com.restaurantqr.restaurant.entity.RestaurantSettings;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** Used for both the request and the response, because every field is editable. */
public record SettingsDto(
        @NotNull String currency,
        @NotNull String timezone,
        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal taxPercent,
        @NotNull Boolean acceptingOrders) {

    public static SettingsDto from(RestaurantSettings s) {
        return new SettingsDto(s.getCurrency(), s.getTimezone(), s.getTaxPercent(), s.isAcceptingOrders());
    }
}
