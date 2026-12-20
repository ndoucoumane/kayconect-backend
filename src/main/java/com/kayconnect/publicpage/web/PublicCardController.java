package com.kayconnect.publicpage.web;

import com.kayconnect.analytics.CardEventRecorder;
import com.kayconnect.analytics.EventType;
import com.kayconnect.publicpage.application.PublicCardPage;
import com.kayconnect.publicpage.application.PublicCardPageService;
import com.kayconnect.publicpage.application.VCardFile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/cards")
@SecurityRequirements
@Tag(name = "Accès public", description = "Page publique des cartes et vCard (sans authentification)")
@ApiResponse(responseCode = "404", description = "Carte inconnue, en brouillon, suspendue, archivée ou profil désactivé")
public class PublicCardController {

    static final MediaType VCARD = new MediaType("text", "vcard", StandardCharsets.UTF_8);

    private final PublicCardPageService pageService;
    private final CardEventRecorder eventRecorder;

    PublicCardController(PublicCardPageService pageService, CardEventRecorder eventRecorder) {
        this.pageService = pageService;
        this.eventRecorder = eventRecorder;
    }

    @GetMapping("/{publicId}")
    @Operation(summary = "Contenu public d'une carte", description = "Uniquement les informations publiques du profil.")
    @ApiResponse(responseCode = "200", description = "Carte active")
    ResponseEntity<PublicCardPageResponse> byPublicId(@PathVariable String publicId, HttpServletRequest request) {
        return respond(pageService.byPublicId(publicId), request);
    }

    @GetMapping("/alias/{alias}")
    @Operation(summary = "Contenu public d'une carte, par son alias")
    @ApiResponse(responseCode = "200", description = "Carte active")
    ResponseEntity<PublicCardPageResponse> byAlias(@PathVariable String alias, HttpServletRequest request) {
        return respond(pageService.byAlias(alias), request);
    }

    @GetMapping(value = "/{publicId}/vcard", produces = "text/vcard")
    @Operation(summary = "Télécharger la fiche contact (.vcf)", description = "vCard 3.0, informations publiques uniquement.")
    @ApiResponse(responseCode = "200", description = "Fichier vCard")
    ResponseEntity<byte[]> vCard(@PathVariable String publicId, HttpServletRequest request) {
        VCardFile file = pageService.vCard(publicId);
        eventRecorder.recordServerEvent(file.card(), EventType.VCARD_DOWNLOAD, null, request);
        return ResponseEntity.ok()
                .contentType(VCARD)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(file.content());
    }

    /**
     * Chaque consultation est mesurée. Pas de mise en cache : une carte suspendue doit disparaître
     * immédiatement et les URLs de médias sont temporaires.
     */
    private ResponseEntity<PublicCardPageResponse> respond(PublicCardPage page, HttpServletRequest request) {
        eventRecorder.recordServerEvent(page.card(), EventType.VIEW, null, request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(PublicCardPageResponse.from(page));
    }
}
