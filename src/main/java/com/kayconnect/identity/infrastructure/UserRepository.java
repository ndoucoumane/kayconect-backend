package com.kayconnect.identity.infrastructure;

import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.domain.User;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String normalizedEmail);

    boolean existsByEmail(String normalizedEmail);

    /**
     * @param pattern motif LIKE en minuscules ({@code %fragment%}) de l'email, du prénom ou du nom, ou
     *                {@code null} ; préparé par l'appelant, car PostgreSQL ne sait pas typer un {@code null}
     *                passé à {@code concat}
     */
    @Query("""
            select u from User u
            where (:pattern is null or lower(u.email) like :pattern
                   or lower(u.firstName) like :pattern or lower(u.lastName) like :pattern)
              and (:status is null or u.status = :status)
              and (:platformRole is null or u.platformRole = :platformRole)
            """)
    Page<User> search(@Param("pattern") String pattern, @Param("status") UserStatus status,
            @Param("platformRole") PlatformRole platformRole, Pageable pageable);

    /** Verrouille les administrateurs actifs de la plateforme (au moins un doit subsister). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select u from User u
            where u.platformRole = com.kayconnect.identity.PlatformRole.SUPER_ADMIN
              and u.status = com.kayconnect.identity.UserStatus.ACTIVE
            """)
    List<User> lockActiveSuperAdmins();
}
