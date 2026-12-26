package com.restaurantqr.qr.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Set;

public record GenerateQrRequest(
        @NotEmpty @Size(max = 100) Set<@NotNull Long> tableIds,
        @Future Instant expiresAt) {
}
