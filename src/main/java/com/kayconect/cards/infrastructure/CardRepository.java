package com.kayconect.cards.infrastructure;

import com.kayconect.cards.domain.CardStatus;
import com.kayconect.cards.domain.DigitalCard;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CardRepository extends JpaRepository<DigitalCard, UUID> {

    Optional<DigitalCard> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    Optional<DigitalCard> findByPublicId(String publicId);

    Optional<DigitalCard> findByAlias(String alias);

    Optional<DigitalCard> findByOwnerUserIdAndPrimaryTrue(UUID ownerUserId);

    boolean existsByPublicId(String publicId);

    boolean existsByAlias(String alias);

    long countByOwnerUserIdAndStatusNot(UUID ownerUserId, CardStatus status);

    @Query("""
            select c from DigitalCard c
            where c.ownerUserId = :ownerUserId
              and (:status is null or c.status = :status)
              and (:profileId is null or c.profileId = :profileId)
            """)
    Page<DigitalCard> search(
            @Param("ownerUserId") UUID ownerUserId,
            @Param("status") CardStatus status,
            @Param("profileId") UUID profileId,
            Pageable pageable);

    /**
     * Verrou transactionnel PostgreSQL propre aux cartes d'un utilisateur : sérialise créations,
     * duplications et changements de carte principale.
     */
    @Query(value = "select count(*) from (select pg_advisory_xact_lock(hashtextextended('cards:' || cast(:ownerUserId as text), 0))) l",
            nativeQuery = true)
    long lockOwner(@Param("ownerUserId") UUID ownerUserId);
}
