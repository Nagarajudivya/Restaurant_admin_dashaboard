package com.restaurantqr.auth.dto;

public record AuthResponse(String accessToken, long expiresInSeconds, UserSummary user) {
}
