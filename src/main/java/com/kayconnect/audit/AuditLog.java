package com.kayconnect.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.kayconnect.audit.domain.AuditEvent;
import com.kayconnect.audit.infrastructure.AuditEventRepository;
import com.kayconnect.common.security.CurrentUserProvider;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * API publique du module Audit : journalise une action dans la transaction de l'appelant. Les
 * enregistrements sont sérialisés (verrou PostgreSQL jusqu'à la fin de la transaction) pour que la chaîne
 * d'empreintes suive l'ordre d'insertion.
 */
@Service
public class AuditLog {

    private static final ObjectMapper JSON = new ObjectMapper()
            .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);

    private final AuditEventRepository repository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    AuditLog(AuditEventRepository repository, CurrentUserProvider currentUserProvider, Clock clock) {
        this.repository = repository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    /**
     * Journalise une action de l'utilisateur courant (ou du système, sans utilisateur authentifié).
     *
     * @param action         code stable de l'action (ex. {@code USER_SUSPENDED})
     * @param targetType     nature de l'objet visé (ex. {@code USER})
     * @param targetId       identifiant de l'objet visé, ou {@code null}
     * @param organizationId organisation concernée, ou {@code null}
     * @param details        informations utiles (motif, ancienne et nouvelle valeur) ; jamais de secret
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String action, String targetType, Object targetId, UUID organizationId,
            Map<String, ?> details) {
        repository.lockChain();
        String previousHash = repository.findLastHash().orElse(AuditEvent.GENESIS_HASH);
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        repository.saveAndFlush(new AuditEvent(UUID.randomUUID(), now, currentUserProvider.currentUserId().orElse(null),
                action, targetType, targetId == null ? null : targetId.toString(), organizationId, json(details),
                previousHash));
    }

    /** Journalise une action sans détail. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String action, String targetType, Object targetId, UUID organizationId) {
        record(action, targetType, targetId, organizationId, Map.of());
    }

    /**
     * Détails d'une entrée à partir de paires clé-valeur ; les valeurs nulles sont omises.
     */
    public static Map<String, Object> details(Object... keyValues) {
        if (keyValues.length % 2 != 0) {
            throw new IllegalArgumentException("Key-value pairs expected");
        }
        Map<String, Object> details = new TreeMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                details.put((String) keyValues[i], keyValues[i + 1].toString());
            }
        }
        return details;
    }

    private static String json(Map<String, ?> details) {
        try {
            return JSON.writeValueAsString(details == null ? Map.of() : new TreeMap<>(details));
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Audit details must be serializable", ex);
        }
    }
}
