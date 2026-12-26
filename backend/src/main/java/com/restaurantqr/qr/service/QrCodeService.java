package com.restaurantqr.qr.service;

import com.restaurantqr.common.exception.ConflictException;
import com.restaurantqr.common.exception.InvalidFieldException;
import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.qr.dto.GenerateQrRequest;
import com.restaurantqr.qr.dto.QrCodeResponse;
import com.restaurantqr.qr.entity.QrCode;
import com.restaurantqr.qr.entity.QrStatus;
import com.restaurantqr.qr.repository.QrCodeRepository;
import com.restaurantqr.restaurant.repository.RestaurantRepository;
import com.restaurantqr.table.entity.RestaurantTable;
import com.restaurantqr.table.repository.RestaurantTableRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QrCodeService {

    private final QrCodeRepository qrCodes;
    private final RestaurantTableRepository tables;
    private final RestaurantRepository restaurants;
    private final QrTokenGenerator tokens;
    private final Clock clock;
    private final String publicBaseUrl;

    public QrCodeService(QrCodeRepository qrCodes, RestaurantTableRepository tables, RestaurantRepository restaurants,
                         QrTokenGenerator tokens, Clock clock, @Value("${app.public-base-url}") String publicBaseUrl) {
        this.qrCodes = qrCodes;
        this.tables = tables;
        this.restaurants = restaurants;
        this.tokens = tokens;
        this.clock = clock;
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
    }

    @Transactional(readOnly = true)
    public List<QrCodeResponse> list(Long restaurantId) {
        return respond(restaurantId, qrCodes.findCurrent(restaurantId));
    }

    /** All or nothing: one unsuitable table means that no code is created. */
    @Transactional
    public List<QrCodeResponse> generate(Long restaurantId, GenerateQrRequest request) {
        List<RestaurantTable> found = tables.findByRestaurantIdAndIdIn(restaurantId, request.tableIds());
        if (found.size() != request.tableIds().size()) {
            throw new ResourceNotFoundException("Table");
        }
        for (RestaurantTable table : found) {
            if (qrCodes.findCurrentOfTable(table.getId()).isPresent()) {
                throw new ConflictException("QR_EXISTS",
                        "Table " + table.getTableNumber() + " already has a QR code. Replace it instead.");
            }
        }
        return respond(restaurantId, qrCodes.saveAll(found.stream()
                .map(table -> new QrCode(table, tokens.generate(), request.expiresAt()))
                .toList()));
    }

    @Transactional
    public QrCodeResponse regenerate(Long restaurantId, Long id) {
        QrCode old = findCurrentForUpdate(restaurantId, id);
        old.setStatus(QrStatus.REPLACED);
        // The database allows one current code per table, so the old one must be written first.
        qrCodes.flush();
        Instant expiresAt = old.isExpired(clock.instant()) ? null : old.getExpiresAt();
        QrCode replacement = qrCodes.save(new QrCode(old.getTable(), tokens.generate(), expiresAt));
        return respond(restaurantId, List.of(replacement)).get(0);
    }

    @Transactional
    public QrCodeResponse setStatus(Long restaurantId, Long id, QrStatus status) {
        if (status == QrStatus.REPLACED) {
            throw new InvalidFieldException("status", "must be ACTIVE or INACTIVE");
        }
        QrCode code = findCurrentForUpdate(restaurantId, id);
        code.setStatus(status);
        return respond(restaurantId, List.of(code)).get(0);
    }

    @Transactional
    public QrCodeResponse getCurrent(Long restaurantId, Long id) {
        return respond(restaurantId, List.of(findCurrentForUpdate(restaurantId, id))).get(0);
    }

    private QrCode findCurrentForUpdate(Long restaurantId, Long id) {
        QrCode code = qrCodes.findForUpdate(id, restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("QR code"));
        if (code.getStatus() == QrStatus.REPLACED) {
            throw new ConflictException("QR_REPLACED", "This QR code has already been replaced");
        }
        return code;
    }

    private List<QrCodeResponse> respond(Long restaurantId, List<QrCode> codes) {
        String slug = restaurants.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant")).getSlug();
        return codes.stream().map(code -> new QrCodeResponse(code.getId(), code.getTable().getId(),
                code.getTable().getTableNumber(), code.getToken(),
                publicBaseUrl + "/r/" + slug + "/t/" + code.getToken(),
                code.getStatus(), code.getExpiresAt(), code.getCreatedAt())).toList();
    }
}
