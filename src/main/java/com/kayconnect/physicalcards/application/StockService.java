package com.kayconnect.physicalcards.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.physicalcards.domain.CardOrder;
import com.kayconnect.physicalcards.domain.CardOrderItem;
import com.kayconnect.physicalcards.domain.CardProduct;
import com.kayconnect.physicalcards.domain.StockMovement;
import com.kayconnect.physicalcards.domain.StockMovementKind;
import com.kayconnect.physicalcards.infrastructure.CardProductRepository;
import com.kayconnect.physicalcards.infrastructure.StockMovementRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stock des supports : chaque variation est un mouvement enregistré, appliqué sous le verrou du
 * support. Une commande réserve ses supports à sa création et les rend si elle est annulée ou expire.
 */
@Service
@Transactional(readOnly = true)
public class StockService {

    private final CardProductRepository productRepository;
    private final StockMovementRepository movementRepository;
    private final AuthorizationService authorizationService;
    private final Clock clock;
    private final AuditLog auditLog;

    StockService(CardProductRepository productRepository, StockMovementRepository movementRepository,
            AuthorizationService authorizationService, Clock clock, AuditLog auditLog) {
        this.auditLog = auditLog;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.authorizationService = authorizationService;
        this.clock = clock;
    }

    /**
     * Réapprovisionnement ou correction d'inventaire (SUPER_ADMIN).
     *
     * @param quantity variation signée : positive pour un réapprovisionnement
     */
    @Transactional
    public StockMovement record(String productCode, StockMovementKind kind, int quantity, String note) {
        authorizationService.platformContext();
        if (kind != StockMovementKind.RESTOCK && kind != StockMovementKind.ADJUSTMENT) {
            throw new BusinessRuleException("STOCK_MOVEMENT_INVALID",
                    "Seuls les réapprovisionnements et ajustements se saisissent manuellement.");
        }
        if (quantity == 0 || (kind == StockMovementKind.RESTOCK && quantity < 0)) {
            throw new BusinessRuleException("STOCK_MOVEMENT_INVALID", kind == StockMovementKind.RESTOCK
                    ? "Un réapprovisionnement ajoute au moins un support."
                    : "Un ajustement modifie le stock.");
        }
        CardProduct product = productRepository.findLockedByCode(productCode)
                .orElseThrow(CardCatalogService::productNotFound);
        int after = product.moveStock(quantity);
        productRepository.saveAndFlush(product);
        auditLog.record("STOCK_MOVEMENT_RECORDED", "CARD_PRODUCT", productCode, null, AuditLog.details("kind", kind,
                "quantity", quantity, "stockAfter", after, "note", note));
        return movementRepository.saveAndFlush(new StockMovement(product.getId(), kind, quantity, after, null, note, now()));
    }

    public Page<StockMovement> movements(String productCode, Pageable pageable) {
        authorizationService.platformContext();
        CardProduct product = productRepository.findByCode(productCode).orElseThrow(CardCatalogService::productNotFound);
        return movementRepository.findByProductId(product.getId(), PageRequest.of(pageable.getPageNumber(),
                pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "occurredAt")));
    }

    /**
     * Verrouille les supports commandés (dans un ordre fixe) et les renvoie par identifiant.
     */
    Map<UUID, CardProduct> lockProducts(List<UUID> productIds) {
        return productRepository.findLockedByIdIn(productIds).stream()
                .collect(Collectors.toMap(CardProduct::getId, product -> product));
    }

    /** Réserve les supports de la commande ; échoue sans rien réserver si l'un d'eux manque. */
    void reserve(CardOrder order, Map<UUID, CardProduct> lockedProducts) {
        quantitiesByProduct(order).forEach((productId, quantity) ->
                move(lockedProducts.get(productId), StockMovementKind.RESERVATION, -quantity, order));
    }

    /** Rend au stock les supports d'une commande annulée ou expirée. */
    void release(CardOrder order) {
        Map<UUID, Integer> quantities = quantitiesByProduct(order);
        Map<UUID, CardProduct> products = lockProducts(List.copyOf(quantities.keySet()));
        quantities.forEach((productId, quantity) ->
                move(products.get(productId), StockMovementKind.RELEASE, quantity, order));
    }

    private void move(CardProduct product, StockMovementKind kind, int quantity, CardOrder order) {
        int after = product.moveStock(quantity);
        productRepository.save(product);
        movementRepository.save(new StockMovement(product.getId(), kind, quantity, after, order.getId(), null, now()));
    }

    private static Map<UUID, Integer> quantitiesByProduct(CardOrder order) {
        return order.getItems().stream()
                .collect(Collectors.groupingBy(CardOrderItem::getProductId,
                        Collectors.summingInt(CardOrderItem::getQuantity)));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
