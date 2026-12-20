package com.kayconnect.memberships.infrastructure;

import com.kayconnect.memberships.domain.OrganizationUnit;
import com.kayconnect.memberships.domain.UnitType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationUnitRepository extends JpaRepository<OrganizationUnit, UUID> {

    Optional<OrganizationUnit> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<OrganizationUnit> findByOrganizationIdOrderByTypeAscNameAsc(UUID organizationId);

    List<OrganizationUnit> findByOrganizationIdAndIdIn(UUID organizationId, Collection<UUID> ids);

    boolean existsByParentId(UUID parentId);

    @Query("""
            select count(u) > 0 from OrganizationUnit u
            where u.organizationId = :organizationId and u.type = :type and lower(u.name) = lower(:name)
              and (:excludedId is null or u.id <> :excludedId)
            """)
    boolean nameTaken(@Param("organizationId") UUID organizationId, @Param("type") UnitType type,
            @Param("name") String name, @Param("excludedId") UUID excludedId);
}
