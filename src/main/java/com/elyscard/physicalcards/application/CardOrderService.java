package com.elyscard.physicalcards.application;

import com.elyscard.cards.CardDirectory;
import com.elyscard.cards.CardReference;
import com.elyscard.common.exception.BusinessRuleException;
import com.elyscard.common.exception.ResourceNotFoundException;
import com.elyscard.invoicing.IssuedInvoice;
import com.elyscard.invoicing.InvoiceService;
import com.elyscard.payments.PaymentProvider;
import com.elyscard.payments.PaymentProviders;
import com.elyscard.physicalcards.domain.CardOrder;
import com.elyscard.physicalcards.domain.CardOrderItem;
import com.elyscard.physicalcards.domain.CardProduct;
import com.elyscard.physicalcards.domain.DeliveryDetails;
import com.elyscard.physicalcards.domain.DeliveryZone;
import com.elyscard.physicalcards.domain.Fulfillment;
import com.elyscard.physicalcards.domain.IncludedCardGrant;
import com.elyscard.physicalcards.infrastructure.CardOrderRepository;
import com.elyscard.physicalcards.infrastructure.CardProductRepository;
import com.elyscard.physicalcards.infrastructure.DeliveryZoneRepository;
import com.elyscard.physicalcards.infrastructure.IncludedCardGrantRepository;
import com.elyscard.physicalcards.infrastructure.PhysicalCardRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Commandes de cartes physiques côté client : commande réglée d'avance, consultation, suivi et
 * annulation avant paiement.
 */
@Service
@Transactional(readOnly = true)
public class CardOrderService {

    private static final String REFERENCE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int MAX_REFERENCE_ATTEMPTS = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CardOrderRepository orderRepository;
    private final CardProductRepository productRepository;
    private final IncludedCardGrantRepository grantRepository;
    private final OrderSettlement settlement;
    private final DeliveryZoneRepository zoneRepository;
    private final PhysicalCardRepository physicalCardRepository;
    private final StockService stockService;
    private final CardOrderAccess access;
    private final CardDirectory cardDirectory;
    private final PaymentProviders paymentProviders;
    private final InvoiceService invoiceService;
    private final OrderMails mails;
    private final ApplicationEventPublisher eventPublisher;
    private final PhysicalCardsProperties properties;
    private final Clock clock;

    CardOrderService(CardOrderRepository orderRepository, CardProductRepository productRepository,
            IncludedCardGrantRepository grantRepository, OrderSettlement settlement, DeliveryZoneRepository zoneRepository, PhysicalCardRepository physicalCardRepository,
            StockService stockService, CardOrderAccess access, CardDirectory cardDirectory,
            PaymentProviders paymentProviders, InvoiceService invoiceService, OrderMails mails,
            ApplicationEventPublisher eventPublisher, PhysicalCardsProperties properties, Clock clock) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.grantRepository = grantRepository;
        this.settlement = settlement;
        this.zoneRepository = zoneRepository;
        this.physicalCardRepository = physicalCardRepository;
        this.stockService = stockService;
        this.access = access;
        this.cardDirectory = cardDirectory;
        this.paymentProviders = paymentProviders;
        this.invoiceService = invoiceService;
        this.mails = mails;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Ligne demandée.
     *
     * @param digitalCardId carte numérique du client dont les exemplaires porteront l'URL permanente
     */
    public record ItemCommand(String productCode, int quantity, UUID digitalCardId, String printedName,
            String printedTitle) {
    }

    /**
     * @param organizationId    organisation cliente ({@code BILLING_MANAGE}), ou {@code null} : commande personnelle
     * @param deliveryZoneCode  zone de livraison, requise pour une livraison seulement
     * @param paymentProvider   moyen de règlement choisi, ou {@code null} : prestataire par défaut
     */
    public record OrderCommand(UUID organizationId, List<ItemCommand> items, Fulfillment fulfillment,
            String deliveryZoneCode, DeliveryDetails delivery, String paymentProvider) {
    }

