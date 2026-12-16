package com.kayconect.design.infrastructure;

import com.kayconect.design.domain.OrganizationDesign;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrganizationDesignRepository extends JpaRepository<OrganizationDesign, UUID> {

    Optional<OrganizationDesign> findByOrganizationId(UUID organizationId);
}
