package com.restaurantqr.platform;

import com.restaurantqr.user.entity.RoleCode;
import com.restaurantqr.user.entity.User;
import com.restaurantqr.user.repository.RoleRepository;
import com.restaurantqr.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first platform administrator from environment variables. No public API can do this. */
@Slf4j
@Component
@RequiredArgsConstructor
public class SuperAdminInitializer implements ApplicationRunner {

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.super-admin.email}")
    private String email;
    @Value("${app.super-admin.password}")
    private String password;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            return;
        }
        User existing = users.findByEmail(User.normalizeEmail(email)).orElse(null);
        if (existing != null) {
            if (existing.platformRoleCode() != RoleCode.SUPER_ADMIN) {
                // Promoting an account that someone else may have registered would be dangerous.
                log.warn("SUPER_ADMIN_EMAIL belongs to an ordinary account; no administrator was created");
            }
            return;
        }
        if (password.length() < 10) {
            throw new IllegalStateException("SUPER_ADMIN_PASSWORD must be at least 10 characters");
        }
        User admin = new User("Platform Administrator", email, passwordEncoder.encode(password));
        admin.setPlatformRole(roles.getByCode(RoleCode.SUPER_ADMIN));
        users.save(admin);
        log.info("Created the first platform administrator");
    }
}
