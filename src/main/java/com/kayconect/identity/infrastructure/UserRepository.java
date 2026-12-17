package com.kayconect.identity.infrastructure;

import com.kayconect.identity.PlatformRole;
import com.kayconect.identity.UserStatus;
import com.kayconect.identity.domain.User;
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
     * @param query fragment (minuscules) de l'email, du prénom ou du nom, ou {@code null}
     */
    @Query("""
            select u from User u
            where (:query is null or lower(u.email) like concat('%', :query, '%')
                   or lower(u.firstName) like concat('%', :query, '%') or lower(u.lastName) like concat('%', :query, '%'))
              and (:status is null or u.status = :status)
              and (:platformRole is null or u.platformRole = :platformRole)
            """)
    Page<User> search(@Param("query") String query, @Param("status") UserStatus status,
            @Param("platformRole") PlatformRole platformRole, Pageable pageable);

    /** Verrouille les administrateurs actifs de la plateforme (au moins un doit subsister). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select u from User u
            where u.platformRole = com.kayconect.identity.PlatformRole.SUPER_ADMIN
              and u.status = com.kayconect.identity.UserStatus.ACTIVE
            """)
    List<User> lockActiveSuperAdmins();
}
