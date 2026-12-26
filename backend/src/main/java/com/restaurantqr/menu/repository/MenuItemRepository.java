package com.restaurantqr.menu.repository;

import com.restaurantqr.menu.entity.MenuItem;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Every query names the restaurant. Do not use findById for restaurant data. */
public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {

    String FILTER = """
             where i.restaurantId = :restaurantId and i.deletedAt is null
              and (:categoryId is null or c.id = :categoryId)
              and lower(i.name) like lower(:pattern) escape '\\'
            """;

    @Query(value = "select i from MenuItem i join fetch i.category c" + FILTER
            + " order by c.displayOrder, c.name, c.id, i.displayOrder, i.name, i.id",
            countQuery = "select count(i) from MenuItem i join i.category c" + FILTER)
    Page<MenuItem> search(Long restaurantId, Long categoryId, String pattern, Pageable pageable);

    /** What customers may see. Categories without items do not appear. */
    @Query("""
            select i from MenuItem i join fetch i.category c
            where i.restaurantId = :restaurantId and i.deletedAt is null
              and c.active = true and c.deletedAt is null
            order by c.displayOrder, c.name, c.id, i.displayOrder, i.name, i.id
            """)
    List<MenuItem> findPublicMenu(Long restaurantId);

    /** The requested items that a customer of this restaurant may order now. */
    @Query("""
            select i from MenuItem i join fetch i.category c
            where i.id in :ids and i.restaurantId = :restaurantId and i.available = true
              and i.deletedAt is null and c.active = true and c.deletedAt is null
            """)
    List<MenuItem> findOrderable(Long restaurantId, Collection<Long> ids);

    @Query("""
            select i from MenuItem i join fetch i.category
            where i.id = :id and i.restaurantId = :restaurantId and i.deletedAt is null
            """)
    Optional<MenuItem> findInRestaurant(Long id, Long restaurantId);

    boolean existsByCategoryIdAndDeletedAtIsNull(Long categoryId);

    long countByCategoryIdAndDeletedAtIsNull(Long categoryId);
}
