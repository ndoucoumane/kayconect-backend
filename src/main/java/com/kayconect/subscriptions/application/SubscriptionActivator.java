package com.kayconect.subscriptions.application;

import com.kayconect.subscriptions.domain.BillingSubject;
import com.kayconect.subscriptions.domain.Payment;
import com.kayconect.subscriptions.domain.Plan;
import com.kayconect.subscriptions.domain.Subscription;
import com.kayconect.subscriptions.domain.SubscriptionStatus;
import com.kayconect.subscriptions.infrastructure.PaymentRepository;
import com.kayconect.subscriptions.infrastructure.PlanRepository;
import com.kayconect.subscriptions.infrastructure.SubscriptionRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Applique un paiement à l'abonnement de son titulaire. À appeler sous le verrou du titulaire.
 *
 * <p>Mêmes conditions et abonnement encore en cours (délai de grâce compris) : la période est
 * prolongée depuis son échéance. Sinon une nouvelle période commence au moment du paiement.
 */
@Component
class SubscriptionActivator {

    private final SubscriptionRepository subscriptionRepository;
    private final PaymentRepository paymentRepository;
    private final PlanRepository planRepository;
    private final BillingProperties properties;
    private final BillingMails mails;
    private final ApplicationEventPublisher eventPublisher;

    SubscriptionActivator(SubscriptionRepository subscriptionRepository, PaymentRepository paymentRepository,
            PlanRepository planRepository, BillingProperties properties, BillingMails mails,
            ApplicationEventPublisher eventPublisher) {
        this.subscriptionRepository = subscriptionRepository;
        this.paymentRepository = paymentRepository;
        this.planRepository = planRepository;
        this.properties = properties;
        this.mails = mails;
        this.eventPublisher = eventPublisher;
    }

    /**
     * @param externalReference référence du règlement chez le prestataire, ou {@code null}
     * @param confirmedBy       administrateur qui a constaté le règlement, ou {@code null}
     */
    Subscription activate(Payment payment, Instant now, String externalReference, UUID confirmedBy) {
        BillingSubject subject = payment.subject();
        Subscription subscription = (subject.userId() != null
                ? subscriptionRepository.findByUserId(subject.userId())
                : subscriptionRepository.findByOrganizationId(subject.organizationId()))
                .orElseGet(() -> new Subscription(subject));

        boolean renewal = subscription.getPlanId() != null
                && subscription.statusAt(now, properties.gracePeriod()) != SubscriptionStatus.EXPIRED
                && subscription.sameTerms(payment.getPlanId(), payment.getBillingPeriod(), payment.getSeats());
        Instant start = renewal ? subscription.getCurrentPeriodEnd() : now;
        Instant end = payment.getBillingPeriod().endFrom(start);
        if (renewal) {
            subscription.extend(end, payment.getPrice(), payment.getRequestedBy());
        } else {
            subscription.start(payment.getPlanId(), payment.getBillingPeriod(), payment.getSeats(), start, end,
                    payment.getPrice(), payment.getRequestedBy());
        }
        payment.markPaid(now, externalReference, confirmedBy, start, end);
        paymentRepository.saveAndFlush(payment);
        Subscription saved = subscriptionRepository.saveAndFlush(subscription);

        Plan plan = planRepository.findById(payment.getPlanId()).orElseThrow();
        eventPublisher.publishEvent(mails.activated(saved, plan));
        return saved;
    }
}
