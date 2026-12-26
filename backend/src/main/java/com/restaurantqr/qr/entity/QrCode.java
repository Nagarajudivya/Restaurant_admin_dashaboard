package com.restaurantqr.qr.entity;

import com.restaurantqr.common.persistence.BaseEntity;
import com.restaurantqr.table.entity.RestaurantTable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Entity
@Table(name = "qr_codes")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class QrCode extends BaseEntity {

    @Column(nullable = false, updatable = false)
    private Long restaurantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "table_id", updatable = false)
    private RestaurantTable table;

    /** Printed in public, so it only identifies a table. It never grants access to anything. */
    @Column(nullable = false, unique = true, updatable = false, length = 32)
    private String token;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QrStatus status = QrStatus.ACTIVE;

    /** Null means that the code does not expire. */
    private Instant expiresAt;

    public QrCode(RestaurantTable table, String token, Instant expiresAt) {
        this.restaurantId = table.getRestaurantId();
        this.table = table;
        this.token = token;
        this.expiresAt = expiresAt;
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }
}
