package com.kayconnect.sharing.infrastructure;

import com.kayconnect.sharing.domain.CardQrCode;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CardQrCodeRepository extends JpaRepository<CardQrCode, UUID> {

    Optional<CardQrCode> findByCardId(UUID cardId);
}
