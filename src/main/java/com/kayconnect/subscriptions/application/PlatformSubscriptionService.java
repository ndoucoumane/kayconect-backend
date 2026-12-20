package com.kayconnect.subscriptions.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.subscriptions.domain.Plan;
import com.kayconnect.subscriptions.domain.Subscription;
import com.kayconnect.subscriptions.domain.SubscriptionStatus;
import com.kayconnect.subscriptions.infrastructure.PlanRepository;
import com.kayconnect.subscriptions.infrastructure.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vue d'ensemble des abonnements pour l'administration KayConnect (SUPER_ADMIN).
 */
@Service
@Transactional(readOnly = true)
public class PlatformSubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;
    private final AuthorizationService authorizationService;
    private final BillingProperties properties;
    private final Clock clock;

    PlatformSubscriptionService(SubscriptionRepository subscriptionRepository, PlanRepository planRepository,
            AuthorizationService authorizationService, BillingProperties properties, Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.authorizationService = authorizationService;
        this.properties = properties;
        this.clock = clock;
    }

    public record PlatformSubscription(Subscription subscription, Plan plan, SubscriptionStatus status,
            Instant accessEnd) {
    }

    /**
     * @param planCode offre, ou {@code null}
     * @param status   statut déduit des dates, ou {@code null}
     */
    public Page<PlatformSubscription> search(String planCode, SubscriptionStatus status, Pageable pageable) {
        authorizationService.platformContext();
        Map<UUID, Plan> plans = planRepository.findAll().stream().collect(Collectors.toMap(Plan::getId, Function.identity()));
        UUID planId = null;
        if (planCode != null) {
            planId = plans.values().stream().filter(plan -> plan.getCode().equals(planCode)).map(Plan::getId).findFirst()
                    .orElseThrow(SubscriptionService::planNotFound);
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "currentPeriodEnd"));
        return subscriptionRepository.searchPlatform(planId, status == null ? null : status.name(), now,
                        now.minus(properties.gracePeriod()), sorted)
                .map(subscription -> new PlatformSubscription(subscription, plans.get(subscription.getPlanId()),
                        subscription.statusAt(now, properties.gracePeriod()),
                        subscription.accessEnd(properties.gracePeriod())));
    }
}
