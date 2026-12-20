package com.kayconnect.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.kayconnect.support.ApiIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Audit des autorisations : chaque endpoint de l'API est appelé sans authentification. Hormis la liste
 * explicite des endpoints publics, tous doivent répondre 401 ; un nouvel endpoint public doit donc être
 * ajouté ici délibérément.
 */
class EndpointSecurityIT extends ApiIntegrationTest {

    /** Endpoints publics assumés (méthode et motif). */
    private static final Set<String> PUBLIC = Set.of(
            "POST /api/v1/auth/register", "POST /api/v1/auth/login", "POST /api/v1/auth/refresh",
            "POST /api/v1/auth/logout", "POST /api/v1/auth/verify-email", "POST /api/v1/auth/resend-verification",
            "POST /api/v1/auth/forgot-password", "POST /api/v1/auth/reset-password",
            "GET /p/{publicId}", "GET /c/{alias}",
            "GET /api/v1/public/cards/{publicId}", "GET /api/v1/public/cards/alias/{alias}",
            "GET /api/v1/public/cards/{publicId}/vcard", "POST /api/v1/public/cards/{publicId}/events",
            "POST /api/v1/public/cards/{publicId}/contact-requests", "GET /api/v1/public/plans",
            "GET /api/v1/public/card-products",
            "GET /api/v1/public/delivery-zones", "POST /api/v1/public/payments/{provider}/notifications");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void everyNonPublicEndpointRequiresAuthentication() throws Exception {
        List<String> exposed = new ArrayList<>();
        int checked = 0;
        for (var entry : handlerMapping.getHandlerMethods().entrySet()) {
            var info = entry.getKey();
            if (info.getPathPatternsCondition() == null) {
                continue;
            }
            for (String pattern : info.getPathPatternsCondition().getPatternValues()) {
                if (!pattern.startsWith("/api/") && !pattern.startsWith("/p/") && !pattern.startsWith("/c/")) {
                    continue;
                }
                Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
                for (RequestMethod method : methods.isEmpty() ? Set.of(RequestMethod.GET) : methods) {
                    String key = method + " " + pattern;
                    if (PUBLIC.contains(key)) {
                        continue;
                    }
                    int status = mockMvc.perform(request(HttpMethod.valueOf(method.name()), concrete(pattern))
                                    .contentType(MediaType.APPLICATION_JSON).content("{}"))
                            .andReturn().getResponse().getStatus();
                    checked++;
                    if (status != 401) {
                        exposed.add(key + " -> " + status);
                    }
                }
            }
        }
        assertThat(checked).as("endpoints protégés vérifiés").isGreaterThan(150);
        assertThat(exposed).isEmpty();
    }

    @Test
    void everyDeclaredPublicEndpointExists() {
        List<String> mapped = new ArrayList<>();
        handlerMapping.getHandlerMethods().keySet().forEach(info -> {
            if (info.getPathPatternsCondition() != null) {
                info.getPathPatternsCondition().getPatternValues().forEach(pattern ->
                        info.getMethodsCondition().getMethods().forEach(method -> mapped.add(method + " " + pattern)));
            }
        });
        assertThat(mapped).containsAll(PUBLIC);
    }

    private static String concrete(String pattern) {
        return pattern.replaceAll("\\{[^}]*(?i:id)}", UUID.randomUUID().toString()).replaceAll("\\{[^}]+}", "x");
    }
}
