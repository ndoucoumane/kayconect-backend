package com.kayconnect.subscriptions.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.subscriptions.domain.Plan;
import com.kayconnect.subscriptions.domain.PlanScope;
import com.kayconnect.subscriptions.infrastructure.PlanRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Catalogue des offres : consultation publique des offres disponibles, administration (SUPER_ADMIN)
 * des libellés, limites et tarifs. Une modification s'applique aussitôt aux droits des abonnés ; le
 * montant des commandes déjà passées ne change pas.
 */
@Service
@Transactional(readOnly = true)
public class PlanCatalogService {

    private final PlanRepository planRepository;
    private final AuthorizationService authorizationService;
    private final AuditLog auditLog;

    PlanCatalogService(PlanRepository planRepository, AuthorizationService authorizationService, AuditLog auditLog) {
        this.auditLog = auditLog;
        this.planRepository = planRepository;
        this.authorizationService = authorizationService;
    }

    /** Offres disponibles (sans authentification), éventuellement d'un seul périmètre. */
    public List<Plan> available(PlanScope scope) {
        return planRepository.findByAvailableTrueOrderByScopeAscDisplayOrderAscCodeAsc().stream()
                .filter(plan -> scope == null || plan.getScope() == scope)
                .toList();
    }

    public List<Plan> listAll() {
        authorizationService.platformContext();
        return planRepository.findAllByOrderByScopeAscDisplayOrderAscCodeAsc();
    }

    @Transactional
    public Plan update(String code, Plan.Settings settings) {
        authorizationService.platformContext();
        Plan plan = planRepository.findByCode(code).orElseThrow(SubscriptionService::planNotFound);
        plan.update(settings);
        Plan saved = planRepository.saveAndFlush(plan);
        auditLog.record("PLAN_UPDATED", "PLAN", code, null, AuditLog.details("name", settings.name(),
                "monthlyPrice", settings.monthlyPrice(), "yearlyPrice", settings.yearlyPrice(),
                "available", settings.available()));
        return saved;
    }
}
