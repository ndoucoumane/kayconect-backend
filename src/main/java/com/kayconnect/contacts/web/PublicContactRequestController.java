package com.kayconnect.contacts.web;

import com.kayconnect.contacts.application.PublicContactRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SecurityRequirements
@Tag(name = "Accès public")
public class PublicContactRequestController {

    private final PublicContactRequestService requestService;

    PublicContactRequestController(PublicContactRequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping("/api/v1/public/cards/{publicId}/contact-requests")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Laisser ses coordonnées au titulaire d'une carte",
            description = "Consentement obligatoire. Le titulaire est prévenu par email.")
    @ApiResponse(responseCode = "202", description = "Demande transmise")
    @ApiResponse(responseCode = "404", description = "Carte indisponible")
    @ApiResponse(responseCode = "422", description = "Consentement manquant, ou ni email ni téléphone")
    @ApiResponse(responseCode = "429", description = "Trop d'envois depuis cette adresse")
    Map<String, String> submit(@PathVariable String publicId, @Valid @RequestBody PublicContactRequest request,
            HttpServletRequest httpRequest) {
        requestService.submit(publicId, request.toForm(), httpRequest.getRemoteAddr());
        return Map.of("message", "Merci ! Vos coordonnées ont bien été transmises.");
    }
}
