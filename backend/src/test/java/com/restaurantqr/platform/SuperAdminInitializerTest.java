package com.restaurantqr.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.restaurantqr.user.entity.Role;
import com.restaurantqr.user.entity.RoleCode;
import com.restaurantqr.user.entity.User;
import com.restaurantqr.user.repository.RoleRepository;
import com.restaurantqr.user.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class SuperAdminInitializerTest {

    private final UserRepository users = mock();
    private final RoleRepository roles = mock();
    private final PasswordEncoder encoder = mock();

    private void start(String email, String password) {
        var initializer = new SuperAdminInitializer(users, roles, encoder);
        ReflectionTestUtils.setField(initializer, "email", email);
        ReflectionTestUtils.setField(initializer, "password", password);
        initializer.run(null);
    }

    @Test
    void createsTheAdministratorWithAHashedPassword() {
        Role role = mock();
        when(role.getCode()).thenReturn(RoleCode.SUPER_ADMIN);
        when(roles.getByCode(RoleCode.SUPER_ADMIN)).thenReturn(role);
        when(encoder.encode("long-enough-1")).thenReturn("hashed");

        start("Admin@Example.com", "long-enough-1");

        var saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("admin@example.com");
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed");
        assertThat(saved.getValue().platformRoleCode()).isEqualTo(RoleCode.SUPER_ADMIN);
    }

    @ParameterizedTest
    @CsvSource({"'', long-enough-1", "admin@example.com, ''"})
    void doesNothingUntilBothSettingsAreGiven(String email, String password) {
        start(email, password);

        verify(users, never()).save(any());
    }

    @Test
    void neverPromotesOrChangesAnExistingAccount() {
        User existing = new User("Asha", "admin@example.com", "old-hash");
        when(users.findByEmail("admin@example.com")).thenReturn(Optional.of(existing));

        start("admin@example.com", "long-enough-1");

        assertThat(existing.platformRoleCode()).isNull();
        assertThat(existing.getPasswordHash()).isEqualTo("old-hash");
        verify(users, never()).save(any());
    }

    @Test
    void refusesAShortPassword() {
        assertThatThrownBy(() -> start("admin@example.com", "short"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 10 characters");
        verify(users, never()).save(any());
    }
}
