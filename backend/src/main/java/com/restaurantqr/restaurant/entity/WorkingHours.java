package com.restaurantqr.restaurant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One opening period. A closing time earlier than the opening time means after midnight. */
@Getter
@Entity
@Table(name = "restaurant_working_hours")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WorkingHours {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long restaurantId;

    /** 1 is Monday and 7 is Sunday, as in {@link java.time.DayOfWeek}. */
    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(nullable = false)
    private Integer dayOfWeek;

    @Column(nullable = false)
    private LocalTime opensAt;

    @Column(nullable = false)
    private LocalTime closesAt;

    public WorkingHours(Long restaurantId, Integer dayOfWeek, LocalTime opensAt, LocalTime closesAt) {
        this.restaurantId = restaurantId;
        this.dayOfWeek = dayOfWeek;
        this.opensAt = opensAt;
        this.closesAt = closesAt;
    }
}
