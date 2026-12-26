package com.restaurantqr.auth.controller;

import com.restaurantqr.auth.dto.AuthResponse;
import com.restaurantqr.auth.dto.ChangePasswordRequest;
import com.restaurantqr.auth.dto.LoginRequest;
import com.restaurantqr.auth.dto.RegisterRequest;
import com.restaurantqr.auth.dto.UserSummary;
import com.restaurantqr.auth.service.AuthService;
import com.restaurantqr.auth.service.AuthService.Session;
import com.restaurantqr.common.exception.UnauthorizedException;
import com.restaurantqr.security.CurrentUser;
import com.restaurantqr.security.SecurityProperties;
import jakarta.validation.Valid;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    static final String REFRESH_COOKIE = "refresh_token";

    private final AuthService authService;
    private final SecurityProperties properties;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return withCookie(HttpStatus.CREATED, authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return withCookie(HttpStatus.OK, authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        if (refreshToken == null) {
            throw new UnauthorizedException("NO_SESSION", "Please log in to continue");
        }
        return withCookie(HttpStatus.OK, authService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        if (refreshToken != null) {
            authService.logout(refreshToken);
        }
        return noContentClearingCookie();
    }

    @GetMapping("/me")
    public UserSummary me(@AuthenticationPrincipal CurrentUser user) {
        return authService.me(user.id());
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal CurrentUser user,
                                               @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(user.id(), request);
        return noContentClearingCookie();
    }

    private ResponseEntity<AuthResponse> withCookie(HttpStatus status, Session session) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookie(session.refreshToken(), properties.refreshTokenTtl()))
                .body(session.response());
    }

    private ResponseEntity<Void> noContentClearingCookie() {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
    }

    private String cookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true) // JavaScript cannot read it
                .secure(properties.refreshCookieSecure())
                .sameSite("Strict") // not sent on requests started by other sites
                .path("/api/v1/auth")
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
