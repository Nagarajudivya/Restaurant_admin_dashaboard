package com.restaurantqr.menu.repository;

import com.restaurantqr.menu.dto.CategoryResponse;
import com.restaurantqr.menu.entity.Category;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** Every query names the restaurant. Do not use findById for restaurant data. */
public interface CategoryRepository extends JpaRepository<Category, Long> {

    /** Counts items in the same query, instead of one extra query per category. */
    @Query("""
            select new com.restaurantqr.menu.dto.CategoryResponse(
                c.id, c.name, c.description, c.displayOrder, c.active,
                (select count(i) from MenuItem i where i.category = c and i.deletedAt is null))
            from Category c
            where c.restaurantId = :restaurantId and c.deletedAt is null
            order by c.displayOrder, c.name, c.id
            """)
    List<CategoryResponse> findOverview(Long restaurantId);

    /**
     * Locks the category. Deleting a category and adding an item to it both use this, so an item
     * can never end up in a category that was deleted at the same moment.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Category c where c.id = :id and c.restaurantId = :restaurantId and c.deletedAt is null")
    Optional<Category> findForUpdate(Long id, Long restaurantId);

    @Query("""
            select count(c) > 0 from Category c
            where c.restaurantId = :restaurantId and lower(c.name) = lower(:name)
              and c.deletedAt is null and c.id <> :exceptId
            """)
    boolean nameTaken(Long restaurantId, String name, Long exceptId);
}
