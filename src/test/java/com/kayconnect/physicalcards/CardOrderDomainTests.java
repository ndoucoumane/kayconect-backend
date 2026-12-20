package com.kayconnect.physicalcards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.physicalcards.domain.CardMaterial;
import com.kayconnect.physicalcards.domain.CardOrder;
import com.kayconnect.physicalcards.domain.CardOrderItem;
import com.kayconnect.physicalcards.domain.CardOrderStatus;
import com.kayconnect.physicalcards.domain.CardProduct;
import com.kayconnect.physicalcards.domain.CardTechnology;
import com.kayconnect.physicalcards.domain.DeliveryDetails;
import com.kayconnect.physicalcards.domain.DeliveryZone;
import com.kayconnect.physicalcards.domain.Fulfillment;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CardOrderDomainTests {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final UUID USER = UUID.randomUUID();

    private final CardProduct product = new CardProduct("PVC_NFC", CardMaterial.PVC, CardTechnology.NFC,
            new CardProduct.Settings("Carte PVC NFC", null, 10000, true, 10));
    private final DeliveryZone dakar = new DeliveryZone("DAKAR", new DeliveryZone.Settings("Dakar", 1000, true, 10));

    @Test
    void amountsAreFrozenAtOrderTime() {
        CardOrder order = deliveryOrder(3);
        product.update(new CardProduct.Settings("Carte PVC NFC", null, 99000, true, 10));
        dakar.update(new DeliveryZone.Settings("Dakar", 5000, true, 10));

        assertThat(order.getItemsAmount()).isEqualTo(30000);
        assertThat(order.getDeliveryFee()).isEqualTo(1000);
        assertThat(order.getTotalAmount()).isEqualTo(31000);
        assertThat(order.getItems().getFirst().getUnitPrice()).isEqualTo(10000);
    }

    @Test
    void anUnpaidOrderExpiresAtItsDeadline() {
        CardOrder order = deliveryOrder(1);
        assertThat(order.statusAt(NOW.plus(Duration.ofDays(7)).minusSeconds(1))).isEqualTo(CardOrderStatus.PENDING_PAYMENT);
        assertThat(order.statusAt(NOW.plus(Duration.ofDays(7)))).isEqualTo(CardOrderStatus.EXPIRED);
        assertThatThrownBy(() -> order.markPaid(NOW.plus(Duration.ofDays(8)), null, null))
                .isInstanceOf(BusinessRuleException.class);
        order.expire(NOW.plus(Duration.ofDays(8)));
        assertThat(order.getStatus()).isEqualTo(CardOrderStatus.EXPIRED);
    }

    @Test
    void aDeliveryFollowsProductionShippingAndDelivery() {
        CardOrder order = deliveryOrder(1);
        assertThatThrownBy(() -> order.advance(CardOrderStatus.IN_PRODUCTION, NOW, USER, null, null, null))
                .isInstanceOf(BusinessRuleException.class);
        order.markPaid(NOW, "TX", null);
        order.advance(CardOrderStatus.IN_PRODUCTION, NOW, USER, null, null, null);
        assertThatThrownBy(() -> order.advance(CardOrderStatus.READY_FOR_PICKUP, NOW, USER, null, null, null))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> order.advance(CardOrderStatus.SHIPPED, NOW, USER, null, null, null))
                .hasMessageContaining("transporteur");
        order.advance(CardOrderStatus.SHIPPED, NOW, USER, "DHL", null, null);
        order.advance(CardOrderStatus.DELIVERED, NOW, USER, null, null, null);
        assertThatThrownBy(() -> order.cancel(NOW, USER, null)).isInstanceOf(BusinessRuleException.class);
        assertThat(order.getHistory()).extracting(change -> change.getStatus()).containsExactly(
                CardOrderStatus.PENDING_PAYMENT, CardOrderStatus.PAID, CardOrderStatus.IN_PRODUCTION,
                CardOrderStatus.SHIPPED, CardOrderStatus.DELIVERED);
    }

    @Test
    void aDeliveryNeedsACompleteAddress() {
        DeliveryDetails noAddress = new DeliveryDetails("Awa Diop", "+221771234567", null, "Dakar", "SN", null);
        assertThatThrownBy(() -> new CardOrder("CMD-TEST0001", USER, null, USER, Fulfillment.DELIVERY, dakar, noAddress,
                List.of(item(1)), NOW, NOW.plus(Duration.ofDays(7))))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void stockNeverBecomesNegative() {
        assertThat(product.moveStock(5)).isEqualTo(5);
        assertThat(product.moveStock(-5)).isZero();
        assertThatThrownBy(() -> product.moveStock(-1))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("rupture");
        assertThat(product.getStockQuantity()).isZero();
    }

    private CardOrder deliveryOrder(int quantity) {
        return new CardOrder("CMD-TEST0001", USER, null, USER, Fulfillment.DELIVERY, dakar,
                new DeliveryDetails("Awa Diop", "+221771234567", "12 rue Carnot", "Dakar", "SN", null),
                List.of(item(quantity)), NOW, NOW.plus(Duration.ofDays(7)));
    }

    private CardOrderItem item(int quantity) {
        return new CardOrderItem(product, quantity, UUID.randomUUID(), null, null);
    }
}
