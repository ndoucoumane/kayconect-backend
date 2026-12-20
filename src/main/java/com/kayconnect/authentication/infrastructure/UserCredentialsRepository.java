package com.kayconnect.authentication.infrastructure;

import com.kayconnect.authentication.domain.UserCredentials;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserCredentialsRepository extends JpaRepository<UserCredentials, UUID> {

    Optional<UserCredentials> findByUserId(UUID userId);

    /** Sérialise les tentatives de connexion concurrentes sur un même compte (compteur d'échecs). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from UserCredentials c where c.userId = :userId")
    Optional<UserCredentials> lockByUserId(@Param("userId") UUID userId);
}
