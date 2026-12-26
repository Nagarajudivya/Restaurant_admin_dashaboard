package com.restaurantqr.auth.service;

import com.restaurantqr.auth.dto.AuthResponse;
import com.restaurantqr.auth.dto.ChangePasswordRequest;
import com.restaurantqr.auth.dto.LoginRequest;
import com.restaurantqr.auth.dto.RegisterRequest;
import com.restaurantqr.auth.dto.UserSummary;
import com.restaurantqr.common.exception.BadRequestException;
import com.restaurantqr.common.exception.ConflictException;
import com.restaurantqr.common.exception.ResourceNotFoundException;
import com.restaurantqr.common.exception.UnauthorizedException;
import com.restaurantqr.restaurant.repository.RestaurantUserRepository;
import com.restaurantqr.restaurant.service.RestaurantService;
import com.restaurantqr.security.JwtService;
import com.restaurantqr.security.SecurityProperties;
import com.restaurantqr.user.entity.User;
import com.restaurantqr.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final RestaurantUserRepository memberships;
    private final RestaurantService restaurantService;
    private final RefreshTokenService refreshTokens;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties properties;
    private final String unknownUserHash;

    public AuthService(UserRepository users, RestaurantUserRepository memberships,
                       RestaurantService restaurantService, RefreshTokenService refreshTokens,
                       JwtService jwtService, PasswordEncoder passwordEncoder, SecurityProperties properties) {
        this.users = users;
        this.memberships = memberships;
        this.restaurantService = restaurantService;
        this.refreshTokens = refreshTokens;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.unknownUserHash = passwordEncoder.encode("no-such-user");
    }

    /** What a successful login produces. The refresh token goes into a cookie, never into the JSON body. */
    public record Session(AuthResponse response, String refreshToken) {
    }

    @Transactional
    public Session register(RegisterRequest request) {
        if (users.existsByEmail(User.normalizeEmail(request.email()))) {
            throw new ConflictException("EMAIL_IN_USE", "An account with this email already exists");
        }
        User user = users.save(new User(request.fullName(), request.email(),
                passwordEncoder.encode(request.password())));
        restaurantService.createForOwner(user, request.restaurantName());
        return new Session(respond(user), refreshTokens.startSession(user));
    }

    @Transactional
    public Session login(LoginRequest request) {
        User user = users.findByEmail(User.normalizeEmail(request.email())).orElse(null);
        // Hash even when the user does not exist, so response time does not reveal registered emails.
        boolean passwordMatches = passwordEncoder.matches(request.password(),
                user == null ? unknownUserHash : user.getPasswordHash());
        if (user == null || !passwordMatches || !user.isActive()) {
            throw new UnauthorizedException("INVALID_CREDENTIALS", "Email or password is incorrect");
        }
        return new Session(respond(user), refreshTokens.startSession(user));
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public Session refresh(String refreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokens.rotate(refreshToken);
        return new Session(respond(rotation.user()), rotation.newToken());
    }

    public void logout(String refreshToken) {
        refreshTokens.endSession(refreshToken);
    }

    @Transactional(readOnly = true)
    public UserSummary me(Long userId) {
        return summarize(find(userId));
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = find(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("WRONG_PASSWORD", "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        refreshTokens.endAllSessions(userId);
    }

    private User find(Long userId) {
        return users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User"));
    }

    private AuthResponse respond(User user) {
        return new AuthResponse(jwtService.createAccessToken(user.getId()),
                properties.accessTokenTtl().toSeconds(), summarize(user));
    }

    private UserSummary summarize(User user) {
        return UserSummary.from(user, memberships.findActiveMemberships(user.getId()));
    }
}
