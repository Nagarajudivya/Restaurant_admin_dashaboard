package com.restaurantqr.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/**
 * There are no prices here. expectedTotal is what the customer saw; it is only compared with the
 * total calculated by the server.
 */
public record PlaceOrderRequest(
        @NotBlank @Size(max = 64) String qrToken,
        @Size(max = 100) String customerName,
        @Pattern(regexp = "[+0-9][0-9 ()-]{5,19}", message = "must be a phone number of 6 to 20 characters")
        String customerPhone,
        @Size(max = 500) String specialInstructions,
        @NotNull BigDecimal expectedTotal,
        @NotEmpty @Size(max = 50) List<@NotNull @Valid Line> items) {

    public record Line(
            @NotNull Long menuItemId,
            @NotNull @Min(1) @Max(50) Integer quantity,
            @Size(max = 300) String specialInstructions) {
    }
}
