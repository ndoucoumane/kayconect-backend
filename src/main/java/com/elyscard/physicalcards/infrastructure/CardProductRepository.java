package com.elyscard.physicalcards.infrastructure;

import com.elyscard.physicalcards.domain.CardProduct;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CardProductRepository extends JpaRepository<CardProduct, UUID> {

    List<CardProduct> findByAvailableTrueOrderByDisplayOrderAscCodeAsc();

    List<CardProduct> findAllByOrderByDisplayOrderAscCodeAsc();

    Optional<CardProduct> findByCode(String code);

    boolean existsByCode(String code);

    /** Verrouille le support pour modifier ses réglages. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from CardProduct p where p.code = :code")
    Optional<CardProduct> findLockedByCode(@Param("code") String code);
}
