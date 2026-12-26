package com.restaurantqr.restaurant.repository;

import com.restaurantqr.restaurant.entity.WorkingHours;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WorkingHoursRepository extends JpaRepository<WorkingHours, Long> {

    List<WorkingHours> findByRestaurantIdOrderByDayOfWeekAscOpensAtAsc(Long restaurantId);

    @Modifying
    @Query("delete from WorkingHours h where h.restaurantId = :restaurantId")
    void deleteAllOf(Long restaurantId);
}
