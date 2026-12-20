package com.kayconnect.cards.infrastructure;

import com.kayconnect.cards.domain.CardStatus;
import com.kayconnect.cards.domain.DigitalCard;
import java.util.List;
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

    long countByOwnerOrganizationIdAndStatusNot(UUID ownerOrganizationId, CardStatus status);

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

    @Query("""
            select c from DigitalCard c
            where c.ownerOrganizationId = :organizationId
              and (:status is null or c.status = :status)
              and (:holderUserId is null or c.holderUserId = :holderUserId)
            """)
    Page<DigitalCard> searchOrganization(
            @Param("organizationId") UUID organizationId,
            @Param("status") CardStatus status,
            @Param("holderUserId") UUID holderUserId,
            Pageable pageable);

    Page<DigitalCard> findByHolderUserId(UUID holderUserId, Pageable pageable);

    List<DigitalCard> findByOwnerOrganizationIdOrderByCreatedAtAsc(UUID organizationId);

    List<DigitalCard> findByOwnerOrganizationIdAndHolderUserId(UUID organizationId, UUID holderUserId);

    /**
     * Verrou transactionnel PostgreSQL propre aux cartes d'un utilisateur ou d'une organisation :
     * sérialise créations, duplications et changements de carte principale.
     */
    @Query(value = "select count(*) from (select pg_advisory_xact_lock(hashtextextended('cards:' || cast(:ownerId as text), 0))) l",
            nativeQuery = true)
    long lockOwner(@Param("ownerId") UUID ownerId);

    /**
     * Recherche (administration).
     *
     * @param query identifiant public exact ou alias exact, ou {@code null}
     */
    @Query("""
            select c from DigitalCard c
            where (:query is null or c.publicId = :query or c.alias = :query)
              and (:status is null or c.status = :status)
              and (:ownerUserId is null or c.ownerUserId = :ownerUserId)
              and (:organizationId is null or c.ownerOrganizationId = :organizationId)
            """)
    Page<DigitalCard> searchPlatform(@Param("query") String query, @Param("status") CardStatus status,
            @Param("ownerUserId") UUID ownerUserId, @Param("organizationId") UUID organizationId, Pageable pageable);
}
