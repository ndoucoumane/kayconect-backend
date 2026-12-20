package com.kayconnect.subscriptions.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.invoicing.CreditNoteDraft;
import com.kayconnect.invoicing.InvoiceDraft;
import com.kayconnect.invoicing.InvoiceService;
import com.kayconnect.invoicing.IssuedInvoice;
import com.kayconnect.memberships.MembershipService;
import com.kayconnect.subscriptions.domain.BillingPeriod;
import com.kayconnect.subscriptions.domain.BillingSubject;
import com.kayconnect.subscriptions.domain.NegotiatedLimits;
import com.kayconnect.subscriptions.domain.Payment;
import com.kayconnect.subscriptions.domain.PaymentStatus;
import com.kayconnect.subscriptions.domain.Plan;
import com.kayconnect.subscriptions.domain.PlanScope;
import com.kayconnect.subscriptions.domain.Subscription;
import com.kayconnect.subscriptions.infrastructure.PaymentRepository;
import com.kayconnect.subscriptions.infrastructure.PlanRepository;
import com.kayconnect.subscriptions.infrastructure.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Suivi des paiements par l'administration KayConnect (SUPER_ADMIN) : le prestataire manuel exige
 * qu'elle confirme chaque règlement reçu, ce qui active ou prolonge l'abonnement. Elle établit aussi
 * les contrats sur devis.
 */
@Service
@Transactional(readOnly = true)
public class PaymentAdminService {

    static final String REFUND_SOURCE = "SUBSCRIPTION_REFUND";

    private final PaymentRepository paymentRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionActivator activator;
    private final SubscriptionService subscriptionService;
    private final AuthorizationService authorizationService;
    private final PlanRepository planRepository;
    private final MembershipService membershipService;
    private final InvoiceService invoiceService;
    private final BillingMails mails;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditLog auditLog;
    private final Clock clock;

    PaymentAdminService(PaymentRepository paymentRepository, SubscriptionRepository subscriptionRepository,
            SubscriptionActivator activator, SubscriptionService subscriptionService,
            AuthorizationService authorizationService, PlanRepository planRepository,
            MembershipService membershipService, InvoiceService invoiceService, BillingMails mails,
            ApplicationEventPublisher eventPublisher, AuditLog auditLog, Clock clock) {
        this.invoiceService = invoiceService;
        this.mails = mails;
        this.eventPublisher = eventPublisher;
        this.auditLog = auditLog;
        this.paymentRepository = paymentRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.activator = activator;
        this.subscriptionService = subscriptionService;
        this.authorizationService = authorizationService;
        this.planRepository = planRepository;
        this.membershipService = membershipService;
        this.clock = clock;
    }

    /**
     * @param status    filtre sur le statut enregistré ({@code PENDING} inclut donc les commandes échues
     *                  non encore remplacées : leur statut effectif est {@code EXPIRED})
     * @param reference référence exacte communiquée par le client
     */
    public Page<PaymentView> search(PaymentStatus status, String reference, Pageable pageable) {
        authorizationService.platformContext();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Instant now = now();
        return paymentRepository.search(status, reference == null ? null : reference.strip().toUpperCase(Locale.ROOT), sorted)
                .map(payment -> subscriptionService.view(payment, now));
    }

    /**
     * Constate le règlement d'une commande en attente et applique la période payée.
     *
     * @param externalReference référence de l'opération (virement, transaction mobile money...), facultative
     */
    @Transactional
    public PaymentView confirm(UUID paymentId, String externalReference) {
        UUID adminId = authorizationService.platformContext().userId();
        Payment payment = requirePayment(paymentId);
        subscriptionRepository.lockSubject(payment.subject().id());
        Instant now = now();
        activator.activate(payment, now,
                externalReference == null || externalReference.isBlank() ? null : externalReference.strip(), adminId);
        auditLog.record("SUBSCRIPTION_PAYMENT_CONFIRMED", "SUBSCRIPTION_PAYMENT", payment.getId(),
                payment.getOrganizationId(), AuditLog.details("reference", payment.getReference(), "amount",
                        payment.getAmount(), "providerReference", payment.getProviderReference()));
        return subscriptionService.view(payment, now);
    }

    @Transactional
    public PaymentView cancel(UUID paymentId) {
        authorizationService.platformContext();
        Payment payment = requirePayment(paymentId);
        subscriptionRepository.lockSubject(payment.subject().id());
        Instant now = now();
        payment.cancel(now);
        auditLog.record("SUBSCRIPTION_PAYMENT_CANCELED", "SUBSCRIPTION_PAYMENT", payment.getId(),
                payment.getOrganizationId(), AuditLog.details("reference", payment.getReference()));
        return subscriptionService.view(paymentRepository.saveAndFlush(payment), now);
    }

