package com.kayconect.subscriptions.infrastructure;

import com.kayconect.subscriptions.application.Amounts;
import com.kayconect.subscriptions.application.BillingProperties;
import com.kayconect.subscriptions.application.PaymentProvider;
import org.springframework.stereotype.Component;

/**
 * Règlement hors ligne (virement, mobile money, espèces) : le client reçoit des consignes portant la
 * référence de la commande, et l'administration confirme le paiement à réception.
 */
@Component
class ManualPaymentProvider implements PaymentProvider {

    private final BillingProperties properties;

    ManualPaymentProvider(BillingProperties properties) {
        this.properties = properties;
    }

    @Override
    public String name() {
        return "MANUAL";
    }

    @Override
    public PaymentInstructions initiate(PaymentRequest request) {
        String text = properties.manualInstructions()
                .replace("{reference}", request.reference())
                .replace("{amount}", Amounts.format(request.amount()))
                .replace("{currency}", request.currency());
        return new PaymentInstructions(text);
    }
}
