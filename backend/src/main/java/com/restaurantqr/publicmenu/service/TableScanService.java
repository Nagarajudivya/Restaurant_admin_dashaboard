package com.restaurantqr.publicmenu.service;

import com.restaurantqr.common.exception.GoneException;
import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.publicmenu.dto.PublicContext.UnavailableReason;
import com.restaurantqr.qr.entity.QrCode;
import com.restaurantqr.qr.entity.QrStatus;
import com.restaurantqr.qr.repository.QrCodeRepository;
import com.restaurantqr.restaurant.dto.WorkingHoursDto;
import com.restaurantqr.restaurant.entity.RestaurantSettings;
import com.restaurantqr.restaurant.entity.RestaurantStatus;
import com.restaurantqr.restaurant.repository.WorkingHoursRepository;
import com.restaurantqr.restaurant.service.WorkingHoursRules;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** The rules for a scanned code, shared by the menu and by ordering so that both always agree. */
@Service
@RequiredArgsConstructor
public class TableScanService {

    private final QrCodeRepository qrCodes;
    private final WorkingHoursRepository workingHours;
    private final Clock clock;

    public QrCode findUsable(String token) {
        QrCode code = qrCodes.findByToken(token).orElseThrow(TableScanService::unknownCode);
        requireUsable(code);
        return code;
    }

    /** Locks the code until the transaction ends. It may be a code that no longer works. */
    public QrCode findForUpdate(String token) {
        return qrCodes.findByTokenForUpdate(token).orElseThrow(TableScanService::unknownCode);
    }

    public void requireUsable(QrCode code) {
        if (code.getStatus() != QrStatus.ACTIVE || code.isExpired(clock.instant())) {
            throw new GoneException("QR_INACTIVE", "This QR code no longer works. Please ask the staff for help.");
        }
    }

    /** Null when ordering is possible. */
    public UnavailableReason unavailableReason(QrCode code, RestaurantSettings config) {
        if (config.getRestaurant().getStatus() != RestaurantStatus.ACTIVE) {
            return UnavailableReason.RESTAURANT_INACTIVE;
        }
        if (!code.getTable().isActive()) {
            return UnavailableReason.TABLE_INACTIVE;
        }
        if (!config.isAcceptingOrders()) {
            return UnavailableReason.NOT_ACCEPTING_ORDERS;
        }
        var week = WorkingHoursDto.from(
                workingHours.findByRestaurantIdOrderByDayOfWeekAscOpensAtAsc(code.getRestaurantId())).hours();
        LocalDateTime localTime = LocalDateTime.now(clock.withZone(ZoneId.of(config.getTimezone())));
        return WorkingHoursRules.isOpen(week, localTime) ? null : UnavailableReason.CLOSED;
    }

    private static ResourceNotFoundException unknownCode() {
        return new ResourceNotFoundException("QR code");
    }
}
