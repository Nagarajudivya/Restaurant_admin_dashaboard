package com.restaurantqr.user.repository;

import com.restaurantqr.user.entity.Role;
import com.restaurantqr.user.entity.RoleCode;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Role getByCode(RoleCode code);
}
