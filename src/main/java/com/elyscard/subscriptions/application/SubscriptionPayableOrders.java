package com.elyscard.subscriptions.application;

import com.elyscard.payments.PayableOrders;
import com.elyscard.payments.PaymentEventResult;
import com.elyscard.payments.PaymentProvider;
import com.elyscard.subscriptions.domain.Payment;
import com.elyscard.subscriptions.domain.PaymentStatus;
import com.elyscard.subscriptions.infrastructure.PaymentRepository;
import com.elyscard.subscriptions.infrastructure.SubscriptionRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Commandes d'abonnement ({@code KC-XXXXXXXX}) réglées par notification de prestataire : le règlement
 * active ou prolonge l'abonnement, sous le verrou du titulaire.
 */
@Component
class SubscriptionPayableOrders implements PayableOrders {

    static final String REFERENCE_PREFIX = "KC-";

    private final PaymentRepository paymentRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionActivator activator;

    SubscriptionPayableOrders(PaymentRepository paymentRepository, SubscriptionRepository subscriptionRepository,
            SubscriptionActivator activator) {
        this.paymentRepository = paymentRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.activator = activator;
    }

    @Override
    public String orderType() {
        return "SUBSCRIPTION";
    }

    @Override
    public boolean handles(String reference) {
        return reference.startsWith(REFERENCE_PREFIX);
    }

    @Override
    public Optional<UUID> lockByReference(String reference) {
        Optional<Payment> payment = paymentRepository.findByReference(reference);
        payment.ifPresent(found -> subscriptionRepository.lockSubject(found.subject().id()));
        return payment.map(Payment::getId);
    }

    @Override
    public PaymentEventResult apply(UUID orderId, String providerName, PaymentProvider.PaymentNotification notification,
            Instant now) {
        Payment payment = paymentRepository.findById(orderId).orElseThrow();
        if (!payment.getProvider().equals(providerName)) {
            return PaymentEventResult.REJECTED;
        }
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
