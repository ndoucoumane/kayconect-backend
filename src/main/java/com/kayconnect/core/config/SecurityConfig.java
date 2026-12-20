package com.kayconnect.core.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Configuration de sécurité (secure by default).
 *
 * <p>API stateless authentifiée par JWT Bearer (resource server). Seuls la santé, la documentation
 * les endpoints d'authentification et la consultation publique des cartes ({@code GET /api/v1/public/**},
 * {@code GET /p/*}, {@code GET /c/*}) sont publics ;
 * toute autre requête exige un access token
 * valide dont la session est active.
 *
 * <p>Durcissement : CORS limité aux origines du frontend, en-têtes de sécurité (HSTS sur HTTPS, CSP
 * stricte hors documentation, anti-cadre, sans référent), limitation de débit ({@link RateLimitFilter}).
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(HttpSecurityProperties.class)
public class SecurityConfig {

    static final String[] PUBLIC_ENDPOINTS = {
        "/actuator/health",
        "/actuator/health/**",
        "/actuator/info",
        "/actuator/prometheus",
        "/v3/api-docs",
        "/v3/api-docs/**",
        "/swagger-ui.html",
        "/swagger-ui/**"
    };

    static final String PUBLIC_AUTH_ENDPOINTS = "/api/v1/auth/**";

    /** Consultation publique des cartes (QR Code, NFC, lien partagé) : lecture seule. */
    static final String PUBLIC_READ_ENDPOINTS = "/api/v1/public/**";

    /** Formulaire public d'échange de coordonnées d'une carte (consentement et limitation par IP). */
    static final String PUBLIC_CONTACT_REQUESTS = "/api/v1/public/cards/*/contact-requests";

    /** Actions des visiteurs (clics, partages) pour les statistiques ; limitées par visiteur. */
    static final String PUBLIC_CARD_EVENTS = "/api/v1/public/cards/*/events";

    /** Notifications des prestataires de paiement ; authentifiées par leur signature. */
    static final String PUBLIC_PAYMENT_NOTIFICATIONS = "/api/v1/public/payments/*/notifications";

    /** URLs permanentes des cartes (QR Code, NFC, partage) : enregistrement puis redirection. */
    static final String[] PUBLIC_CARD_URLS = {"/p/*", "/c/*"};

    /** Documentation interactive : seule page servie avec scripts et styles (désactivée en production). */
    private static final String DOCUMENTATION_PATHS = "/swagger-ui";

    /** API JSON : aucune ressource active, jamais affichée dans un cadre. */
    static final String API_CONTENT_SECURITY_POLICY = "default-src 'none'; frame-ancestors 'none'; base-uri 'none'";

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter,
            ObjectMapper objectMapper,
            HttpSecurityProperties properties) throws Exception {
        ProblemDetailSecurityHandler problemHandler = new ProblemDetailSecurityHandler(objectMapper);
        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource(properties)))
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(frame -> frame.deny())
                        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
                        .permissionsPolicyHeader(permissions -> permissions
                                .policy("camera=(), microphone=(), geolocation=(), payment=()"))
                        .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(
                                request -> !request.getRequestURI().startsWith(DOCUMENTATION_PATHS),
                                new StaticHeadersWriter("Content-Security-Policy", API_CONTENT_SECURITY_POLICY))))
                .addFilterAfter(new RateLimitFilter(properties.rateLimit(), objectMapper),
                        BearerTokenAuthenticationFilter.class)
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable())
                .requestCache(cache -> cache.disable())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(problemHandler)
                        .accessDeniedHandler(problemHandler))
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .authenticationEntryPoint(problemHandler)
                        .accessDeniedHandler(problemHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_AUTH_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_READ_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_CARD_URLS).permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_CONTACT_REQUESTS, PUBLIC_CARD_EVENTS,
                                PUBLIC_PAYMENT_NOTIFICATIONS).permitAll()
                        .anyRequest().authenticated())
                .build();
    }

    /**
     * CORS : seules les origines du frontend appellent l'API depuis un navigateur. Authentification par
     * en-tête {@code Authorization} : aucun cookie, donc pas d'identifiants CORS.
     */
    private static CorsConfigurationSource corsConfigurationSource(HttpSecurityProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.corsAllowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "Accept-Language"));
        configuration.setExposedHeaders(List.of("Content-Disposition", "Retry-After", "X-RateLimit-Remaining"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
