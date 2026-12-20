package com.kayconnect.authentication.infrastructure;

import com.kayconnect.authentication.domain.OneTimeToken;
import com.kayconnect.authentication.domain.OneTimeTokenPurpose;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OneTimeTokenRepository extends JpaRepository<OneTimeToken, UUID> {

    /** Verrouille le token pour qu'il ne puisse être consommé qu'une seule fois, même en concurrence. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from OneTimeToken t where t.tokenHash = :tokenHash and t.purpose = :purpose")
    Optional<OneTimeToken> lockByHashAndPurpose(
            @Param("tokenHash") String tokenHash, @Param("purpose") OneTimeTokenPurpose purpose);

    @Query("""
            select t from OneTimeToken t
            where t.userId = :userId and t.purpose = :purpose and t.consumedAt is null and t.revokedAt is null
            """)
    List<OneTimeToken> findPending(@Param("userId") UUID userId, @Param("purpose") OneTimeTokenPurpose purpose);
}
