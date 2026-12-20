package com.kayconnect.physicalcards.infrastructure;

import com.kayconnect.physicalcards.domain.CardProduct;
import jakarta.persistence.LockModeType;
import java.util.Collection;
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

    /** Verrouille le support pour modifier son stock ou ses réglages. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from CardProduct p where p.code = :code")
    Optional<CardProduct> findLockedByCode(@Param("code") String code);

    /** Verrouille les supports dans l'ordre de leurs identifiants (sans interblocage entre commandes). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from CardProduct p where p.id in :ids order by p.id")
    List<CardProduct> findLockedByIdIn(@Param("ids") Collection<UUID> ids);
}
