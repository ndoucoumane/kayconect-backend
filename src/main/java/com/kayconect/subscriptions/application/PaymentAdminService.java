package com.kayconect.subscriptions.application;

import com.kayconect.authorization.AuthorizationService;
import com.kayconect.authorization.OrganizationRole;
import com.kayconect.common.exception.BusinessRuleException;
import com.kayconect.memberships.MembershipService;
import com.kayconect.subscriptions.domain.BillingPeriod;
import com.kayconect.subscriptions.domain.BillingSubject;
import com.kayconect.subscriptions.domain.NegotiatedLimits;
import com.kayconect.subscriptions.domain.Payment;
import com.kayconect.subscriptions.domain.PaymentStatus;
import com.kayconect.subscriptions.domain.Plan;
import com.kayconect.subscriptions.domain.PlanScope;
import com.kayconect.subscriptions.infrastructure.PaymentRepository;
import com.kayconect.subscriptions.infrastructure.PlanRepository;
import com.kayconect.subscriptions.infrastructure.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Suivi des paiements par l'administration KayConect (SUPER_ADMIN) : le prestataire manuel exige
 * qu'elle confirme chaque règlement reçu, ce qui active ou prolonge l'abonnement. Elle établit aussi
 * les contrats sur devis.
 */
@Service
@Transactional(readOnly = true)
public class PaymentAdminService {

    private final PaymentRepository paymentRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionActivator activator;
    private final SubscriptionService subscriptionService;
    private final AuthorizationService authorizationService;
    private final PlanRepository planRepository;
    private final MembershipService membershipService;
    private final Clock clock;

    PaymentAdminService(PaymentRepository paymentRepository, SubscriptionRepository subscriptionRepository,
            SubscriptionActivator activator, SubscriptionService subscriptionService,
            AuthorizationService authorizationService, PlanRepository planRepository,
            MembershipService membershipService, Clock clock) {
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
        return subscriptionService.view(payment, now);
    }

    @Transactional
    public PaymentView cancel(UUID paymentId) {
        authorizationService.platformContext();
        Payment payment = requirePayment(paymentId);
        subscriptionRepository.lockSubject(payment.subject().id());
        Instant now = now();
        payment.cancel(now);
        return subscriptionService.view(paymentRepository.saveAndFlush(payment), now);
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
        return subscriptionService.placeOrder(subject, command.contactUserId(), plan, command.billingPeriod(), 1,
                command.limits(), command.price(), subscriptionService.defaultProvider());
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
