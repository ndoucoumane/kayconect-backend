package com.kayconnect.audit.application;

import com.kayconnect.audit.domain.AuditEvent;
import com.kayconnect.audit.infrastructure.AuditEventRepository;
import com.kayconnect.authorization.AuthorizationService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultation et vérification du journal d'audit (SUPER_ADMIN).
 */
@Service
@Transactional(readOnly = true)
public class AuditQueryService {

    private static final int VERIFICATION_BATCH = 1000;
    private static final Instant NO_LOWER_BOUND = Instant.parse("1970-01-01T00:00:00Z");
    private static final Instant NO_UPPER_BOUND = Instant.parse("9999-12-31T00:00:00Z");

    private final AuditEventRepository repository;
    private final AuthorizationService authorizationService;

    AuditQueryService(AuditEventRepository repository, AuthorizationService authorizationService) {
        this.repository = repository;
        this.authorizationService = authorizationService;
    }

    public record Filter(UUID actorId, String action, String targetType, String targetId, UUID organizationId,
            Instant from, Instant to) {
    }

    public Page<AuditEvent> search(Filter filter, Pageable pageable) {
        authorizationService.platformContext();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "sequence"));
        return repository.search(filter.actorId(), filter.action(), filter.targetType(), filter.targetId(),
                filter.organizationId(), filter.from() == null ? NO_LOWER_BOUND : filter.from(),
                filter.to() == null ? NO_UPPER_BOUND : filter.to(), sorted);
    }

    /**
     * Résultat de la vérification de la chaîne.
     *
     * @param firstInvalidSequence première entrée dont l'empreinte ou le chaînage ne correspond pas, sinon
     *                             {@code null}
     * @param lastHash             empreinte de la dernière entrée, à conserver hors de la base pour détecter
     *                             une suppression des dernières entrées
     */
    public record Verification(long checkedEntries, boolean valid, Long firstInvalidSequence, String lastHash) {
    }

    /** Recalcule chaque empreinte et vérifie qu'elle est chaînée à la précédente. */
    public Verification verify() {
        authorizationService.platformContext();
        String expectedPrevious = AuditEvent.GENESIS_HASH;
        long checked = 0;
        long after = 0;
        while (true) {
            List<AuditEvent> batch = repository.findChainAfter(after, PageRequest.of(0, VERIFICATION_BATCH));
            if (batch.isEmpty()) {
                return new Verification(checked, true, null, expectedPrevious);
            }
            for (AuditEvent event : batch) {
                checked++;
                if (!event.getPreviousHash().equals(expectedPrevious) || !event.getHash().equals(event.computeHash())) {
                    return new Verification(checked, false, event.getSequence(), null);
                }
                expectedPrevious = event.getHash();
                after = event.getSequence();
            }
        }
    }
}
