package com.restaurantqr.security;

import com.restaurantqr.common.exception.TooManyRequestsException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Slows password guessing, mass registration and fake orders: each IP address gets a fixed number
 * of attempts per minute. Counts are kept in memory, which is correct only while one instance is running.
 */
class RateLimitFilter extends OncePerRequestFilter {

    /** Higher, because all customers on a restaurant's Wi-Fi share one address. */
    private static final Limit ORDERS = new Limit("orders", 60);

    private final Map<RequestMatcher, Limit> limits;
    private final HandlerExceptionResolver exceptionResolver;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private volatile long lastCleanupMinute;

    RateLimitFilter(int authAttemptsPerMinute, HandlerExceptionResolver exceptionResolver, Clock clock) {
        Limit auth = new Limit("auth", authAttemptsPerMinute);
        this.limits = Map.of(
                post("/api/v1/auth/login"), auth,
                post("/api/v1/auth/register"), auth,
                // Otherwise a stolen access token would allow unlimited guesses at the password.
                post("/api/v1/auth/change-password"), auth,
                post("/api/v1/public/orders"), ORDERS);
        this.exceptionResolver = exceptionResolver;
        this.clock = clock;
    }

    /** Paths with the same limit share one count. */
    private record Limit(String name, int perMinute) {
    }

    private record Window(long minute, int attempts) {
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return limitFor(request) == null;
    }

    /**
     * Compares paths the way Spring MVC does. Comparing the raw text would miss other spellings of
     * the same address, such as /auth/%6Cogin.
     */
    private static RequestMatcher post(String path) {
        return PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, path);
    }

    private Limit limitFor(HttpServletRequest request) {
        return limits.entrySet().stream().filter(entry -> entry.getKey().matches(request))
                .map(Map.Entry::getValue).findFirst().orElse(null);
    }

    /** One IPv6 connection usually owns a whole /64 block, so all its addresses count as one client. */
    private static String clientOf(String address) {
        if (!address.contains(":")) {
            return address;
        }
        try {
            byte[] bytes = InetAddress.getByName(address).getAddress();
            return bytes.length == 16 ? HexFormat.of().formatHex(bytes, 0, 8) : address;
        } catch (UnknownHostException e) {
            return address;
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Limit limit = limitFor(request);
        long minute = clock.millis() / 60_000;
        if (minute != lastCleanupMinute) {
            lastCleanupMinute = minute;
            windows.values().removeIf(window -> window.minute() != minute);
        }
        // merge() is atomic per key, so parallel requests cannot slip past the limit.
        Window current = windows.merge(limit.name() + " " + clientOf(request.getRemoteAddr()), new Window(minute, 1),
                (old, first) -> old.minute() == minute ? new Window(minute, old.attempts() + 1) : first);
        if (current.attempts() > limit.perMinute()) {
            response.setHeader("Retry-After", "60");
            exceptionResolver.resolveException(request, response, null, new TooManyRequestsException());
            return;
        }
        chain.doFilter(request, response);
    }
}
