package com.kayconnect.physicalcards.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.invoicing.CreditNoteDraft;
import com.kayconnect.invoicing.InvoiceService;
import com.kayconnect.invoicing.IssuedInvoice;
import com.kayconnect.physicalcards.domain.CardOrder;
import com.kayconnect.physicalcards.domain.CardOrderStatus;
import com.kayconnect.physicalcards.domain.PhysicalCard;
import com.kayconnect.physicalcards.infrastructure.CardOrderRepository;
import com.kayconnect.physicalcards.infrastructure.PhysicalCardRepository;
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
 * Traitement des commandes par l'administration KayConnect (SUPER_ADMIN) : confirmation des règlements
 * manuels, annulation avant paiement, fabrication, expédition ou mise à disposition, remise.
 */
@Service
@Transactional(readOnly = true)
public class CardOrderAdminService {

    static final String REFUND_SOURCE = "CARD_ORDER_REFUND";

    private final CardOrderRepository orderRepository;
    private final PhysicalCardRepository physicalCardRepository;
    private final CardOrderService orderService;
    private final OrderSettlement settlement;
    private final StockService stockService;
    private final OrderMails mails;
    private final ApplicationEventPublisher eventPublisher;
    private final AuthorizationService authorizationService;
    private final InvoiceService invoiceService;
    private final AuditLog auditLog;
    private final Clock clock;

    CardOrderAdminService(CardOrderRepository orderRepository, PhysicalCardRepository physicalCardRepository,
            CardOrderService orderService, OrderSettlement settlement, StockService stockService, OrderMails mails,
            ApplicationEventPublisher eventPublisher, AuthorizationService authorizationService,
            InvoiceService invoiceService, AuditLog auditLog, Clock clock) {
        this.invoiceService = invoiceService;
        this.auditLog = auditLog;
        this.orderRepository = orderRepository;
        this.physicalCardRepository = physicalCardRepository;
        this.orderService = orderService;
        this.settlement = settlement;
        this.stockService = stockService;
        this.mails = mails;
        this.eventPublisher = eventPublisher;
        this.authorizationService = authorizationService;
        this.clock = clock;
    }

    /**
     * @param status    filtre sur le statut enregistré ({@code PENDING_PAYMENT} inclut les commandes échues
     *                  pas encore expirées par la tâche planifiée)
     * @param reference référence exacte communiquée par le client
     */
    public Page<CardOrderDetails> search(CardOrderStatus status, String reference, Pageable pageable) {
        authorizationService.platformContext();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Instant now = now();
        return orderRepository.search(status, reference == null ? null : reference.strip().toUpperCase(Locale.ROOT),
                        sorted)
                .map(order -> CardOrderDetails.summary(order, now));
    }

    public CardOrderDetails get(UUID orderId) {
        authorizationService.platformContext();
        return orderService.details(requireOrder(orderId, false), now());
    }

    /**
     * Constate la réception du règlement : la commande est payée, facturée et ses cartes physiques créées.
     *
     * @param externalReference référence de l'opération (virement, mobile money...), facultative
     */
    @Transactional
    public CardOrderDetails confirmPayment(UUID orderId, String externalReference) {
        UUID adminId = authorizationService.platformContext().userId();
        CardOrder order = requireOrder(orderId, true);
        Instant now = now();
        settlement.settle(order, now, blankToNull(externalReference), adminId);
        auditLog.record("CARD_ORDER_PAYMENT_CONFIRMED", "CARD_ORDER", order.getId(), order.getOrganizationId(),
                AuditLog.details("reference", order.getReference(), "amount", order.getTotalAmount(),
                        "providerReference", order.getProviderReference()));
        return orderService.details(order, now);
    }

