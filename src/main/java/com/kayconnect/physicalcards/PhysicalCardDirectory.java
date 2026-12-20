package com.kayconnect.physicalcards;

import com.kayconnect.physicalcards.infrastructure.PhysicalCardRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API publique du module PhysicalCards, en lecture seule.
 */
@Service
@Transactional(readOnly = true)
public class PhysicalCardDirectory {

    private final PhysicalCardRepository physicalCardRepository;

    PhysicalCardDirectory(PhysicalCardRepository physicalCardRepository) {
        this.physicalCardRepository = physicalCardRepository;
    }

    /** Carte physique par identifiant, sans contrôle d'accès (l'appelant vérifie celui de la carte numérique). */
    public Optional<PhysicalCardReference> find(UUID physicalCardId) {
        return physicalCardRepository.findById(physicalCardId).map(PhysicalCardReference::of);
    }
}
