package com.elyscard.physicalcards.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.Objects;
import java.util.UUID;

/**
 * Ligne de commande : support (prix figé), quantité et personnalisation — carte numérique liée, dont
 * les exemplaires porteront l'URL permanente, et mentions imprimées facultatives.
 */
@Embeddable
public class CardOrderItem {

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "product_code", nullable = false)
    private String productCode;

    @Column(name = "product_name", nullable = false)
    private String productName;

    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "digital_card_id", nullable = false)
    private UUID digitalCardId;

    @Column(name = "printed_name")
    private String printedName;

    @Column(name = "printed_title")
    private String printedTitle;

    protected CardOrderItem() {
    }

    public CardOrderItem(CardProduct product, int quantity, UUID digitalCardId, String printedName,
            String printedTitle) {
        this.productId = product.getId();
        this.productCode = product.getCode();
        this.productName = product.getName();
        this.unitPrice = product.getUnitPrice();
        this.quantity = quantity;
        this.amount = Math.multiplyExact(unitPrice, quantity);
        this.digitalCardId = Objects.requireNonNull(digitalCardId, "digitalCardId");
        this.printedName = printedName;
        this.printedTitle = printedTitle;
    }

    /** Exemplaire unique offert avec une offre (prix nul). */
    public static CardOrderItem included(CardProduct product, UUID digitalCardId, String printedName,
            String printedTitle) {
        CardOrderItem item = new CardOrderItem(product, 1, digitalCardId, printedName, printedTitle);
        item.unitPrice = 0;
        item.amount = 0;
        return item;
    }

    public UUID getProductId() {
        return productId;
    }

    public String getProductCode() {
        return productCode;
    }

    public String getProductName() {
        return productName;
    }

    public long getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public long getAmount() {
        return amount;
    }

    public UUID getDigitalCardId() {
        return digitalCardId;
    }

    public String getPrintedName() {
        return printedName;
    }

    public String getPrintedTitle() {
        return printedTitle;
    }
}
