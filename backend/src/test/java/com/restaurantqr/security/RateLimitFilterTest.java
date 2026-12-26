package com.restaurantqr.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.restaurantqr.common.exception.TooManyRequestsException;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerExceptionResolver;

class RateLimitFilterTest {

    private final HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
    private final Clock clock = mock(Clock.class);
    private final RateLimitFilter filter = new RateLimitFilter(10, resolver, clock);

    @Test
    void allowsTenAttemptsPerMinuteForEachAddress() throws Exception {
        when(clock.millis()).thenReturn(0L);
        for (int i = 0; i < 10; i++) {
            assertThat(passes("a", "/api/v1/auth/login")).isTrue();
        }
        assertThat(passes("a", "/api/v1/auth/login")).isFalse();
        assertThat(passes("a", "/api/v1/auth/register")).isFalse();
        verify(resolver, times(2)).resolveException(any(), any(), any(), isA(TooManyRequestsException.class));

        assertThat(passes("b", "/api/v1/auth/login")).isTrue();
        assertThat(passes("a", "/api/v1/auth/refresh")).isTrue();

        when(clock.millis()).thenReturn(60_000L);
        assertThat(passes("a", "/api/v1/auth/login")).isTrue();
    }

    @Test
    void ordersHaveTheirOwnHigherLimit() throws Exception {
        when(clock.millis()).thenReturn(0L);
        for (int i = 0; i < 60; i++) {
            assertThat(passes("a", "/api/v1/public/orders")).isTrue();
        }
        assertThat(passes("a", "/api/v1/public/orders")).isFalse();
        assertThat(passes("a", "/api/v1/auth/login")).isTrue();
    }

    @Test
    void otherSpellingsAndChangePasswordCountToo() throws Exception {
        when(clock.millis()).thenReturn(0L);
        for (int i = 0; i < 10; i++) {
            assertThat(passes("a", i % 2 == 0 ? "/api/v1/auth/%6Cogin" : "/api/v1/auth/change-password")).isTrue();
        }
        assertThat(passes("a", "/api/v1/auth/%6Cogin")).isFalse();
        assertThat(passes("a", "/api/v1/auth/change-password")).isFalse();
    }

    @Test
    void addressesOfOneIpv6NetworkShareACount() throws Exception {
        when(clock.millis()).thenReturn(0L);
        for (int i = 0; i < 10; i++) {
            assertThat(passes("2001:db8:1:1:0:0:0:" + i, "/api/v1/auth/login")).isTrue();
        }
        assertThat(passes("2001:db8:1:1:ffff:0:0:1", "/api/v1/auth/login")).isFalse();
        assertThat(passes("2001:db8:1:2:0:0:0:1", "/api/v1/auth/login")).isTrue();
    }

    private boolean passes(String address, String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr(address);
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        return chain.getRequest() != null;
    }
}
