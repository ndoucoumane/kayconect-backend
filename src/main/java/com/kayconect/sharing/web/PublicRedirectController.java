package com.kayconect.sharing.web;

import com.kayconect.cards.CardDirectory;
import com.kayconect.cards.CardReference;
import com.kayconect.sharing.application.ScanRecorder;
import com.kayconect.sharing.domain.ScanSource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(PublicRedirectController.class);

    private final CardDirectory cardDirectory;
    private final ScanRecorder scanRecorder;
    private final String frontendBaseUrl;

    PublicRedirectController(
            CardDirectory cardDirectory,
            ScanRecorder scanRecorder,
            @Value("${kayconect.frontend.base-url}") String frontendBaseUrl) {
        this.cardDirectory = cardDirectory;
        this.scanRecorder = scanRecorder;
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
            record(visible, source, request);
            return frontendBaseUrl + "/cards/" + visible.publicId();
        }).orElse(frontendBaseUrl + "/cards/unavailable");
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(target))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Robots-Tag", "noindex")
                .header("Referrer-Policy", "no-referrer")
                .build();
    }

    /** Un échec d'enregistrement ne doit jamais empêcher le visiteur d'accéder à la carte. */
    private void record(CardReference card, ScanSource source, HttpServletRequest request) {
        try {
            scanRecorder.record(card, source, request.getHeader(HttpHeaders.USER_AGENT), request.getRemoteAddr());
        } catch (RuntimeException ex) {
            log.error("Could not record scan for card {}", card.id(), ex);
        }
    }
}
