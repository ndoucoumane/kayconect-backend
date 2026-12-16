package com.kayconect.core.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Configuration de sécurité (secure by default).
 *
 * <p>API stateless authentifiée par JWT Bearer (resource server). Seuls la santé, la documentation
 * les endpoints d'authentification et la consultation publique des cartes ({@code GET /api/v1/public/**},
 * {@code GET /p/*}, {@code GET /c/*}) sont publics ;
 * toute autre requête exige un access token
 * valide dont la session est active.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    static final String[] PUBLIC_ENDPOINTS = {
        "/actuator/health",
        "/actuator/health/**",
        "/actuator/info",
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

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter,
            ObjectMapper objectMapper) throws Exception {
        ProblemDetailSecurityHandler problemHandler = new ProblemDetailSecurityHandler(objectMapper);
        return http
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
}
