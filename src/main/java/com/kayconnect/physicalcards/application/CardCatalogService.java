package com.kayconnect.physicalcards.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.physicalcards.domain.CardMaterial;
import com.kayconnect.physicalcards.domain.CardProduct;
import com.kayconnect.physicalcards.domain.CardTechnology;
import com.kayconnect.physicalcards.domain.DeliveryZone;
import com.kayconnect.physicalcards.infrastructure.CardProductRepository;
import com.kayconnect.physicalcards.infrastructure.DeliveryZoneRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Catalogue des supports et zones de livraison : consultation publique de ce qui est proposé,
 * administration (SUPER_ADMIN) des libellés, prix et forfaits. Un changement ne touche pas les
 * commandes déjà passées.
 */
@Service
@Transactional(readOnly = true)
public class CardCatalogService {

    private final CardProductRepository productRepository;
    private final DeliveryZoneRepository zoneRepository;
    private final AuthorizationService authorizationService;
    private final AuditLog auditLog;

    CardCatalogService(CardProductRepository productRepository, DeliveryZoneRepository zoneRepository,
            AuthorizationService authorizationService, AuditLog auditLog) {
        this.auditLog = auditLog;
        this.productRepository = productRepository;
        this.zoneRepository = zoneRepository;
        this.authorizationService = authorizationService;
    }

    public List<CardProduct> availableProducts() {
        return productRepository.findByAvailableTrueOrderByDisplayOrderAscCodeAsc();
    }

    public List<DeliveryZone> availableZones() {
        return zoneRepository.findByAvailableTrueOrderByDisplayOrderAscCodeAsc();
    }

    public List<CardProduct> allProducts() {
        authorizationService.platformContext();
        return productRepository.findAllByOrderByDisplayOrderAscCodeAsc();
    }

    @Transactional
    public CardProduct createProduct(String code, CardMaterial material, CardTechnology technology,
            CardProduct.Settings settings) {
        authorizationService.platformContext();
        if (productRepository.existsByCode(code)) {
            throw new ConflictException("CARD_PRODUCT_CODE_TAKEN", "Ce code de support est déjà utilisé.");
        }
        CardProduct product = productRepository.saveAndFlush(new CardProduct(code, material, technology, settings));
        auditLog.record("CARD_PRODUCT_CREATED", "CARD_PRODUCT", code, null, AuditLog.details("material", material,
                "technology", technology, "unitPrice", settings.unitPrice(), "available", settings.available()));
        return product;
    }

    @Transactional
    public CardProduct updateProduct(String code, CardProduct.Settings settings) {
        authorizationService.platformContext();
        CardProduct product = productRepository.findLockedByCode(code).orElseThrow(CardCatalogService::productNotFound);
        product.update(settings);
        auditLog.record("CARD_PRODUCT_UPDATED", "CARD_PRODUCT", code, null, AuditLog.details("unitPrice",
                settings.unitPrice(), "available", settings.available()));
        return productRepository.saveAndFlush(product);
    }

    public List<DeliveryZone> allZones() {
        authorizationService.platformContext();
        return zoneRepository.findAllByOrderByDisplayOrderAscCodeAsc();
    }

    @Transactional
    public DeliveryZone createZone(String code, DeliveryZone.Settings settings) {
        authorizationService.platformContext();
        if (zoneRepository.existsByCode(code)) {
            throw new ConflictException("DELIVERY_ZONE_CODE_TAKEN", "Ce code de zone est déjà utilisé.");
        }
        DeliveryZone zone = zoneRepository.saveAndFlush(new DeliveryZone(code, settings));
        auditLog.record("DELIVERY_ZONE_CREATED", "DELIVERY_ZONE", code, null, AuditLog.details("fee", settings.fee(),
                "available", settings.available()));
        return zone;
    }

    @Transactional
    public DeliveryZone updateZone(String code, DeliveryZone.Settings settings) {
        authorizationService.platformContext();
        DeliveryZone zone = zoneRepository.findByCode(code).orElseThrow(CardCatalogService::zoneNotFound);
        zone.update(settings);
        auditLog.record("DELIVERY_ZONE_UPDATED", "DELIVERY_ZONE", code, null, AuditLog.details("fee", settings.fee(),
                "available", settings.available()));
        return zoneRepository.saveAndFlush(zone);
    }

    static ResourceNotFoundException productNotFound() {
        return new ResourceNotFoundException("CARD_PRODUCT_NOT_FOUND", "Support introuvable.");
    }

    static ResourceNotFoundException zoneNotFound() {
        return new ResourceNotFoundException("DELIVERY_ZONE_NOT_FOUND", "Zone de livraison introuvable.");
    }
}
