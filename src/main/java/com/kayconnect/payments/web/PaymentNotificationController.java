package com.kayconnect.payments.web;

import com.kayconnect.payments.PaymentEventResult;
import com.kayconnect.payments.application.PaymentEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Paiements", description = "Notifications des prestataires de paiement")
public class PaymentNotificationController {

    private final PaymentEventService eventService;

    PaymentNotificationController(PaymentEventService eventService) {
        this.eventService = eventService;
    }

    public record NotificationResponse(PaymentEventResult result) {
    }

    @PostMapping("/api/v1/public/payments/{provider}/notifications")
    @Operation(summary = "Notification d'un prestataire de paiement",
            description = "Appelée par le prestataire (signature vérifiée par celui-ci). Idempotente : un renvoi "
                    + "renvoie DUPLICATE. Toute notification authentique est acquittée (200), même rejetée.")
    @ApiResponse(responseCode = "401", description = "Signature absente ou invalide")
    @ApiResponse(responseCode = "404", description = "Prestataire inconnu ou sans notifications")
    NotificationResponse notify(@PathVariable String provider, @RequestHeader Map<String, String> headers,
            @RequestBody byte[] body) {
        Map<String, String> caseInsensitiveHeaders = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        caseInsensitiveHeaders.putAll(headers);
        return new NotificationResponse(eventService.handle(provider.toUpperCase(Locale.ROOT), caseInsensitiveHeaders,
                body));
    }
}
