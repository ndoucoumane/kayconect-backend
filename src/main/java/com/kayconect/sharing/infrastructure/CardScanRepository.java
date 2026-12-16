package com.kayconect.sharing.infrastructure;

import com.kayconect.sharing.domain.CardScan;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CardScanRepository extends JpaRepository<CardScan, UUID> {

    boolean existsByCardIdAndVisitorHashAndOccurredAtAfter(UUID cardId, String visitorHash, Instant since);
}
