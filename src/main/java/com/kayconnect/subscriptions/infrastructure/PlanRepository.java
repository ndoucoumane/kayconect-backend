package com.kayconnect.subscriptions.infrastructure;

import com.kayconnect.subscriptions.domain.Plan;
import com.kayconnect.subscriptions.domain.PlanScope;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRepository extends JpaRepository<Plan, UUID> {

    Optional<Plan> findByCode(String code);

    Optional<Plan> findByScopeAndFreeTrue(PlanScope scope);

    List<Plan> findAllByOrderByScopeAscDisplayOrderAscCodeAsc();

    List<Plan> findByAvailableTrueOrderByScopeAscDisplayOrderAscCodeAsc();
}
