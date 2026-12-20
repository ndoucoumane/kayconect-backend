package com.kayconnect.physicalcards.domain;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Support du catalogue. Code, matière et technologie sont fixes ; libellés, prix et disponibilité sont
 * modifiables par l'administration. Le stock ne change que par des mouvements ({@link StockMovement}).
 */
@Entity
@Table(name = "card_products")
public class CardProduct extends AuditableEntity {

    public static final String CURRENCY = "XOF";

    @Column(name = "code", nullable = false, updatable = false)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "material", nullable = false, updatable = false)
    private CardMaterial material;

    @Enumerated(EnumType.STRING)
    @Column(name = "technology", nullable = false, updatable = false)
    private CardTechnology technology;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Column(name = "currency", nullable = false, updatable = false)
    private String currency;

    @Column(name = "stock_quantity", nullable = false)
    private int stockQuantity;

    @Column(name = "available", nullable = false)
    private boolean available;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    protected CardProduct() {
    }

    public CardProduct(String code, CardMaterial material, CardTechnology technology, Settings settings) {
        this.code = Objects.requireNonNull(code, "code");
        this.material = Objects.requireNonNull(material, "material");
        this.technology = Objects.requireNonNull(technology, "technology");
        this.currency = CURRENCY;
        update(settings);
    }

    public record Settings(String name, String description, long unitPrice, boolean available, int displayOrder) {
    }

    public void update(Settings settings) {
        this.name = Objects.requireNonNull(settings.name(), "name");
        this.description = settings.description();
        this.unitPrice = settings.unitPrice();
        this.available = settings.available();
        this.displayOrder = settings.displayOrder();
    }

    /**
     * Applique un mouvement de stock (signé) ; le stock ne devient jamais négatif.
     *
     * @return stock après le mouvement
     */
    public int moveStock(int quantity) {
        int after = stockQuantity + quantity;
        if (after < 0) {
            throw new BusinessRuleException("OUT_OF_STOCK", quantity < 0 && stockQuantity > 0
                    ? "Stock insuffisant pour « " + name + " » (" + stockQuantity + " disponible(s))."
                    : "« " + name + " » est en rupture de stock.");
        }
        this.stockQuantity = after;
        return after;
    }

    public String getCode() {
        return code;
    }

    public CardMaterial getMaterial() {
        return material;
    }

    public CardTechnology getTechnology() {
        return technology;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public long getUnitPrice() {
        return unitPrice;
    }

    public String getCurrency() {
        return currency;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public boolean isAvailable() {
        return available;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }
}
