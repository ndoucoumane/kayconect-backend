package com.kayconnect.design.infrastructure;

import com.kayconnect.design.domain.DesignTemplateVersion;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DesignTemplateVersionRepository extends JpaRepository<DesignTemplateVersion, UUID> {

    Optional<DesignTemplateVersion> findByTemplateIdAndVersionNumber(UUID templateId, int versionNumber);

    /** Dernières versions de plusieurs modèles, en une requête. */
    @Query("""
            select v from DesignTemplateVersion v, DesignTemplate t
            where v.templateId = t.id and v.versionNumber = t.latestVersion and t.id in :templateIds
            """)
    List<DesignTemplateVersion> findLatestOf(@Param("templateIds") Collection<UUID> templateIds);
}
