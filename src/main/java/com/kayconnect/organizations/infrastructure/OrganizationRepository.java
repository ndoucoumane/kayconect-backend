package com.kayconnect.organizations.infrastructure;

import com.kayconnect.organizations.domain.Organization;
import com.kayconnect.organizations.domain.OrganizationStatus;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {

    boolean existsBySlug(String slug);

    /**
     * @param pattern motif LIKE en minuscules ({@code %fragment%}) du nom, de la raison sociale ou du slug, ou
     *                {@code null} ; préparé par l'appelant, car PostgreSQL ne sait pas typer un {@code null}
     *                passé à {@code concat}
     */
    @Query("""
            select o from Organization o
            where (:pattern is null or lower(o.name) like :pattern
                   or lower(coalesce(o.legalName, '')) like :pattern or o.slug like :pattern)
              and (:status is null or o.status = :status)
            """)
    Page<Organization> search(@Param("pattern") String pattern, @Param("status") OrganizationStatus status,
            Pageable pageable);
}
