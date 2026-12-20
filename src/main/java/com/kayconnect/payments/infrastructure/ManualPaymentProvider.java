package com.kayconnect.payments.infrastructure;

import com.kayconnect.common.text.Amounts;
import com.kayconnect.payments.PaymentProvider;
import com.kayconnect.payments.application.PaymentsProperties;
import org.springframework.stereotype.Component;

/**
 * Règlement hors ligne (virement, mobile money, espèces) : le client reçoit des consignes portant la
 * référence de la commande, et l'administration confirme le paiement à réception.
 */
@Component
class ManualPaymentProvider implements PaymentProvider {

    private final PaymentsProperties properties;

    ManualPaymentProvider(PaymentsProperties properties) {
        this.properties = properties;
    }

    @Override
    public String name() {
        return "MANUAL";
    }

    @Override
    public boolean requiresManualConfirmation() {
        return true;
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
