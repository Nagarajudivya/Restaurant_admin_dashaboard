package com.restaurantqr.table.entity;

import com.restaurantqr.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Entity
@Table(name = "restaurant_tables")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RestaurantTable extends BaseEntity {

    @Setter(AccessLevel.NONE)
    @Column(nullable = false, updatable = false)
    private Long restaurantId;

    /** Text rather than a number, because tables are often called "T1" or "Patio 3". */
    @Column(nullable = false, length = 20)
    private String tableNumber;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private Integer capacity;

    /** Customers cannot order from an inactive table. */
    private boolean active = true;

    public RestaurantTable(Long restaurantId) {
        this.restaurantId = restaurantId;
    }
}
