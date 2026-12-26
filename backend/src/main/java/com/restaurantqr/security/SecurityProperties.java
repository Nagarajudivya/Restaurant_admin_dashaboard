package com.restaurantqr.security;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Validated at startup, so a missing or weak secret stops the app instead of weakening it. */
@Validated
@ConfigurationProperties("app.security")
public record SecurityProperties(
        @NotNull @Size(min = 32, message = "must be at least 32 characters; set JWT_SECRET") String jwtSecret,
        @NotNull Duration accessTokenTtl,
        @NotNull Duration refreshTokenTtl,
        boolean refreshCookieSecure,
        @Min(1) int authAttemptsPerMinute,
        @NotNull List<String> allowedOrigins) {

    /** Records print all fields by default; this keeps the secret out of logs. */
    @Override
    public String toString() {
        return "SecurityProperties[jwtSecret=***]";
    }
}
