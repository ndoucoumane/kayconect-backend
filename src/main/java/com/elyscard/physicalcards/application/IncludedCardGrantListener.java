package com.elyscard.physicalcards.application;

import com.elyscard.physicalcards.domain.IncludedCardGrant;
import com.elyscard.physicalcards.infrastructure.CardProductRepository;
import com.elyscard.physicalcards.infrastructure.IncludedCardGrantRepository;
import com.elyscard.subscriptions.IncludedCardGranted;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Paiement d'une offre qui inclut une carte physique : la carte est accordée au titulaire, dans la
 * même transaction. Il la commande ensuite gratuitement ({@link CardOrderService#placeIncluded}).
 */
@Component
class IncludedCardGrantListener {

    private static final Logger log = LoggerFactory.getLogger(IncludedCardGrantListener.class);

    private final IncludedCardGrantRepository grantRepository;
    private final CardProductRepository productRepository;

    IncludedCardGrantListener(IncludedCardGrantRepository grantRepository, CardProductRepository productRepository) {
        this.grantRepository = grantRepository;
        this.productRepository = productRepository;
    }

    @EventListener
    void onIncludedCardGranted(IncludedCardGranted event) {
        if (grantRepository.existsByPaymentId(event.paymentId())) {
            return;
        }
        productRepository.findByCode(event.productCode()).ifPresentOrElse(
                product -> grantRepository.saveAndFlush(new IncludedCardGrant(event.paymentId(), event.userId(),
                        event.organizationId(), product, event.planName())),
                () -> log.error("Included card product {} not found for payment {}", event.productCode(),
                        event.paymentId()));
    }
}
