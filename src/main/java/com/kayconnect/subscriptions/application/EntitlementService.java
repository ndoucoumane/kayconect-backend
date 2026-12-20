package com.kayconnect.subscriptions.application;

import com.kayconnect.analytics.AnalyticsHistoryPolicy;
import com.kayconnect.cards.CardQuotaPolicy;
import com.kayconnect.design.TemplateAccessPolicy;
import com.kayconnect.memberships.SeatPolicy;
import com.kayconnect.profiles.ProfileQuotaPolicy;
import com.kayconnect.subscriptions.domain.BillingSubject;
import com.kayconnect.subscriptions.domain.Plan;
import com.kayconnect.subscriptions.domain.Subscription;
import com.kayconnect.subscriptions.domain.SubscriptionStatus;
import com.kayconnect.subscriptions.infrastructure.PlanRepository;
import com.kayconnect.subscriptions.infrastructure.SubscriptionRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Résolution des droits d'un utilisateur ou d'une organisation, et implémentation des ports de
 * limites déclarés par les autres modules.
 *
 * <p>Les limites ne s'appliquent qu'aux créations : après un passage à une offre inférieure, rien
 * n'est supprimé, mais aucune nouvelle ressource ne peut être créée au-delà de la nouvelle limite.
 */
@Service
@Transactional(readOnly = true)
public class EntitlementService
        implements CardQuotaPolicy, ProfileQuotaPolicy, TemplateAccessPolicy, SeatPolicy, AnalyticsHistoryPolicy {

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;
    private final BillingProperties properties;
    private final Clock clock;

    EntitlementService(SubscriptionRepository subscriptionRepository, PlanRepository planRepository,
            BillingProperties properties, Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.properties = properties;
        this.clock = clock;
    }

    public Entitlements of(BillingSubject subject) {
        Optional<Subscription> subscription = subject.userId() != null
                ? subscriptionRepository.findByUserId(subject.userId())
                : subscriptionRepository.findByOrganizationId(subject.organizationId());
        if (subscription.isPresent()) {
            SubscriptionStatus status = subscription.get().statusAt(clock.instant(), properties.gracePeriod());
            if (status != SubscriptionStatus.EXPIRED) {
                Plan plan = planRepository.findById(subscription.get().getPlanId()).orElseThrow();
                return new Entitlements(plan, subscription.get().getSeats(), subscription.get(), status);
            }
        }
        return new Entitlements(freePlan(subject), 1, null, null);
    }

    Plan freePlan(BillingSubject subject) {
        return planRepository.findByScopeAndFreeTrue(subject.scope())
                .orElseThrow(() -> new IllegalStateException("No free plan for scope " + subject.scope()));
    }

    @Override
    public int maxCards(UUID userId) {
        return of(BillingSubject.personal(userId)).maxCards();
    }

    @Override
    public int maxOrganizationCards(UUID organizationId) {
        return of(BillingSubject.organization(organizationId)).maxCards();
    }

    @Override
    public int maxProfiles(UUID userId) {
        return of(BillingSubject.personal(userId)).maxProfiles();
    }

    @Override
    public int maxOrganizationProfiles(UUID organizationId) {
        return of(BillingSubject.organization(organizationId)).maxProfiles();
    }

    @Override
    public boolean premiumAllowed(UUID userId) {
        return of(BillingSubject.personal(userId)).premiumTemplates();
    }

    @Override
    public boolean premiumAllowedForOrganization(UUID organizationId) {
        return of(BillingSubject.organization(organizationId)).premiumTemplates();
    }

    @Override
    public int maxSeats(UUID organizationId) {
        return of(BillingSubject.organization(organizationId)).maxSeats();
    }

    @Override
    public OptionalInt historyDays(UUID userId) {
        return of(BillingSubject.personal(userId)).analyticsHistoryDays();
    }

    @Override
    public OptionalInt organizationHistoryDays(UUID organizationId) {
        return of(BillingSubject.organization(organizationId)).analyticsHistoryDays();
    }
}
