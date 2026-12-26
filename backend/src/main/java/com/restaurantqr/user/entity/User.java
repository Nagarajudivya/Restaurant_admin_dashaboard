package com.restaurantqr.user.entity;

import com.restaurantqr.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Locale;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {

    @Column(nullable = false, length = 120)
    private String fullName;

    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private String email;

    @Column(length = 20)
    private String phone;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    /** Set only for platform administrators. Restaurant roles are in {@code RestaurantUser}. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "platform_role_id")
    private Role platformRole;

    private boolean mustChangePassword;

    private boolean active = true;

    public User(String fullName, String email, String passwordHash) {
        this.fullName = fullName.strip();
        this.email = normalizeEmail(email);
        this.passwordHash = passwordHash;
    }

    /** Emails are stored in lower case so that Asha@x.com and asha@x.com are one account. */
    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public RoleCode platformRoleCode() {
        return platformRole == null ? null : platformRole.getCode();
    }
}
