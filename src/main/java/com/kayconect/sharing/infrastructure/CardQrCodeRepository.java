package com.kayconect.sharing.infrastructure;

import com.kayconect.sharing.domain.CardQrCode;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CardQrCodeRepository extends JpaRepository<CardQrCode, UUID> {

    Optional<CardQrCode> findByCardId(UUID cardId);
}