    /**
     * Enregistre la commande, réserve ses supports et renvoie les consignes de règlement. Les cartes
     * numériques liées doivent appartenir au client et ne pas être archivées.
     */
    @Transactional
    public CardOrderDetails place(OrderCommand command) {
        Customer customer = access.requireCustomer(command.organizationId());
        PaymentProvider provider = paymentProviders.resolve(command.paymentProvider());
        DeliveryZone zone = resolveZone(command.fulfillment(), command.deliveryZoneCode());

        List<UUID> productIds = command.items().stream()
                .map(item -> productRepository.findByCode(item.productCode())
                        .filter(CardProduct::isAvailable)
                        .orElseThrow(() -> new BusinessRuleException("CARD_PRODUCT_NOT_AVAILABLE",
                                "Le support « " + item.productCode() + " » n'est pas proposé.")).getId())
                .toList();
        Map<UUID, CardProduct> products = stockService.lockProducts(productIds.stream().distinct().toList());
        List<CardOrderItem> items = new ArrayList<>();
        for (int i = 0; i < command.items().size(); i++) {
            ItemCommand item = command.items().get(i);
            CardProduct product = products.get(productIds.get(i));
            if (!product.isAvailable()) {
                throw new BusinessRuleException("CARD_PRODUCT_NOT_AVAILABLE",
                        "Le support « " + product.getCode() + " » n'est pas proposé.");
            }
            requireCustomerCard(customer, item.digitalCardId());
            items.add(new CardOrderItem(product, item.quantity(), item.digitalCardId(), item.printedName(),
                    item.printedTitle()));
        }

        Instant now = now();
        CardOrder order = orderRepository.saveAndFlush(new CardOrder(uniqueReference(), customer.userId(),
                customer.organizationId(), customer.actorId(), command.fulfillment(), zone, command.delivery(), items,
                now, now.plus(properties.paymentTtl())));
        stockService.reserve(order, products);
        PaymentProvider.PaymentInstructions instructions = provider.initiate(new PaymentProvider.PaymentRequest(
                order.getReference(), order.getTotalAmount(), order.getCurrency(), "ElysCard — cartes physiques"));
        order.initiatedWith(provider.name(), instructions.text());
        orderRepository.saveAndFlush(order);
        eventPublisher.publishEvent(mails.placed(order));
        if (provider.requiresManualConfirmation()) {
            eventPublisher.publishEvent(mails.manualPaymentPending(order));
        }
        return details(order, now);
    }

    /** Carte incluse dans une offre, pas encore commandée. */
    public record IncludedCard(UUID grantId, CardProduct product, String planName, Instant grantedAt) {
    }

    /**
     * Commande d'une carte incluse : un exemplaire du support accordé, livraison offerte.
     *
     * @param deliveryZoneCode zone de livraison, requise pour une livraison seulement
     */
    public record IncludedOrderCommand(UUID organizationId, UUID digitalCardId, String printedName,
            String printedTitle, Fulfillment fulfillment, String deliveryZoneCode, DeliveryDetails delivery) {
    }

    /**
     * @param organizationId organisation cliente, ou {@code null} : cartes personnelles
     */
    public List<IncludedCard> includedCards(UUID organizationId) {
        Customer customer = access.requireCustomer(organizationId);
        List<IncludedCardGrant> grants = customer.isOrganization()
                ? grantRepository.findByOrganizationIdAndOrderIdIsNullOrderByCreatedAtAsc(customer.organizationId())
                : grantRepository.findByUserIdAndOrderIdIsNullOrderByCreatedAtAsc(customer.actorId());
        Map<UUID, CardProduct> products = productRepository.findAllById(
                grants.stream().map(IncludedCardGrant::getProductId).distinct().toList()).stream()
                .collect(Collectors.toMap(CardProduct::getId, product -> product));
        return grants.stream()
                .map(grant -> new IncludedCard(grant.getId(), products.get(grant.getProductId()), grant.getPlanName(),
                        grant.getCreatedAt()))
                .toList();
    }

