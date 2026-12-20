package com.kayconnect.sharing.web;

import com.kayconnect.analytics.CardEventRecorder;
import com.kayconnect.analytics.EventSource;
import com.kayconnect.analytics.EventType;
import com.kayconnect.cards.CardDirectory;
import com.kayconnect.cards.CardReference;
import com.kayconnect.sharing.domain.ScanSource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Point d'entrée des URLs publiques ({@code /p/{publicId}} pour QR, NFC et partage ;
 * {@code /c/{alias}}) : enregistre l'accès puis redirige vers la page publique du frontend.
 * Une carte indisponible redirige vers une page générique, sans rien divulguer.
 */
@RestController
@SecurityRequirements
@Tag(name = "Accès public")
public class PublicRedirectController {

    private final CardDirectory cardDirectory;
    private final CardEventRecorder eventRecorder;
    private final String frontendBaseUrl;

    PublicRedirectController(
            CardDirectory cardDirectory,
            CardEventRecorder eventRecorder,
            @Value("${kayconnect.frontend.base-url}") String frontendBaseUrl) {
        this.cardDirectory = cardDirectory;
        this.eventRecorder = eventRecorder;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                : frontendBaseUrl;
    }

    @GetMapping("/p/{publicId}")
    @Operation(summary = "URL permanente d'une carte (QR Code, NFC, lien)",
            description = "Enregistre l'accès (source via ?src=qr|nfc) puis redirige (302) vers la page publique.")
    @ApiResponse(responseCode = "302", description = "Redirection vers la page publique ou la page « indisponible »")
    ResponseEntity<Void> byPublicId(
            @PathVariable String publicId,
            @Parameter(description = "Source : qr ou nfc ; absent = lien") @RequestParam(name = ScanSource.PARAMETER, required = false) String source,
            HttpServletRequest request) {
        return redirect(cardDirectory.findPubliclyVisibleByPublicId(publicId), ScanSource.fromParameter(source), request);
    }

    @GetMapping("/c/{alias}")
    @Operation(summary = "URL lisible d'une carte (alias)", description = "Comptée comme un lien partagé.")
    @ApiResponse(responseCode = "302", description = "Redirection vers la page publique ou la page « indisponible »")
    ResponseEntity<Void> byAlias(@PathVariable String alias, HttpServletRequest request) {
        return redirect(cardDirectory.findPubliclyVisibleByAlias(alias), ScanSource.LINK, request);
    }

    private ResponseEntity<Void> redirect(Optional<CardReference> card, ScanSource source, HttpServletRequest request) {
        String target = card.map(visible -> {
            eventRecorder.recordServerEvent(visible, EventType.SCAN, EventSource.valueOf(source.name()), request);
            return frontendBaseUrl + "/cards/" + visible.publicId();
        }).orElse(frontendBaseUrl + "/cards/unavailable");
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(target))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Robots-Tag", "noindex")
                .header("Referrer-Policy", "no-referrer")
                .build();
    }
}
