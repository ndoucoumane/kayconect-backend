package com.kayconnect.payments.application;

import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.payments.PayableOrders;
import com.kayconnect.payments.PaymentEventResult;
import com.kayconnect.payments.PaymentProvider;
import com.kayconnect.payments.PaymentProviders;
import com.kayconnect.payments.domain.PaymentEvent;
import com.kayconnect.payments.infrastructure.PaymentEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notifications des prestataires de paiement, idempotentes : chaque événement (prestataire,
 * identifiant) n'est traité qu'une fois ; les renvois sont reconnus et sans effet. La notification est
 * transmise au module dont la commande porte la référence, sous le verrou de celle-ci.
 */
@Service
public class PaymentEventService {

    private final PaymentProviders providers;
    private final List<PayableOrders> payableOrders;
    private final PaymentEventRepository eventRepository;
    private final Clock clock;

    PaymentEventService(PaymentProviders providers, List<PayableOrders> payableOrders,
            PaymentEventRepository eventRepository, Clock clock) {
        this.providers = providers;
        this.payableOrders = payableOrders;
        this.eventRepository = eventRepository;
        this.clock = clock;
    }

    /**
     * @throws ResourceNotFoundException prestataire inconnu ou sans notifications
     * @throws com.kayconnect.common.exception.UnauthorizedException signature invalide
     */
    @Transactional
    public PaymentEventResult handle(String providerName, Map<String, String> headers, byte[] body) {
        PaymentProvider provider = providers.require(providerName);
        PaymentProvider.PaymentNotification notification = provider.verifyNotification(headers, body)
                .orElseThrow(() -> new ResourceNotFoundException("PAYMENT_PROVIDER_NOT_FOUND",
                        "Ce prestataire n'envoie pas de notifications."));
        Optional<PayableOrders> orders = payableOrders.stream()
                .filter(candidate -> candidate.handles(notification.reference()))
                .findFirst();
        Optional<UUID> orderId = orders.flatMap(found -> found.lockByReference(notification.reference()));
        if (eventRepository.existsByProviderAndEventId(provider.name(), notification.eventId())) {
            return PaymentEventResult.DUPLICATE;
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        PaymentEventResult result = orderId.isEmpty()
                ? PaymentEventResult.REJECTED
                : orders.get().apply(orderId.get(), provider.name(), notification, now);
        eventRepository.saveAndFlush(new PaymentEvent(provider.name(), notification.eventId(), notification.reference(),
                orderId.isEmpty() ? null : orders.get().orderType(), orderId.orElse(null),
                notification.outcome().name(), notification.amount(), notification.currency(), result, now));
        return result;
    }
}