    /**
     * Remboursement d'un paiement réglé : avoir sur sa facture. Si sa période n'est pas terminée, elle est
     * retirée de l'abonnement (elle doit en être la dernière) : un renouvellement non commencé rend
     * l'échéance précédente, une période en cours prend fin aussitôt, sans délai de grâce. Le virement de
     * remboursement est effectué hors plateforme ; sa référence est conservée.
     */
    @Transactional
    public PaymentView refund(UUID paymentId, String refundReference, String reason) {
        authorizationService.platformContext();
        Payment payment = requirePayment(paymentId);
        subscriptionRepository.lockSubject(payment.subject().id());
        Instant now = now();
        if (payment.statusAt(now) != PaymentStatus.PAID || payment.getInvoiceId() == null) {
            throw new BusinessRuleException("PAYMENT_NOT_REFUNDABLE", "Seul un paiement réglé et facturé se rembourse.");
        }
        if (payment.getPeriodEnd().isAfter(now)) {
            Subscription subscription = (payment.getUserId() != null
                    ? subscriptionRepository.findByUserId(payment.getUserId())
                    : subscriptionRepository.findByOrganizationId(payment.getOrganizationId())).orElseThrow();
            subscription.revokeLastPeriod(payment.getPeriodStart(), payment.getPeriodEnd(), payment.getPrice(), now);
            subscriptionRepository.saveAndFlush(subscription);
        }
        Plan plan = planRepository.findById(payment.getPlanId()).orElseThrow();
        IssuedInvoice creditNote = invoiceService.issueCreditNote(new CreditNoteDraft(REFUND_SOURCE, payment.getId(),
                payment.getInvoiceId(), List.of(new InvoiceDraft.Line("Remboursement — abonnement KayConnect "
                        + plan.getName() + " (" + payment.getReference() + ")", 1, payment.getAmount()))));
        payment.refund(now, refundReference == null || refundReference.isBlank() ? null : refundReference.strip(),
                creditNote.id());
        paymentRepository.saveAndFlush(payment);
        eventPublisher.publishEvent(mails.refunded(payment, plan));
        auditLog.record("SUBSCRIPTION_PAYMENT_REFUNDED", "SUBSCRIPTION_PAYMENT", payment.getId(),
                payment.getOrganizationId(), AuditLog.details("reference", payment.getReference(), "userId",
                        payment.getUserId(), "amount", payment.getAmount(), "creditNote", creditNote.number(),
                        "refundReference", payment.getRefundReference(), "reason", reason));
        return subscriptionService.view(payment, now);
    }

    /**
     * Contrat sur devis (offre ENTERPRISE) : commande à prix et limites négociés, adressée à un
     * propriétaire de l'organisation, qui la règle comme toute commande.
     */
    @Transactional
    public PaymentView createQuote(UUID organizationId, QuoteCommand command) {
        authorizationService.platformContext();
        Plan plan = planRepository.findByCode(command.planCode())
                .filter(candidate -> candidate.isQuoteOnly() && candidate.getScope() == PlanScope.ORGANIZATION)
                .orElseThrow(() -> new BusinessRuleException("PLAN_NOT_QUOTABLE",
                        "Seule une offre d'organisation sur devis fait l'objet d'un contrat."));
        if (membershipService.findActiveRole(organizationId, command.contactUserId())
                .filter(role -> role == OrganizationRole.ORGANIZATION_OWNER).isEmpty()) {
            throw new BusinessRuleException("QUOTE_CONTACT_NOT_OWNER",
                    "Le destinataire du devis doit être propriétaire actif de l'organisation.");
        }
        BillingSubject subject = BillingSubject.organization(organizationId);
        subscriptionRepository.lockSubject(organizationId);
        subscriptionService.requireSeatsCoverUsage(subject, command.limits().maxSeats());
        PaymentView quote = subscriptionService.placeOrder(subject, command.contactUserId(), plan,
                command.billingPeriod(), 1, command.limits(), command.price(), subscriptionService.defaultProvider());
        auditLog.record("ENTERPRISE_QUOTE_CREATED", "SUBSCRIPTION_PAYMENT", quote.payment().getId(), organizationId,
                AuditLog.details("reference", quote.payment().getReference(), "price", command.price(),
                        "maxSeats", command.limits().maxSeats(), "contactUserId", command.contactUserId()));
        return quote;
    }

    /**
     * @param contactUserId propriétaire de l'organisation, destinataire de la commande et des rappels
     */
    public record QuoteCommand(String planCode, BillingPeriod billingPeriod, long price, NegotiatedLimits limits,
            UUID contactUserId) {
    }

    private Payment requirePayment(UUID paymentId) {
        return paymentRepository.findById(paymentId).orElseThrow(SubscriptionService::paymentNotFound);
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