    /**
     * Commande la carte incluse : réglée aussitôt (rien à payer), elle part en fabrication comme une
     * commande payée. Le stock du support est réservé ; s'il manque, la carte reste à commander.
     */
    @Transactional
    public CardOrderDetails placeIncluded(UUID grantId, IncludedOrderCommand command) {
        Customer customer = access.requireCustomer(command.organizationId());
        IncludedCardGrant grant = grantRepository.findLockedById(grantId)
                .filter(found -> customer.isOrganization()
                        ? customer.organizationId().equals(found.getOrganizationId())
                        : customer.actorId().equals(found.getUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("INCLUDED_CARD_NOT_FOUND",
                        "Carte incluse introuvable."));
        if (grant.getOrderId() != null) {
            throw new BusinessRuleException("INCLUDED_CARD_ALREADY_ORDERED", "Cette carte incluse a déjà été commandée.");
        }
        DeliveryZone zone = resolveZone(command.fulfillment(), command.deliveryZoneCode());
        Map<UUID, CardProduct> products = stockService.lockProducts(List.of(grant.getProductId()));
        CardProduct product = products.get(grant.getProductId());
        requireCustomerCard(customer, command.digitalCardId());

        Instant now = now();
        CardOrder order = orderRepository.saveAndFlush(CardOrder.included(uniqueReference(), customer.userId(),
                customer.organizationId(), customer.actorId(), command.fulfillment(), zone, command.delivery(),
                CardOrderItem.included(product, command.digitalCardId(), command.printedName(), command.printedTitle()),
                now, now.plus(properties.paymentTtl())));
        stockService.reserve(order, products);
        settlement.settle(order, now, null, null);
        grant.orderedWith(order.getId());
        grantRepository.saveAndFlush(grant);
        return details(order, now);
    }

    /**
     * @param organizationId organisation cliente, ou {@code null} : commandes personnelles
     */
    public Page<CardOrderDetails> list(UUID organizationId, Pageable pageable) {
        Customer customer = access.requireCustomer(organizationId);
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<CardOrder> orders = customer.isOrganization()
                ? orderRepository.findByOrganizationId(customer.organizationId(), sorted)
                : orderRepository.findByUserId(customer.actorId(), sorted);
        Instant now = now();
        return orders.map(order -> CardOrderDetails.summary(order, now));
    }

    public CardOrderDetails get(UUID orderId) {
        CardOrder order = orderRepository.findById(orderId).orElseThrow(CardOrderAccess::orderNotFound);
        access.requireReadable(order);
        return details(order, now());
    }

    /** Annule une commande non réglée et rend ses supports au stock. */
    @Transactional
    public CardOrderDetails cancel(UUID orderId) {
        CardOrder order = orderRepository.findLockedById(orderId).orElseThrow(CardOrderAccess::orderNotFound);
        UUID actorId = access.requireReadable(order);
        Instant now = now();
        order.cancel(now, actorId, null);
        stockService.release(order);
        return details(orderRepository.saveAndFlush(order), now);
    }

    CardOrderDetails details(CardOrder order, Instant now) {
        return new CardOrderDetails(order, order.statusAt(now), List.copyOf(order.getItems()),
                List.copyOf(order.getHistory()), invoiceService.findBySource(OrderSettlement.INVOICE_SOURCE, order.getId())
                        .map(IssuedInvoice::number).orElse(null),
                physicalCardRepository.findByOrderIdOrderByItemPositionAscSerialNumberAsc(order.getId()));
    }

    private DeliveryZone resolveZone(Fulfillment fulfillment, String zoneCode) {
        if (fulfillment == Fulfillment.PICKUP) {
            if (zoneCode != null) {
                throw new BusinessRuleException("DELIVERY_ZONE_NOT_EXPECTED",
                        "Une commande retirée au point ElysCard n'a pas de zone de livraison.");
            }
            return null;
        }
        if (zoneCode == null) {
            throw new BusinessRuleException("DELIVERY_ZONE_REQUIRED", "La zone de livraison est requise.");
        }
        return zoneRepository.findByCode(zoneCode)
                .filter(DeliveryZone::isAvailable)
                .orElseThrow(() -> new BusinessRuleException("DELIVERY_ZONE_NOT_AVAILABLE",
                        "Cette zone n'est pas desservie."));
    }

    /** Carte numérique du client (personnelle, ou de l'organisation), non archivée. */
    private void requireCustomerCard(Customer customer, UUID digitalCardId) {
        CardReference card = cardDirectory.find(digitalCardId)
                .filter(found -> customer.isOrganization()
                        ? customer.organizationId().equals(found.ownerOrganizationId())
                        : Objects.equals(customer.actorId(), found.ownerUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("CARD_NOT_FOUND", "Carte introuvable."));
        if (card.archived()) {
            throw new BusinessRuleException("CARD_ARCHIVED", "Une carte archivée ne peut pas être imprimée.");
        }
    }

    private String uniqueReference() {
        for (int attempt = 0; attempt < MAX_REFERENCE_ATTEMPTS; attempt++) {
            StringBuilder candidate = new StringBuilder(CardOrderPayableOrders.REFERENCE_PREFIX);
            for (int i = 0; i < 8; i++) {
                candidate.append(REFERENCE_ALPHABET.charAt(RANDOM.nextInt(REFERENCE_ALPHABET.length())));
            }
            if (!orderRepository.existsByReference(candidate.toString())) {
                return candidate.toString();
            }
        }
        throw new IllegalStateException("Could not generate a unique card order reference");
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
