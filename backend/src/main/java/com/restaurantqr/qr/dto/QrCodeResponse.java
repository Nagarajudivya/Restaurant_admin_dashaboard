package com.restaurantqr.qr.dto;

import com.restaurantqr.qr.entity.QrStatus;
import java.time.Instant;

public record QrCodeResponse(Long id, Long tableId, String tableNumber, String token, String url, QrStatus status,
                             Instant expiresAt, Instant createdAt) {
}
