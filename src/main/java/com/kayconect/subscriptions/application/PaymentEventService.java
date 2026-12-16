package com.kayconect.subscriptions.application;

import com.kayconect.common.exception.ResourceNotFoundException;
import com.kayconect.subscriptions.domain.Payment;
import com.kayconect.subscriptions.domain.PaymentEvent;
import com.kayconect.subscriptions.domain.PaymentEventResult;
import com.kayconect.subscriptions.domain.PaymentStatus;
import com.kayconect.subscriptions.infrastructure.PaymentEventRepository;
import com.kayconect.subscriptions.infrastructure.PaymentRepository;
import com.kayconect.subscriptions.infrastructure.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notifications des prestataires de paiement, idempotentes : chaque événement (prestataire,
 * identifiant) n'est traité qu'une fois ; les renvois sont reconnus et sans effet. Un règlement n'est
 * appliqué que s'il correspond exactement à une commande en attente du même prestataire (montant et
 * devise compris).
 */
@Service
public class PaymentEventService {

    private final PaymentProviders providers;
    private final PaymentEventRepository eventRepository;
    private final PaymentRepository paymentRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionActivator activator;
    private final Clock clock;

    PaymentEventService(PaymentProviders providers, PaymentEventRepository eventRepository,
            PaymentRepository paymentRepository, SubscriptionRepository subscriptionRepository,
            SubscriptionActivator activator, Clock clock) {
        this.providers = providers;
        this.eventRepository = eventRepository;
        this.paymentRepository = paymentRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.activator = activator;
        this.clock = clock;
    }

    /**
     * @throws ResourceNotFoundException prestataire inconnu ou sans notifications
     * @throws com.kayconect.common.exception.UnauthorizedException signature invalide
     */
    @Transactional
    public PaymentEventResult handle(String providerName, Map<String, String> headers, byte[] body) {
        PaymentProvider provider = providers.require(providerName);
        PaymentProvider.PaymentNotification notification = provider.verifyNotification(headers, body)
                .orElseThrow(() -> new ResourceNotFoundException("PAYMENT_PROVIDER_NOT_FOUND",
                        "Ce prestataire n'envoie pas de notifications."));
        Optional<Payment> payment = paymentRepository.findByReference(notification.reference());
        payment.ifPresent(found -> subscriptionRepository.lockSubject(found.subject().id()));
        if (eventRepository.existsByProviderAndEventId(provider.name(), notification.eventId())) {
            return PaymentEventResult.DUPLICATE;
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        PaymentEventResult result = apply(provider, notification, payment, now);
        eventRepository.saveAndFlush(new PaymentEvent(provider.name(), notification.eventId(), notification.reference(),
                payment.map(Payment::getId).orElse(null), notification.outcome().name(), notification.amount(),
                notification.currency(), result, now));
        return result;
    }

    private PaymentEventResult apply(PaymentProvider provider, PaymentProvider.PaymentNotification notification,
            Optional<Payment> found, Instant now) {
        if (found.isEmpty() || !found.get().getProvider().equals(provider.name())) {
            return PaymentEventResult.REJECTED;
        }
        Payment payment = found.get();
        if (notification.outcome() == PaymentProvider.Outcome.FAILED) {
            return PaymentEventResult.FAILURE_RECORDED;
        }
        if (payment.statusAt(now) == PaymentStatus.PAID) {
            return PaymentEventResult.ALREADY_PAID;
        }
        if (payment.statusAt(now) != PaymentStatus.PENDING || payment.getAmount() != notification.amount()
                || !payment.getCurrency().equals(notification.currency())) {
            return PaymentEventResult.REJECTED;
        }
        activator.activate(payment, now, notification.providerReference(), null);
        return PaymentEventResult.APPLIED;
    }
}
