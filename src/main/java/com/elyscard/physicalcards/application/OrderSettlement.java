package com.elyscard.physicalcards.application;

import com.elyscard.cards.CardDirectory;
import com.elyscard.cards.CardReference;
import com.elyscard.invoicing.InvoiceDraft;
import com.elyscard.invoicing.InvoiceService;
import com.elyscard.physicalcards.domain.CardOrder;
import com.elyscard.physicalcards.domain.CardOrderItem;
import com.elyscard.physicalcards.domain.CardProduct;
import com.elyscard.physicalcards.domain.PhysicalCard;
import com.elyscard.physicalcards.infrastructure.CardOrderRepository;
import com.elyscard.physicalcards.infrastructure.CardProductRepository;
import com.elyscard.physicalcards.infrastructure.PhysicalCardRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Règlement d'une commande, sous son verrou : elle est marquée payée, facturée dans la même
 * transaction, et chaque exemplaire devient une carte physique liée à sa carte numérique.
 */
@Component
class OrderSettlement {

    static final String INVOICE_SOURCE = "CARD_ORDER";
    private static final String SERIAL_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int MAX_SERIAL_ATTEMPTS = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CardOrderRepository orderRepository;
    private final CardProductRepository productRepository;
    private final PhysicalCardRepository physicalCardRepository;
    private final CardDirectory cardDirectory;
    private final InvoiceService invoiceService;
    private final OrderMails mails;
    private final ApplicationEventPublisher eventPublisher;

    OrderSettlement(CardOrderRepository orderRepository, CardProductRepository productRepository,
            PhysicalCardRepository physicalCardRepository, CardDirectory cardDirectory, InvoiceService invoiceService,
            OrderMails mails, ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.physicalCardRepository = physicalCardRepository;
        this.cardDirectory = cardDirectory;
        this.invoiceService = invoiceService;
        this.mails = mails;
        this.eventPublisher = eventPublisher;
    }

    /**
     * @param externalReference référence du règlement chez le prestataire, ou {@code null}
     * @param confirmedBy       administrateur qui a constaté le règlement, ou {@code null}
     */
    void settle(CardOrder order, Instant now, String externalReference, UUID confirmedBy) {
        order.markPaid(now, externalReference, confirmedBy);
        if (order.getTotalAmount() > 0) {
            order.invoicedBy(invoiceService.issue(invoiceDraft(order)).id());
        }
        orderRepository.saveAndFlush(order);
        physicalCardRepository.saveAll(physicalCards(order));
        physicalCardRepository.flush();
        eventPublisher.publishEvent(mails.paid(order));
        eventPublisher.publishEvent(mails.toProduce(order));
    }

    private List<PhysicalCard> physicalCards(CardOrder order) {
        List<PhysicalCard> cards = new ArrayList<>();
        List<CardOrderItem> items = order.getItems();
        for (int position = 0; position < items.size(); position++) {
            CardOrderItem item = items.get(position);
            CardProduct product = productRepository.findById(item.getProductId()).orElseThrow();
            String url = cardDirectory.find(item.getDigitalCardId()).map(CardReference::permanentUrl).orElseThrow();
            for (int copy = 0; copy < item.getQuantity(); copy++) {
                cards.add(new PhysicalCard(uniqueSerial(cards), order, position, product, item.getDigitalCardId(), url));
            }
        }
        return cards;
    }

    private String uniqueSerial(List<PhysicalCard> pending) {
        for (int attempt = 0; attempt < MAX_SERIAL_ATTEMPTS; attempt++) {
            StringBuilder candidate = new StringBuilder("PC-");
            for (int i = 0; i < 10; i++) {
                candidate.append(SERIAL_ALPHABET.charAt(RANDOM.nextInt(SERIAL_ALPHABET.length())));
            }
            String serial = candidate.toString();
            if (pending.stream().noneMatch(card -> card.getSerialNumber().equals(serial))
                    && !physicalCardRepository.existsBySerialNumber(serial)) {
                return serial;
            }
        }
        throw new IllegalStateException("Could not generate a unique physical card serial number");
    }

    /** Facture : une ligne par support commandé, puis le forfait de livraison. */
    private static InvoiceDraft invoiceDraft(CardOrder order) {
        return new InvoiceDraft(INVOICE_SOURCE, order.getId(), order.getUserId(), order.getOrganizationId(),
                order.getCurrency(), invoiceLines(order));
    }

    /** Lignes facturées d'une commande (reprises par l'avoir de remboursement). */
    static List<InvoiceDraft.Line> invoiceLines(CardOrder order) {
        List<InvoiceDraft.Line> lines = new ArrayList<>();
        for (CardOrderItem item : order.getItems()) {
            String description = item.getProductName()
                    + (item.getPrintedName() == null ? "" : " — " + item.getPrintedName());
            lines.add(new InvoiceDraft.Line(description, item.getQuantity(), item.getUnitPrice()));
        }
        if (order.getDeliveryFee() > 0) {
            lines.add(new InvoiceDraft.Line("Livraison — " + order.getDeliveryZoneName(), 1, order.getDeliveryFee()));
        }
        return lines;
    }
}
