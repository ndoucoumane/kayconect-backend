package com.kayconnect.payments;

import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.payments.application.PaymentsProperties;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Prestataires d'encaissement disponibles, par nom.
 */
@Component
public class PaymentProviders {

    private final Map<String, PaymentProvider> byName;
    private final PaymentProvider defaultProvider;

    PaymentProviders(List<PaymentProvider> providers, PaymentsProperties properties) {
        this.byName = providers.stream().collect(Collectors.toMap(PaymentProvider::name, Function.identity()));
        this.defaultProvider = byName.get(properties.defaultProvider());
        if (defaultProvider == null) {
            throw new IllegalStateException("Unknown default payment provider " + properties.defaultProvider()
                    + " (available: " + byName.keySet() + ")");
        }
    }

    public PaymentProvider defaultProvider() {
        return defaultProvider;
    }

    /**
     * Prestataire choisi par le client, sans distinction de casse, ou celui par défaut.
     *
     * @throws ResourceNotFoundException prestataire inconnu
     */
    public PaymentProvider resolve(String name) {
        return name == null ? defaultProvider : require(name.toUpperCase(Locale.ROOT));
    }

    public PaymentProvider require(String name) {
        PaymentProvider provider = byName.get(name);
        if (provider == null) {
            throw new ResourceNotFoundException("PAYMENT_PROVIDER_NOT_FOUND", "Prestataire de paiement inconnu.");
        }
        return provider;
    }
}
