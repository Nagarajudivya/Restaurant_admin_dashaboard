package com.restaurantqr.restaurant.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RestaurantRequest(
        @NotBlank @Size(min = 2, max = 150) String name,
        @Size(max = 1000) String description,
        @Pattern(regexp = "[+0-9 ()-]{7,20}|", message = "must be a valid phone number") String phone,
        @Email @Size(max = 255) String email,
        @Size(max = 255) String addressLine,
        @Size(max = 100) String city,
        @Size(max = 100) String state,
        @Size(max = 12) String postalCode) {
}
