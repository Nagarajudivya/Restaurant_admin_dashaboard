package com.restaurantqr.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.restaurantqr.ApiIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Asks Spring for every endpoint, so a new one without protection fails here even if nobody thought of it. */
class EndpointSecurityTest extends ApiIntegrationTest {

    private static final Set<String> PUBLIC = Set.of(
            "POST /api/v1/auth/register", "POST /api/v1/auth/login",
            "POST /api/v1/auth/refresh", "POST /api/v1/auth/logout",
            "GET /api/v1/public/qr/{token}", "GET /api/v1/public/qr/{token}/menu",
            "POST /api/v1/public/orders", "GET /api/v1/public/orders/{publicId}",
            "POST /api/v1/public/orders/{publicId}/cancel");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    private record Endpoint(HttpMethod method, String path, HandlerMethod handler) {
        String name() {
            return method + " " + path;
        }
    }

    private List<Endpoint> endpoints() {
        List<Endpoint> found = new ArrayList<>();
        mappings.getHandlerMethods().forEach((info, handler) -> {
            if (handler.getBeanType().getPackageName().startsWith("com.restaurantqr")) {
                info.getPatternValues().forEach(path -> info.getMethodsCondition().getMethods()
                        .forEach(method -> found.add(new Endpoint(method.asHttpMethod(), path, handler))));
            }
        });
        assertThat(found).hasSizeGreaterThan(40);
        return found;
    }

    @Test
    void onlyTheKnownPublicEndpointsWorkWithoutALogin() throws Exception {
        List<Endpoint> all = endpoints();
        assertThat(all).extracting(Endpoint::name).containsAll(PUBLIC);
        for (Endpoint endpoint : all) {
            if (!PUBLIC.contains(endpoint.name())) {
                assertThat(statusOf(endpoint, null)).as(endpoint.name()).isEqualTo(401);
            }
        }
    }

    @Test
    void everyRestaurantEndpointChecksMembership() {
        for (Endpoint endpoint : endpoints()) {
            if (endpoint.path().startsWith("/api/v1/restaurants/{")) {
                PreAuthorize rule = AnnotatedElementUtils.findMergedAnnotation(
                        endpoint.handler().getMethod(), PreAuthorize.class);
                if (rule == null) {
                    rule = AnnotatedElementUtils.findMergedAnnotation(
                            endpoint.handler().getBeanType(), PreAuthorize.class);
                }
                assertThat(rule).as(endpoint.name()).isNotNull();
                assertThat(rule.value()).as(endpoint.name())
                        .matches("@restaurantAccess\\.is(Owner|Member)\\(#restaurantId\\)");
            }
        }
    }

    @Test
    void ownersCannotUseAdministratorEndpoints() throws Exception {
        Account owner = newOwner();
        for (Endpoint endpoint : endpoints()) {
            if (endpoint.path().startsWith("/api/v1/admin/")) {
                assertThat(statusOf(endpoint, owner)).as(endpoint.name()).isEqualTo(403);
            }
        }
    }

    private int statusOf(Endpoint endpoint, Account account) throws Exception {
        var request = request(endpoint.method(), endpoint.path().replaceAll("\\{[^}]+}", "1"))
                .with(r -> {
                    r.setRemoteAddr("endpoint-security-test");
                    return r;
                });
        if (account != null) {
            request.header("Authorization", "Bearer " + account.token());
        }
        return mvc.perform(request).andReturn().getResponse().getStatus();
    }
}
