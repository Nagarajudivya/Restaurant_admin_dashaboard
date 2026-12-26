package com.restaurantqr.table.dto;

import com.restaurantqr.qr.entity.QrCode;
import com.restaurantqr.qr.entity.QrStatus;
import com.restaurantqr.table.entity.RestaurantTable;

/** The QR fields are null while the table has no code. */
public record TableResponse(Long id, String tableNumber, Integer capacity, boolean active, Long qrCodeId,
                            QrStatus qrStatus) {

    public static TableResponse from(RestaurantTable t, QrCode qr) {
        return new TableResponse(t.getId(), t.getTableNumber(), t.getCapacity(), t.isActive(),
                qr == null ? null : qr.getId(), qr == null ? null : qr.getStatus());
    }
}
