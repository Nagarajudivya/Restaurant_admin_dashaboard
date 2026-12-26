package com.restaurantqr.order.repository;

import com.restaurantqr.order.entity.CustomerOrder;
import com.restaurantqr.order.entity.OrderStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Every query for a restaurant names the restaurant. Do not use findById for restaurant data. */
public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {

    String FILTER = """
             where o.restaurantId = :restaurantId and o.status in :statuses
               and o.businessDate between :from and :to
            """;

    @Query(value = "select o from CustomerOrder o join fetch o.table" + FILTER + " order by o.id desc",
            countQuery = "select count(o) from CustomerOrder o" + FILTER)
    Page<CustomerOrder> search(Long restaurantId, Collection<OrderStatus> statuses, LocalDate from, LocalDate to,
                               Pageable pageable);

    @Query("select o from CustomerOrder o join fetch o.table where o.id = :id and o.restaurantId = :restaurantId")
    Optional<CustomerOrder> findInRestaurant(Long id, Long restaurantId);

    Optional<CustomerOrder> findByRestaurantIdAndIdempotencyKey(Long restaurantId, UUID idempotencyKey);

    /** Used for customers, who have only the random public ID. */
    @Query("select o from CustomerOrder o join fetch o.table where o.publicId = :publicId")
    Optional<CustomerOrder> findByPublicId(UUID publicId);

    @Query("""
            select count(o) from CustomerOrder o
            where o.restaurantId = :restaurantId and o.table.id = :tableId and o.createdAt > :since
            """)
    long countRecentOfTable(Long restaurantId, Long tableId, Instant since);
}
