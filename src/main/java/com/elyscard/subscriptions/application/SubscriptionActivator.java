package com.elyscard.subscriptions.application;

import com.elyscard.invoicing.InvoiceDraft;
import com.elyscard.invoicing.InvoiceService;
import com.elyscard.subscriptions.IncludedCardGranted;
import com.elyscard.subscriptions.domain.BillingPeriod;
import com.elyscard.subscriptions.domain.BillingSubject;
import com.elyscard.subscriptions.domain.Payment;
import com.elyscard.subscriptions.domain.Plan;
import com.elyscard.subscriptions.domain.Subscription;
import com.elyscard.subscriptions.domain.SubscriptionStatus;
import com.elyscard.subscriptions.infrastructure.PaymentRepository;
import com.elyscard.subscriptions.infrastructure.PlanRepository;
import com.elyscard.subscriptions.infrastructure.SubscriptionRepository;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Applique un paiement à l'abonnement de son titulaire. À appeler sous le verrou du titulaire.
 *
 * <p>Mêmes conditions et abonnement encore en cours (délai de grâce compris) : la période est
 * prolongée depuis son échéance. Sinon une nouvelle période commence au moment du paiement. Un
 * paiement non nul est facturé dans la même transaction.
 */
@Component
class SubscriptionActivator {

    static final String INVOICE_SOURCE = "SUBSCRIPTION_PAYMENT";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneOffset.UTC);

    private final SubscriptionRepository subscriptionRepository;
    private final PaymentRepository paymentRepository;
    private final PlanRepository planRepository;
    private final BillingProperties properties;
    private final BillingMails mails;
    private final ApplicationEventPublisher eventPublisher;
    private final InvoiceService invoiceService;

    SubscriptionActivator(SubscriptionRepository subscriptionRepository, PaymentRepository paymentRepository,
            PlanRepository planRepository, BillingProperties properties, BillingMails mails,
            ApplicationEventPublisher eventPublisher, InvoiceService invoiceService) {
        this.subscriptionRepository = subscriptionRepository;
        this.paymentRepository = paymentRepository;
        this.planRepository = planRepository;
        this.properties = properties;
        this.mails = mails;
        this.eventPublisher = eventPublisher;
        this.invoiceService = invoiceService;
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
                && subscription.sameTerms(payment.getPlanId(), payment.getBillingPeriod(), payment.getSeats(),
                        payment.getNegotiatedLimits());
        Instant start = renewal ? subscription.getCurrentPeriodEnd() : now;
        Instant end = payment.getBillingPeriod().endFrom(start);
        if (renewal) {
            subscription.extend(end, payment.getPrice(), payment.getRequestedBy());
        } else {
            subscription.start(payment.getPlanId(), payment.getBillingPeriod(), payment.getSeats(),
                    payment.getNegotiatedLimits(), start, end, payment.getPrice(), payment.getRequestedBy());
        }
        payment.markPaid(now, externalReference, confirmedBy, start, end);
        Plan plan = planRepository.findById(payment.getPlanId()).orElseThrow();
        if (payment.getAmount() > 0) {
            payment.invoicedBy(invoiceService.issue(invoiceDraft(payment, plan)).id());
        }
        paymentRepository.saveAndFlush(payment);
        Subscription saved = subscriptionRepository.saveAndFlush(subscription);

        if (!renewal && plan.getIncludedCardProductCode() != null && payment.getPrice() > 0) {
            eventPublisher.publishEvent(new IncludedCardGranted(payment.getId(), subject.userId(),
                    subject.organizationId(), plan.getIncludedCardProductCode(), plan.getName()));
        }
        eventPublisher.publishEvent(mails.activated(saved, plan));
        return saved;
    }

    /** Facture du paiement : la période payée (par siège le cas échéant) et l'éventuel crédit déduit. */
    private static InvoiceDraft invoiceDraft(Payment payment, Plan plan) {
        String description = "Abonnement ElysCard " + plan.getName() + " ("
                + (payment.getBillingPeriod() == BillingPeriod.MONTHLY ? "mensuel" : "annuel") + ") du "
                + DATE.format(payment.getPeriodStart()) + " au " + DATE.format(payment.getPeriodEnd());
        List<InvoiceDraft.Line> lines = new ArrayList<>();
        if (plan.isPerSeat() && payment.getNegotiatedLimits() == null) {
            lines.add(new InvoiceDraft.Line(description + " — par siège", payment.getSeats(),
                    payment.getPrice() / payment.getSeats()));
        } else {
            lines.add(new InvoiceDraft.Line(description, 1, payment.getPrice()));
        }
        if (payment.getCredit() > 0) {
            lines.add(new InvoiceDraft.Line("Déduction du temps restant sur l'abonnement précédent", 1,
                    -payment.getCredit()));
        }
        return new InvoiceDraft(INVOICE_SOURCE, payment.getId(), payment.getUserId(), payment.getOrganizationId(),
                payment.getCurrency(), lines);
    }
}
