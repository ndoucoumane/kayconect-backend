package com.kayconnect.nfc.infrastructure;

import com.kayconnect.nfc.domain.ChipStatus;
import com.kayconnect.nfc.domain.NfcChip;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NfcChipRepository extends JpaRepository<NfcChip, UUID> {

    boolean existsByUidAndStatus(String uid, ChipStatus status);

    boolean existsByPhysicalCardIdAndStatus(UUID physicalCardId, ChipStatus status);

    List<NfcChip> findByUidOrderByAssociatedAtDesc(String uid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from NfcChip c where c.id = :id")
    Optional<NfcChip> findLockedById(@Param("id") UUID id);

    @Query("""
            select c from NfcChip c
            where c.userId = :userId and (:digitalCardId is null or c.digitalCardId = :digitalCardId)
            """)
    Page<NfcChip> findPersonal(@Param("userId") UUID userId, @Param("digitalCardId") UUID digitalCardId,
            Pageable pageable);

    @Query("""
            select c from NfcChip c
            where c.organizationId = :organizationId
              and (:digitalCardId is null or c.digitalCardId = :digitalCardId)
            """)
    Page<NfcChip> findByOrganization(@Param("organizationId") UUID organizationId,
            @Param("digitalCardId") UUID digitalCardId, Pageable pageable);
}