    /** Annulation avant paiement ; les supports réservés sont rendus au stock. */
    @Transactional
    public CardOrderDetails cancel(UUID orderId, String reason) {
        UUID adminId = authorizationService.platformContext().userId();
        CardOrder order = requireOrder(orderId, true);
        Instant now = now();
        order.cancel(now, adminId, blankToNull(reason));
        stockService.release(order);
        auditLog.record("CARD_ORDER_CANCELED", "CARD_ORDER", order.getId(), order.getOrganizationId(),
                AuditLog.details("reference", order.getReference(), "reason", blankToNull(reason)));
        return orderService.details(orderRepository.saveAndFlush(order), now);
    }

    /**
     * Remboursement d'une commande réglée dont la fabrication n'a pas commencé : avoir sur sa facture,
     * supports rendus au stock, exemplaires annulés. Le virement de remboursement est effectué hors
     * plateforme ; sa référence est conservée.
     */
    @Transactional
    public CardOrderDetails refund(UUID orderId, String refundReference, String reason) {
        UUID adminId = authorizationService.platformContext().userId();
        CardOrder order = requireOrder(orderId, true);
        if (order.getInvoiceId() == null) {
            throw new BusinessRuleException("ORDER_NOT_REFUNDABLE",
                    "Seule une commande réglée dont la fabrication n'a pas commencé peut être remboursée.");
        }
        Instant now = now();
        IssuedInvoice creditNote = invoiceService.issueCreditNote(new CreditNoteDraft(REFUND_SOURCE, order.getId(),
                order.getInvoiceId(), OrderSettlement.invoiceLines(order)));
        order.refund(now, adminId, blankToNull(refundReference), creditNote.id(), blankToNull(reason));
        orderRepository.saveAndFlush(order);
        stockService.release(order);
        List<PhysicalCard> cards = physicalCardRepository.findByOrderIdOrderByItemPositionAscSerialNumberAsc(order.getId());
        cards.forEach(PhysicalCard::cancel);
        physicalCardRepository.saveAllAndFlush(cards);
        eventPublisher.publishEvent(mails.refunded(order));
        auditLog.record("CARD_ORDER_REFUNDED", "CARD_ORDER", order.getId(), order.getOrganizationId(),
                AuditLog.details("reference", order.getReference(), "amount", order.getTotalAmount(),
                        "creditNote", creditNote.number(), "refundReference", order.getRefundReference(),
                        "reason", blankToNull(reason)));
        return orderService.details(order, now);
    }

    /**
     * Étape suivante de la commande réglée ; à la remise, ses cartes physiques sont livrées.
     */
    @Transactional
    public CardOrderDetails advance(UUID orderId, CardOrderStatus target, String carrier, String trackingNumber,
            String note) {
        UUID adminId = authorizationService.platformContext().userId();
        CardOrder order = requireOrder(orderId, true);
        Instant now = now();
        order.advance(target, now, adminId, blankToNull(carrier), blankToNull(trackingNumber), blankToNull(note));
        orderRepository.saveAndFlush(order);
        auditLog.record("CARD_ORDER_STATUS_CHANGED", "CARD_ORDER", order.getId(), order.getOrganizationId(),
                AuditLog.details("reference", order.getReference(), "status", target, "carrier", order.getCarrier(),
                        "trackingNumber", order.getTrackingNumber()));
        switch (target) {
            case SHIPPED -> eventPublisher.publishEvent(mails.shipped(order));
            case READY_FOR_PICKUP -> eventPublisher.publishEvent(mails.readyForPickup(order));
            case DELIVERED -> {
                List<PhysicalCard> cards = physicalCardRepository.findByOrderIdOrderByItemPositionAscSerialNumberAsc(
                        order.getId());
                cards.forEach(card -> card.markDelivered(now));
                physicalCardRepository.saveAllAndFlush(cards);
            }
            default -> {
            }
        }
        return orderService.details(order, now);
    }

    private CardOrder requireOrder(UUID orderId, boolean locked) {
        return (locked ? orderRepository.findLockedById(orderId) : orderRepository.findById(orderId))
                .orElseThrow(CardOrderAccess::orderNotFound);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
