package com.restaurantqr.qr.dto;

import com.restaurantqr.qr.entity.QrStatus;
import jakarta.validation.constraints.NotNull;

public record QrStatusRequest(@NotNull QrStatus status) {
}
