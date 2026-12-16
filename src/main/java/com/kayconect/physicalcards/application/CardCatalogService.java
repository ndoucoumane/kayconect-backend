package com.kayconect.physicalcards.application;

import com.kayconect.authorization.AuthorizationService;
import com.kayconect.common.exception.ConflictException;
import com.kayconect.common.exception.ResourceNotFoundException;
import com.kayconect.physicalcards.domain.CardMaterial;
import com.kayconect.physicalcards.domain.CardProduct;
import com.kayconect.physicalcards.domain.CardTechnology;
import com.kayconect.physicalcards.domain.DeliveryZone;
import com.kayconect.physicalcards.infrastructure.CardProductRepository;
import com.kayconect.physicalcards.infrastructure.DeliveryZoneRepository;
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

    CardCatalogService(CardProductRepository productRepository, DeliveryZoneRepository zoneRepository,
            AuthorizationService authorizationService) {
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
        return productRepository.saveAndFlush(new CardProduct(code, material, technology, settings));
    }

    @Transactional
    public CardProduct updateProduct(String code, CardProduct.Settings settings) {
        authorizationService.platformContext();
        CardProduct product = productRepository.findLockedByCode(code).orElseThrow(CardCatalogService::productNotFound);
        product.update(settings);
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
        return zoneRepository.saveAndFlush(new DeliveryZone(code, settings));
    }

    @Transactional
    public DeliveryZone updateZone(String code, DeliveryZone.Settings settings) {
        authorizationService.platformContext();
        DeliveryZone zone = zoneRepository.findByCode(code).orElseThrow(CardCatalogService::zoneNotFound);
        zone.update(settings);
        return zoneRepository.saveAndFlush(zone);
    }

    static ResourceNotFoundException productNotFound() {
        return new ResourceNotFoundException("CARD_PRODUCT_NOT_FOUND", "Support introuvable.");
    }

    static ResourceNotFoundException zoneNotFound() {
        return new ResourceNotFoundException("DELIVERY_ZONE_NOT_FOUND", "Zone de livraison introuvable.");
    }
}
