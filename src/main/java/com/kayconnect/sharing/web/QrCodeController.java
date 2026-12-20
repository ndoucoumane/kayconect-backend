package com.kayconnect.sharing.web;

import com.kayconnect.sharing.application.QrCodeRenderer;
import com.kayconnect.sharing.application.QrCodeService;
import com.kayconnect.sharing.application.RenderedQrCode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cards/{cardId}")
@Tag(name = "QR Codes", description = "QR Code dynamique des cartes de l'utilisateur courant")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "404", description = "Carte introuvable")
public class QrCodeController {

    private static final MediaType SVG = MediaType.valueOf("image/svg+xml");

    private final QrCodeService qrCodeService;

    QrCodeController(QrCodeService qrCodeService) {
        this.qrCodeService = qrCodeService;
    }

    @GetMapping("/qr-code")
    @Operation(summary = "Consulter le QR Code", description = "Contenu encodé et réglages de rendu.")
    QrCodeResponse get(@PathVariable UUID cardId) {
        return QrCodeResponse.from(qrCodeService.get(cardId));
    }

    @PutMapping("/qr-code")
    @Operation(summary = "Régénérer le rendu",
            description = "Modifie couleurs, correction d'erreur et marge ; l'URL encodée ne change jamais.")
    @ApiResponse(responseCode = "422", description = "Contraste insuffisant, couleurs inversées ou carte archivée")
    QrCodeResponse regenerate(@PathVariable UUID cardId, @Valid @RequestBody QrCodeSettingsRequest request) {
        return QrCodeResponse.from(qrCodeService.regenerate(cardId, request.toOptions()));
    }

    @GetMapping(value = "/qr-code.png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Télécharger le QR Code en PNG")
    @ApiResponse(responseCode = "422", description = "Taille hors limites ou carte archivée")
    ResponseEntity<byte[]> png(
            @PathVariable UUID cardId,
            @Parameter(description = "Côté en pixels (" + QrCodeRenderer.MIN_PNG_SIZE + " à " + QrCodeRenderer.MAX_PNG_SIZE + ")")
            @RequestParam(defaultValue = "1024") int size) {
        return download(qrCodeService.png(cardId, size), MediaType.IMAGE_PNG);
    }

    @GetMapping(value = "/qr-code.svg", produces = "image/svg+xml")
    @Operation(summary = "Télécharger le QR Code en SVG (vectoriel, pour l'impression)")
    @ApiResponse(responseCode = "422", description = "Carte archivée")
    ResponseEntity<byte[]> svg(@PathVariable UUID cardId) {
        return download(qrCodeService.svg(cardId), SVG);
    }

    private static ResponseEntity<byte[]> download(RenderedQrCode qrCode, MediaType mediaType) {
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(qrCode.filename()).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(qrCode.content());
    }
}
