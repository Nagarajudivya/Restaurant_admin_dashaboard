package com.restaurantqr.table.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TableRequest(
        @NotBlank @Size(max = 20) String tableNumber,
        @Min(1) @Max(100) Integer capacity,
        @NotNull Boolean active) {
}
