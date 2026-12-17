package com.kayconect.organizations.infrastructure;

import com.kayconect.organizations.domain.Organization;
import com.kayconect.organizations.domain.OrganizationStatus;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {

    boolean existsBySlug(String slug);

    /**
     * @param query fragment (minuscules) du nom, de la raison sociale ou du slug, ou {@code null}
     */
    @Query("""
            select o from Organization o
            where (:query is null or lower(o.name) like concat('%', :query, '%')
                   or lower(coalesce(o.legalName, '')) like concat('%', :query, '%') or o.slug like concat('%', :query, '%'))
              and (:status is null or o.status = :status)
            """)
    Page<Organization> search(@Param("query") String query, @Param("status") OrganizationStatus status,
            Pageable pageable);
}
