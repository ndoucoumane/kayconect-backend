package com.kayconnect.subscriptions.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.cards.CardDirectory;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.memberships.MembershipService;
import com.kayconnect.payments.PaymentProvider;
import com.kayconnect.payments.PaymentProviders;
import com.kayconnect.profiles.ProfileDirectory;
import com.kayconnect.subscriptions.domain.BillingPeriod;
import com.kayconnect.subscriptions.domain.BillingSubject;
import com.kayconnect.subscriptions.domain.NegotiatedLimits;
import com.kayconnect.subscriptions.domain.Payment;
import com.kayconnect.subscriptions.domain.PaymentKind;
import com.kayconnect.subscriptions.domain.PaymentStatus;
import com.kayconnect.subscriptions.domain.Plan;
import com.kayconnect.subscriptions.domain.PlanScope;
import com.kayconnect.subscriptions.domain.Subscription;
import com.kayconnect.subscriptions.domain.SubscriptionStatus;
import com.kayconnect.subscriptions.infrastructure.PaymentRepository;
import com.kayconnect.subscriptions.infrastructure.PlanRepository;
import com.kayconnect.subscriptions.infrastructure.SubscriptionRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Abonnement de l'utilisateur courant ({@code organizationId} nul) ou d'une organisation
 * (permission {@link Permission#BILLING_MANAGE}) : consultation, commande, résiliation à échéance.
 *
 * <p>Une commande fige offre, périodicité, sièges et montant ; une seule commande en attente par
 * titulaire (une nouvelle commande remplace la précédente). Un changement d'offre en cours de période
 * est facturé déduction faite du temps restant ; s'il ne reste rien à payer, il prend effet aussitôt.
 */
@Service
@Transactional(readOnly = true)
public class SubscriptionService {

    private static final int MAX_REFERENCE_ATTEMPTS = 5;
    private static final String REFERENCE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

    private final SubscriptionRepository subscriptionRepository;
    private final PaymentRepository paymentRepository;
    private final PlanRepository planRepository;
    private final EntitlementService entitlementService;
    private final SubscriptionActivator activator;
    private final PaymentProviders paymentProviders;
    private final AuthorizationService authorizationService;
    private final ProfileDirectory profileDirectory;
    private final CardDirectory cardDirectory;
    private final MembershipService membershipService;
    private final BillingMails mails;
    private final ApplicationEventPublisher eventPublisher;
    private final BillingProperties properties;
    private final Clock clock;

    SubscriptionService(SubscriptionRepository subscriptionRepository, PaymentRepository paymentRepository,
            PlanRepository planRepository, EntitlementService entitlementService, SubscriptionActivator activator,
            PaymentProviders paymentProviders, AuthorizationService authorizationService,
            ProfileDirectory profileDirectory, CardDirectory cardDirectory, MembershipService membershipService,
            BillingMails mails, ApplicationEventPublisher eventPublisher, BillingProperties properties, Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.paymentRepository = paymentRepository;
        this.planRepository = planRepository;
        this.entitlementService = entitlementService;
        this.activator = activator;
        this.paymentProviders = paymentProviders;
        this.authorizationService = authorizationService;
        this.profileDirectory = profileDirectory;
        this.cardDirectory = cardDirectory;
        this.membershipService = membershipService;
        this.mails = mails;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.clock = clock;
    }

    private record Actor(UUID userId, BillingSubject subject) {
    }

    public SubscriptionOverview overview(UUID organizationId) {
        return overview(requireActor(organizationId).subject());
    }

    public Page<PaymentView> payments(UUID organizationId, Pageable pageable) {
        BillingSubject subject = requireActor(organizationId).subject();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), NEWEST_FIRST);
        Page<Payment> payments = subject.userId() != null
                ? paymentRepository.findByUserId(subject.userId(), sorted)
                : paymentRepository.findByOrganizationId(subject.organizationId(), sorted);
        Instant now = now();
        return payments.map(payment -> view(payment, now));
    }

    /**
     * @param seats           nombre de sièges, obligatoire pour une offre facturée par siège
     * @param paymentProvider moyen de règlement choisi, ou {@code null} : prestataire par défaut
     */
    @Transactional
    public PaymentView checkout(UUID organizationId, String planCode, BillingPeriod period, Integer seats,
            String paymentProvider) {
        Actor actor = requireActor(organizationId);
        BillingSubject subject = actor.subject();
        PaymentProvider provider = paymentProviders.resolve(paymentProvider);
        subscriptionRepository.lockSubject(subject.id());
        Plan plan = requirePublicPlan(subject, planCode);
        int seatCount = resolveSeats(plan, subject, seats);
        return placeOrder(subject, actor.userId(), plan, period, seatCount, null, plan.price(period, seatCount),
                provider);
    }

    /**
     * Essai gratuit d'une offre à tarif public : une seule fois, et seulement pour un titulaire qui n'a
     * jamais été abonné. Sans paiement avant son échéance, l'offre gratuite revient, sans délai de grâce.
     */
    @Transactional
    public SubscriptionOverview startTrial(UUID organizationId, String planCode, Integer seats) {
        Actor actor = requireActor(organizationId);
        BillingSubject subject = actor.subject();
        subscriptionRepository.lockSubject(subject.id());
        Plan plan = requirePublicPlan(subject, planCode);
        if (plan.getTrialDays() == null) {
            throw new BusinessRuleException("TRIAL_NOT_AVAILABLE", "Cette offre ne propose pas d'essai.");
        }
        if (findSubscription(subject).isPresent()) {
            throw new BusinessRuleException("TRIAL_ALREADY_USED",
                    "L'essai gratuit n'est proposé qu'une fois, avant tout abonnement.");
        }
        int seatCount = resolveSeats(plan, subject, seats);
        Instant now = now();
        Subscription subscription = new Subscription(subject);
        subscription.startTrial(plan.getId(), seatCount, now, now.plus(Duration.ofDays(plan.getTrialDays())),
                actor.userId());
        subscriptionRepository.saveAndFlush(subscription);
        return overview(subject);
    }

    /**
     * Enregistre une commande (sous le verrou du titulaire) : sa nature et le crédit du temps restant
     * sont déterminés par l'abonnement en cours ; elle remplace la commande en attente. Une commande
     * sans montant à régler prend effet aussitôt.
     *
     * @param negotiatedLimits limites d'un contrat sur devis, ou {@code null}
     */
    PaymentView placeOrder(BillingSubject subject, UUID requesterId, Plan plan, BillingPeriod period, int seats,
            NegotiatedLimits negotiatedLimits, long price, PaymentProvider provider) {
        Instant now = now();
        Entitlements current = entitlementService.of(subject);
        Subscription subscription = current.subscription();
        PaymentKind kind;
        if (subscription == null || subscription.isTrial()) {
            kind = PaymentKind.NEW;
        } else if (subscription.sameTerms(plan.getId(), period, seats, negotiatedLimits)) {
            kind = PaymentKind.RENEWAL;
        } else {
            kind = PaymentKind.CHANGE;
        }
        long credit = kind == PaymentKind.CHANGE && current.status() == SubscriptionStatus.ACTIVE
                ? subscription.remainingCredit(now)
                : 0;

        pendingPayment(subject).ifPresent(previous -> {
            previous.supersede(now);
            paymentRepository.saveAndFlush(previous);
        });
        Payment payment = new Payment(uniqueReference(), subject, plan, period, seats, negotiatedLimits, kind, price,
                credit, requesterId, now.plus(properties.paymentTtl()));
        if (payment.getAmount() == 0) {
            payment.initiatedWith("CREDIT", null);
            activator.activate(payment, now, null, null);
            return view(payment, now);
        }
        PaymentProvider.PaymentInstructions instructions = provider.initiate(new PaymentProvider.PaymentRequest(
                payment.getReference(), payment.getAmount(), payment.getCurrency(), "KayConnect — " + plan.getName()));
        payment.initiatedWith(provider.name(), instructions.text());
        paymentRepository.saveAndFlush(payment);
        eventPublisher.publishEvent(mails.paymentInstructions(payment, plan));
        if (provider.requiresManualConfirmation()) {
            eventPublisher.publishEvent(mails.manualPaymentPending(payment, plan));
        }
        return view(payment, now);
    }

    private Plan requirePublicPlan(BillingSubject subject, String planCode) {
        Plan plan = planRepository.findByCode(planCode)
                .filter(candidate -> candidate.getScope() == subject.scope())
                .orElseThrow(SubscriptionService::planNotFound);
        if (plan.isQuoteOnly()) {
            throw new BusinessRuleException("PLAN_ON_QUOTE", "Cette offre est proposée sur devis : contactez KayConnect.");
        }
        if (plan.isFree() || !plan.isAvailable()) {
            throw new BusinessRuleException("PLAN_NOT_PURCHASABLE", "Cette offre ne peut pas être commandée.");
        }
        return plan;
    }

    /** Annule la commande en attente. */
    @Transactional
    public PaymentView cancelPayment(UUID organizationId, UUID paymentId) {
        BillingSubject subject = requireActor(organizationId).subject();
        subscriptionRepository.lockSubject(subject.id());
        Payment payment = paymentRepository.findById(paymentId)
                .filter(candidate -> candidate.subject().equals(subject))
                .orElseThrow(SubscriptionService::paymentNotFound);
        Instant now = now();
        payment.cancel(now);
        return view(paymentRepository.saveAndFlush(payment), now);
    }

    /** Résiliation à échéance : l'offre reste active jusqu'à la fin de la période payée, sans délai de grâce. */
    @Transactional
    public SubscriptionOverview cancel(UUID organizationId) {
        BillingSubject subject = requireActor(organizationId).subject();
        subscriptionRepository.lockSubject(subject.id());
        Subscription subscription = requireSubscription(subject);
        subscription.cancelAtPeriodEnd(now(), properties.gracePeriod());
        subscriptionRepository.saveAndFlush(subscription);
        return overview(subject);
    }

    @Transactional
    public SubscriptionOverview resume(UUID organizationId) {
        BillingSubject subject = requireActor(organizationId).subject();
        subscriptionRepository.lockSubject(subject.id());
        Subscription subscription = requireSubscription(subject);
        subscription.resume(now(), properties.gracePeriod());
        subscriptionRepository.saveAndFlush(subscription);
        return overview(subject);
    }

    private SubscriptionOverview overview(BillingSubject subject) {
        Entitlements entitlements = entitlementService.of(subject);
        SubscriptionOverview.Usage usage = subject.userId() != null
                ? new SubscriptionOverview.Usage(profileDirectory.countProfiles(subject.userId()),
                        cardDirectory.countCards(subject.userId()), null)
                : new SubscriptionOverview.Usage(profileDirectory.countOrganizationProfiles(subject.organizationId()),
                        cardDirectory.countOrganizationCards(subject.organizationId()),
                        membershipService.countUsedSeats(subject.organizationId()));
        Instant now = now();
        PaymentView pending = pendingPayment(subject)
                .filter(payment -> payment.statusAt(now) == PaymentStatus.PENDING)
                .map(payment -> view(payment, now))
                .orElse(null);
        Instant accessEnd = entitlements.subscription() == null
                ? null
                : entitlements.subscription().accessEnd(properties.gracePeriod());
        return new SubscriptionOverview(subject, entitlements, usage, accessEnd, pending);
    }

    /** Sièges commandés ; ceux d'une organisation couvrent au moins les sièges déjà occupés. */
    int resolveSeats(Plan plan, BillingSubject subject, Integer seats) {
        if (plan.isPerSeat() && seats == null) {
            throw new BusinessRuleException("SEATS_REQUIRED", "Indiquez le nombre de sièges.");
        }
        if (!plan.isPerSeat() && seats != null && seats != 1) {
            throw new BusinessRuleException("SEATS_NOT_APPLICABLE", "Cette offre n'est pas facturée par siège.");
        }
        int seatCount = plan.isPerSeat() ? seats : 1;
        requireSeatsCoverUsage(subject, plan.seatLimit(seatCount));
        return seatCount;
    }

    /** @param seatLimit sièges de l'offre commandée ; {@code null} pour un utilisateur */
    void requireSeatsCoverUsage(BillingSubject subject, Integer seatLimit) {
        if (seatLimit != null) {
            long used = membershipService.countUsedSeats(subject.organizationId());
            if (seatLimit < used) {
                throw new BusinessRuleException("SEATS_BELOW_USAGE",
                        "L'organisation occupe déjà " + used + " sièges (membres et invitations en attente).");
            }
        }
    }

    private Actor requireActor(UUID organizationId) {
        if (organizationId == null) {
            UUID userId = authorizationService.personalContext().userId();
            return new Actor(userId, BillingSubject.personal(userId));
        }
        UUID userId = authorizationService.requirePermission(organizationId, Permission.BILLING_MANAGE).userId();
        return new Actor(userId, BillingSubject.organization(organizationId));
    }

    private Subscription requireSubscription(BillingSubject subject) {
        return findSubscription(subject)
                .orElseThrow(() -> new BusinessRuleException("SUBSCRIPTION_NOT_ACTIVE", "Aucun abonnement en cours."));
    }

    private Optional<Subscription> findSubscription(BillingSubject subject) {
        return subject.scope() == PlanScope.PERSONAL
                ? subscriptionRepository.findByUserId(subject.id())
                : subscriptionRepository.findByOrganizationId(subject.id());
    }

    private Optional<Payment> pendingPayment(BillingSubject subject) {
        return subject.userId() != null
                ? paymentRepository.findByUserIdAndStatus(subject.userId(), PaymentStatus.PENDING)
                : paymentRepository.findByOrganizationIdAndStatus(subject.organizationId(), PaymentStatus.PENDING);
    }

    PaymentProvider defaultProvider() {
        return paymentProviders.defaultProvider();
    }

    PaymentView view(Payment payment, Instant now) {
        return new PaymentView(payment, planRepository.findById(payment.getPlanId()).orElseThrow(), payment.statusAt(now));
    }

    private String uniqueReference() {
        for (int attempt = 0; attempt < MAX_REFERENCE_ATTEMPTS; attempt++) {
            StringBuilder candidate = new StringBuilder(SubscriptionPayableOrders.REFERENCE_PREFIX);
            for (int i = 0; i < 8; i++) {
                candidate.append(REFERENCE_ALPHABET.charAt(RANDOM.nextInt(REFERENCE_ALPHABET.length())));
            }
            if (!paymentRepository.existsByReference(candidate.toString())) {
                return candidate.toString();
            }
        }
        throw new IllegalStateException("Could not generate a unique payment reference");
    }

    Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    static ResourceNotFoundException planNotFound() {
        return new ResourceNotFoundException("PLAN_NOT_FOUND", "Offre introuvable.");
    }

    static ResourceNotFoundException paymentNotFound() {
        return new ResourceNotFoundException("PAYMENT_NOT_FOUND", "Paiement introuvable.");
    }
}
