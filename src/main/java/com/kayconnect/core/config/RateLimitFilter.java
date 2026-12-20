package com.kayconnect.core.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.kayconnect.common.security.AuthenticatedUser;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limitation de débit de l'API (seaux à jetons Bucket4j, en mémoire, par instance) : endpoints
 * d'authentification par IP, requêtes anonymes par IP, requêtes authentifiées par utilisateur. Au-delà :
 * 429 au format RFC 9457 avec {@code Retry-After}. Les notifications signées des prestataires de paiement
 * et la supervision ne sont pas limitées. Derrière le reverse proxy, l'IP est celle du client
 * ({@code X-Forwarded-For} accepté des seuls proxys internes).
 */
class RateLimitFilter extends OncePerRequestFilter {

    private static final String AUTH_PATH = "/api/v1/auth/";
    private static final long MAX_TRACKED_CLIENTS = 200_000;

    private final HttpSecurityProperties.RateLimit limits;
    private final ObjectMapper objectMapper;
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
            .expireAfterAccess(Duration.ofMinutes(30))
            .maximumSize(MAX_TRACKED_CLIENTS)
            .build();

    RateLimitFilter(HttpSecurityProperties.RateLimit limits, ObjectMapper objectMapper) {
        this.limits = limits;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !limits.enabled() || path.startsWith("/actuator/")
                || (path.startsWith("/api/v1/public/payments/") && path.endsWith("/notifications"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key;
        HttpSecurityProperties.Limit limit;
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (request.getRequestURI().startsWith(AUTH_PATH) && "POST".equals(request.getMethod())) {
            key = "auth:" + request.getRemoteAddr();
            limit = limits.authentication();
        } else if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            key = "user:" + user.userId();
            limit = limits.authenticated();
        } else {
            key = "ip:" + request.getRemoteAddr();
            limit = limits.anonymous();
        }
        ConsumptionProbe probe = buckets.get(key, ignored -> newBucket(limit)).tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            response.setHeader("X-RateLimit-Remaining", String.valueOf(probe.getRemainingTokens()));
            chain.doFilter(request, response);
            return;
        }
        long retryAfter = Math.max(1, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                "Trop de requêtes : réessayez dans " + retryAfter + " seconde(s).");
        problem.setTitle(HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase());
        problem.setProperty("code", "RATE_LIMIT_EXCEEDED");
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }

    private static Bucket newBucket(HttpSecurityProperties.Limit limit) {
        return Bucket.builder()
                .addLimit(Bandwidth.builder().capacity(limit.requests())
                        .refillGreedy(limit.requests(), limit.period()).build())
                .build();
    }
}
