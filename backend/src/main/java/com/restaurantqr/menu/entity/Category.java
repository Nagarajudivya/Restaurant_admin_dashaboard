package com.restaurantqr.menu.entity;

import com.restaurantqr.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "categories")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category extends BaseEntity {

    @Setter(AccessLevel.NONE)
    @Column(nullable = false, updatable = false)
    private Long restaurantId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    private int displayOrder;

    /** An inactive category is hidden from customers together with its items. */
    private boolean active = true;

    /** Set instead of removing the row, because deleted items still point here. */
    private Instant deletedAt;

    public Category(Long restaurantId) {
        this.restaurantId = restaurantId;
    }
}
