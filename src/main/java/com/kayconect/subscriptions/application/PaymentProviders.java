package com.kayconect.subscriptions.application;

import com.kayconect.common.exception.ResourceNotFoundException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Prestataires d'encaissement disponibles, par nom.
 */
@Component
class PaymentProviders {

    private final Map<String, PaymentProvider> byName;
    private final PaymentProvider defaultProvider;

    PaymentProviders(List<PaymentProvider> providers, BillingProperties properties) {
        this.byName = providers.stream().collect(Collectors.toMap(PaymentProvider::name, Function.identity()));
        this.defaultProvider = byName.get(properties.defaultProvider());
        if (defaultProvider == null) {
            throw new IllegalStateException("Unknown default payment provider " + properties.defaultProvider()
                    + " (available: " + byName.keySet() + ")");
        }
    }

    PaymentProvider defaultProvider() {
        return defaultProvider;
    }

    PaymentProvider require(String name) {
        PaymentProvider provider = byName.get(name);
        if (provider == null) {
            throw new ResourceNotFoundException("PAYMENT_PROVIDER_NOT_FOUND", "Prestataire de paiement inconnu.");
        }
        return provider;
    }
}
