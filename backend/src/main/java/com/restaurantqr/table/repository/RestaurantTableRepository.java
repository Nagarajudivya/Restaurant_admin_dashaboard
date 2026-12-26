package com.restaurantqr.table.repository;

import com.restaurantqr.table.entity.RestaurantTable;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Every query names the restaurant. Do not use findById for restaurant data. */
public interface RestaurantTableRepository extends JpaRepository<RestaurantTable, Long> {

    List<RestaurantTable> findByRestaurantIdOrderByTableNumberAsc(Long restaurantId);

    Optional<RestaurantTable> findByIdAndRestaurantId(Long id, Long restaurantId);

    List<RestaurantTable> findByRestaurantIdAndIdIn(Long restaurantId, Collection<Long> ids);

    @Query("""
            select count(t) > 0 from RestaurantTable t
            where t.restaurantId = :restaurantId and lower(t.tableNumber) = lower(:tableNumber)
              and t.id <> :exceptId
            """)
    boolean numberTaken(Long restaurantId, String tableNumber, Long exceptId);
}
