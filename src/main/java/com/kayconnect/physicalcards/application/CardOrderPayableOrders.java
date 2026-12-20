package com.kayconnect.physicalcards.application;

import com.kayconnect.payments.PayableOrders;
import com.kayconnect.payments.PaymentEventResult;
import com.kayconnect.payments.PaymentProvider;
import com.kayconnect.physicalcards.domain.CardOrder;
import com.kayconnect.physicalcards.domain.CardOrderStatus;
import com.kayconnect.physicalcards.infrastructure.CardOrderRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Commandes de cartes ({@code CMD-XXXXXXXX}) réglées par notification de prestataire.
 */
@Component
class CardOrderPayableOrders implements PayableOrders {

    static final String REFERENCE_PREFIX = "CMD-";

    private final CardOrderRepository orderRepository;
    private final OrderSettlement settlement;

    CardOrderPayableOrders(CardOrderRepository orderRepository, OrderSettlement settlement) {
        this.orderRepository = orderRepository;
        this.settlement = settlement;
    }

    @Override
    public String orderType() {
        return "CARD_ORDER";
    }

    @Override
    public boolean handles(String reference) {
        return reference.startsWith(REFERENCE_PREFIX);
    }

    @Override
    public Optional<UUID> lockByReference(String reference) {
        return orderRepository.findLockedByReference(reference).map(CardOrder::getId);
    }

    @Override
    public PaymentEventResult apply(UUID orderId, String providerName, PaymentProvider.PaymentNotification notification,
            Instant now) {
        CardOrder order = orderRepository.findById(orderId).orElseThrow();
        if (!order.getProvider().equals(providerName)) {
            return PaymentEventResult.REJECTED;
        }
        if (notification.outcome() == PaymentProvider.Outcome.FAILED) {
            return PaymentEventResult.FAILURE_RECORDED;
        }
        if (order.getPaidAt() != null) {
            return PaymentEventResult.ALREADY_PAID;
        }
        if (order.statusAt(now) != CardOrderStatus.PENDING_PAYMENT || order.getTotalAmount() != notification.amount()
                || !order.getCurrency().equals(notification.currency())) {
            return PaymentEventResult.REJECTED;
        }
        settlement.settle(order, now, notification.providerReference(), null);
        return PaymentEventResult.APPLIED;
    }
}
