package com.kayconect.design.infrastructure;

import com.kayconect.design.domain.DesignTemplate;
import com.kayconect.design.domain.TemplateStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DesignTemplateRepository extends JpaRepository<DesignTemplate, UUID> {

    Optional<DesignTemplate> findByKey(String key);

    boolean existsByKey(String key);

    List<DesignTemplate> findByStatusOrderByDisplayOrderAscNameAsc(TemplateStatus status);

    List<DesignTemplate> findAllByOrderByDisplayOrderAscNameAsc();

    List<DesignTemplate> findByIdIn(Collection<UUID> ids);
}
