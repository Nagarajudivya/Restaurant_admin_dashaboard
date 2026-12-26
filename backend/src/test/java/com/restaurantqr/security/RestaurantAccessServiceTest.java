package com.restaurantqr.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.restaurant.repository.RestaurantUserRepository;
import com.restaurantqr.user.entity.RoleCode;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class RestaurantAccessServiceTest {

    private final RestaurantUserRepository memberships = mock(RestaurantUserRepository.class);
    private final RestaurantAccessService access = new RestaurantAccessService(memberships);

    @BeforeEach
    void logIn() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(new CurrentUser(7L, null), null, List.of()));
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void staffIsMemberButNotOwner() {
        when(memberships.findActiveRole(7L, 1L)).thenReturn(Optional.of(RoleCode.STAFF));
        assertThat(access.isMember(1L)).isTrue();
        assertThat(access.isOwner(1L)).isFalse();
    }

    @Test
    void ownerIsOwner() {
        when(memberships.findActiveRole(7L, 1L)).thenReturn(Optional.of(RoleCode.OWNER));
        assertThat(access.isOwner(1L)).isTrue();
    }

    @Test
    void outsiderGetsNotFound() {
        when(memberships.findActiveRole(7L, 2L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> access.isMember(2L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> access.isOwner(2L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
