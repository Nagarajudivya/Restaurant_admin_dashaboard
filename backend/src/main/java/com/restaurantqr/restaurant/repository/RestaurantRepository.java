package com.restaurantqr.restaurant.repository;

import com.restaurantqr.restaurant.entity.Restaurant;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RestaurantRepository extends JpaRepository<Restaurant, Long> {

    boolean existsBySlug(String slug);

    /** Locks the restaurant row so that two edits of its opening hours run one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Restaurant r where r.id = :id")
    Optional<Restaurant> findForUpdate(Long id);
}
