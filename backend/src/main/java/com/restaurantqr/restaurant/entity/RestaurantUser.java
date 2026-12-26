package com.restaurantqr.restaurant.entity;

import com.restaurantqr.common.persistence.BaseEntity;
import com.restaurantqr.user.entity.Role;
import com.restaurantqr.user.entity.User;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Membership: says that a user works in a restaurant, and in which role. */
@Getter
@Entity
@Table(name = "restaurant_users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RestaurantUser extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "restaurant_id")
    private Restaurant restaurant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "role_id")
    private Role role;

    @Setter
    private boolean active = true;

    public RestaurantUser(Restaurant restaurant, User user, Role role) {
        this.restaurant = restaurant;
        this.user = user;
        this.role = role;
    }
}
