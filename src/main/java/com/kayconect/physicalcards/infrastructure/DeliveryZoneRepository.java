package com.kayconect.physicalcards.infrastructure;

import com.kayconect.physicalcards.domain.DeliveryZone;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryZoneRepository extends JpaRepository<DeliveryZone, UUID> {

    List<DeliveryZone> findByAvailableTrueOrderByDisplayOrderAscCodeAsc();

    List<DeliveryZone> findAllByOrderByDisplayOrderAscCodeAsc();

    Optional<DeliveryZone> findByCode(String code);

    boolean existsByCode(String code);
}
