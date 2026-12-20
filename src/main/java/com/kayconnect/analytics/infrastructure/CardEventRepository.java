package com.kayconnect.analytics.infrastructure;

import com.kayconnect.analytics.EventType;
import com.kayconnect.analytics.domain.CardEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CardEventRepository extends JpaRepository<CardEvent, UUID> {

    boolean existsByCardIdAndTypeAndVisitorHashAndOccurredAtAfter(UUID cardId, EventType type, String visitorHash,
            Instant since);

    long countByVisitorHashAndOccurredAtAfter(String visitorHash, Instant since);
}
