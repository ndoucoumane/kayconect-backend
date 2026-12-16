package com.kayconect.analytics.infrastructure;

import com.kayconect.analytics.EventType;
import com.kayconect.analytics.domain.CardEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CardEventRepository extends JpaRepository<CardEvent, UUID> {

    boolean existsByCardIdAndTypeAndVisitorHashAndOccurredAtAfter(UUID cardId, EventType type, String visitorHash,
            Instant since);

    long countByVisitorHashAndOccurredAtAfter(String visitorHash, Instant since);
}
