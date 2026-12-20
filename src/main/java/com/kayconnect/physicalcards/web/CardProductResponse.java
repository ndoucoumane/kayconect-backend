package com.kayconnect.physicalcards.web;

import com.kayconnect.physicalcards.domain.CardMaterial;
import com.kayconnect.physicalcards.domain.CardProduct;
import com.kayconnect.physicalcards.domain.CardTechnology;
import io.swagger.v3.oas.annotations.media.Schema;

public record CardProductResponse(
        @Schema(example = "PVC_NFC") String code,
        CardMaterial material,
        @Schema(description = "QR_ONLY : QR Code imprimé ; NFC : puce NFC et QR Code imprimé") CardTechnology technology,
        String name,
        String description,
        @Schema(description = "Prix unitaire TTC") long unitPrice,
        String currency,
        @Schema(description = "Au moins un support disponible") boolean inStock,
        @Schema(description = "Administration uniquement : stock disponible à la vente") Integer stockQuantity,
        @Schema(description = "Administration uniquement : proposé à la commande") Boolean available,
        @Schema(description = "Administration uniquement") Integer displayOrder) {

    static CardProductResponse forCatalog(CardProduct product) {
        return new CardProductResponse(product.getCode(), product.getMaterial(), product.getTechnology(),
                product.getName(), product.getDescription(), product.getUnitPrice(), product.getCurrency(),
                product.getStockQuantity() > 0, null, null, null);
    }

    static CardProductResponse forAdministration(CardProduct product) {
        return new CardProductResponse(product.getCode(), product.getMaterial(), product.getTechnology(),
                product.getName(), product.getDescription(), product.getUnitPrice(), product.getCurrency(),
                product.getStockQuantity() > 0, product.getStockQuantity(), product.isAvailable(),
                product.getDisplayOrder());
    }
}
