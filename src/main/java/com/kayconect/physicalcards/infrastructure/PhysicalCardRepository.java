package com.kayconect.physicalcards.infrastructure;

import com.kayconect.physicalcards.domain.PhysicalCard;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PhysicalCardRepository extends JpaRepository<PhysicalCard, UUID> {

    boolean existsBySerialNumber(String serialNumber);

    List<PhysicalCard> findByOrderIdOrderByItemPositionAscSerialNumberAsc(UUID orderId);

    Page<PhysicalCard> findByUserId(UUID userId, Pageable pageable);

    Page<PhysicalCard> findByOrganizationId(UUID organizationId, Pageable pageable);
}
