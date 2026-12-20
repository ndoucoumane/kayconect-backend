package com.kayconnect.core.config;

import com.kayconnect.common.persistence.DatabaseClock;
import com.kayconnect.common.security.CurrentUserProvider;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Active l'audit JPA : dates de création/modification et auteur (utilisateur authentifié, s'il existe).
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware", dateTimeProviderRef = "auditingDateTimeProvider")
public class JpaAuditingConfig {

    @Bean
    AuditorAware<UUID> auditorAware(CurrentUserProvider currentUserProvider) {
        return currentUserProvider::currentUserId;
    }

    @Bean
    DateTimeProvider auditingDateTimeProvider() {
        return () -> Optional.of(DatabaseClock.now());
    }
}
