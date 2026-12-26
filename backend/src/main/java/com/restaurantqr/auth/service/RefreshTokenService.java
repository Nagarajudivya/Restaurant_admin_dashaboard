package com.restaurantqr.auth.service;

import com.restaurantqr.auth.entity.RefreshToken;
import com.restaurantqr.auth.repository.RefreshTokenRepository;
import com.restaurantqr.common.exception.UnauthorizedException;
import com.restaurantqr.security.SecurityProperties;
import com.restaurantqr.user.entity.User;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Long-lived sessions. Each refresh token works once and is replaced by a new one. */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    /** Two tabs may refresh with the same cookie at almost the same time; that is not theft. */
    private static final Duration PARALLEL_USE_GRACE = Duration.ofSeconds(10);

    private final RefreshTokenRepository tokens;
    private final SecurityProperties properties;
    private final SecureRandom random = new SecureRandom();

    public record Rotation(User user, String newToken) {
    }

    @Transactional
    public String startSession(User user) {
        tokens.deleteExpiredForUser(user.getId(), Instant.now());
        return issue(user, UUID.randomUUID());
    }

    // The exception must not undo the family revocation, hence noRollbackFor.
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public Rotation rotate(String rawToken) {
        RefreshToken token = tokens.findForUpdate(hash(rawToken)).orElseThrow(RefreshTokenService::sessionExpired);
        Instant now = Instant.now();
        User user = token.getUser();
        if (token.getExpiresAt().isBefore(now) || !user.isActive()) {
            throw sessionExpired();
        }
        if (token.getRevokedAt() == null) {
            token.setRevokedAt(now);
        } else if (!isParallelUse(token, now)) {
            log.warn("Revoked refresh token reused; ending session for user {}", user.getId());
            tokens.revokeFamily(token.getFamilyId(), now);
            throw sessionExpired();
        }
        return new Rotation(user, issue(user, token.getFamilyId()));
    }

    @Transactional
    public void endSession(String rawToken) {
        tokens.findForUpdate(hash(rawToken))
                .ifPresent(token -> tokens.revokeFamily(token.getFamilyId(), Instant.now()));
    }

    @Transactional
    public void endAllSessions(Long userId) {
        tokens.revokeAllForUser(userId, Instant.now());
    }

    /** After logout the family has no active token left, so a logged-out token never qualifies. */
    private boolean isParallelUse(RefreshToken token, Instant now) {
        return token.getRevokedAt().plus(PARALLEL_USE_GRACE).isAfter(now)
                && tokens.existsByFamilyIdAndRevokedAtIsNull(token.getFamilyId());
    }

    private String issue(User user, UUID familyId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new RefreshToken(user, hash(rawToken), familyId,
                Instant.now().plus(properties.refreshTokenTtl())));
        return rawToken;
    }

    /** Only the hash is stored, so a leaked database does not reveal usable tokens. */
    private static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every Java runtime", e);
        }
    }

    private static UnauthorizedException sessionExpired() {
        return new UnauthorizedException("SESSION_EXPIRED", "Your session has ended. Please log in again.");
    }
}
