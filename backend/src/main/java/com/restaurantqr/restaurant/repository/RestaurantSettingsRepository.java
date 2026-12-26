package com.restaurantqr.restaurant.repository;

import com.restaurantqr.restaurant.entity.RestaurantSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RestaurantSettingsRepository extends JpaRepository<RestaurantSettings, Long> {
}
