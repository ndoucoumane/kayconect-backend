package com.elyscard.design.infrastructure;

import com.elyscard.design.domain.CardDesign;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CardDesignRepository extends JpaRepository<CardDesign, UUID> {

    Optional<CardDesign> findByCardId(UUID cardId);
}
