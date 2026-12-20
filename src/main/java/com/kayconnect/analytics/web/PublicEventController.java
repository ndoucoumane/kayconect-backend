package com.kayconnect.analytics.web;

import com.kayconnect.analytics.CardEventRecorder;
import com.kayconnect.analytics.EventType;
import com.kayconnect.cards.CardDirectory;
import com.kayconnect.cards.CardReference;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SecurityRequirements
@Tag(name = "Accès public")
public class PublicEventController {

    private final CardDirectory cardDirectory;
    private final CardEventRecorder recorder;

    PublicEventController(CardDirectory cardDirectory, CardEventRecorder recorder) {
        this.cardDirectory = cardDirectory;
        this.recorder = recorder;
    }

    @PostMapping("/api/v1/public/cards/{publicId}/events")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Signaler une action du visiteur",
            description = "Clic (téléphone, WhatsApp, email, site) ou partage. Scans, consultations et vCard sont "
                    + "mesurés par le serveur.")
    @ApiResponse(responseCode = "202", description = "Pris en compte")
    @ApiResponse(responseCode = "404", description = "Carte indisponible")
    @ApiResponse(responseCode = "422", description = "Type d'événement non autorisé")
    @ApiResponse(responseCode = "429", description = "Trop d'événements depuis cette adresse")
    void report(@PathVariable String publicId, @Valid @RequestBody PublicEventRequest request,
            HttpServletRequest httpRequest) {
        CardReference card = cardDirectory.findPubliclyVisibleByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("CARD_NOT_FOUND", "Carte introuvable ou indisponible."));
        if (!EventType.CLIENT_REPORTED.contains(request.type())) {
            throw new BusinessRuleException("EVENT_TYPE_NOT_ALLOWED", "Ce type d'événement est mesuré par le serveur.");
        }
        recorder.recordClientEvent(card, request.type(), httpRequest);
    }
}
