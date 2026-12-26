package com.restaurantqr.restaurant.repository;

import com.restaurantqr.restaurant.entity.RestaurantUser;
import com.restaurantqr.user.entity.RoleCode;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RestaurantUserRepository extends JpaRepository<RestaurantUser, Long> {

    @Query("""
            select m.role.code from RestaurantUser m
            where m.user.id = :userId and m.restaurant.id = :restaurantId and m.active = true
            """)
    Optional<RoleCode> findActiveRole(Long userId, Long restaurantId);

    /** Loads restaurant and role in the same query to avoid one extra query per membership. */
    @Query("""
            select m from RestaurantUser m join fetch m.restaurant join fetch m.role
            where m.user.id = :userId and m.active = true
            order by m.restaurant.name, m.restaurant.id
            """)
    List<RestaurantUser> findActiveMemberships(Long userId);

    @Query("""
            select m from RestaurantUser m join fetch m.user join fetch m.role
            where m.restaurant.id = :restaurantId
            order by m.active desc, m.user.fullName, m.id
            """)
    List<RestaurantUser> findTeam(Long restaurantId);

    @Query("""
            select m from RestaurantUser m join fetch m.user join fetch m.role
            where m.id = :id and m.restaurant.id = :restaurantId
            """)
    Optional<RestaurantUser> findInRestaurant(Long id, Long restaurantId);

    boolean existsByUserIdAndRestaurantIdNot(Long userId, Long restaurantId);
}
