package com.restaurantqr.staff.service;

import com.restaurantqr.auth.service.RefreshTokenService;
import com.restaurantqr.common.exception.ConflictException;
import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.restaurant.entity.RestaurantUser;
import com.restaurantqr.restaurant.repository.RestaurantRepository;
import com.restaurantqr.restaurant.repository.RestaurantUserRepository;
import com.restaurantqr.staff.dto.CreateStaffRequest;
import com.restaurantqr.staff.dto.StaffResponse;
import com.restaurantqr.user.entity.RoleCode;
import com.restaurantqr.user.entity.User;
import com.restaurantqr.user.repository.RoleRepository;
import com.restaurantqr.user.repository.UserRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StaffService {

    private final RestaurantUserRepository memberships;
    private final RestaurantRepository restaurants;
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokens;

    @Transactional(readOnly = true)
    public List<StaffResponse> list(Long restaurantId) {
        return memberships.findTeam(restaurantId).stream().map(StaffResponse::from).toList();
    }

    @Transactional
    public StaffResponse create(Long restaurantId, CreateStaffRequest request) {
        if (users.existsByEmail(User.normalizeEmail(request.email()))) {
            throw new ConflictException("EMAIL_IN_USE", "An account with this email already exists");
        }
        User user = new User(request.fullName(), request.email(), passwordEncoder.encode(request.temporaryPassword()));
        user.setMustChangePassword(true);
        users.save(user);
        return StaffResponse.from(memberships.save(new RestaurantUser(
                restaurants.getReferenceById(restaurantId), user, roles.getByCode(RoleCode.STAFF))));
    }

    /** Switches the membership only. The person's account may also be used in another restaurant. */
    @Transactional
    public StaffResponse setActive(Long restaurantId, Long staffId, boolean active) {
        RestaurantUser membership = findStaff(restaurantId, staffId);
        membership.setActive(active);
        return StaffResponse.from(membership);
    }

    @Transactional
    public void resetPassword(Long restaurantId, Long staffId, String temporaryPassword) {
        User user = findStaff(restaurantId, staffId).getUser();
        // Otherwise this owner could take over an account that has access to someone else's restaurant.
        if (user.platformRoleCode() != null
                || memberships.existsByUserIdAndRestaurantIdNot(user.getId(), restaurantId)) {
            throw new ConflictException("SHARED_ACCOUNT",
                    "This person also uses the account elsewhere, so you cannot reset the password");
        }
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        refreshTokens.endAllSessions(user.getId());
    }

    private RestaurantUser findStaff(Long restaurantId, Long staffId) {
        RestaurantUser membership = memberships.findInRestaurant(staffId, restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff member"));
        if (membership.getRole().getCode() == RoleCode.OWNER) {
            throw new ConflictException("OWNER_ACCOUNT", "Owner accounts cannot be changed here");
        }
        return membership;
    }
}
