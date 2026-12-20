package com.kayconnect.nfc.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.nfc.application.NfcChipService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/nfc")
@Tag(name = "NFC", description = "Puces NFC (NTAG213/215/216) associées aux cartes numériques")
@ApiResponse(responseCode = "401", description = "Non authentifié")
public class NfcController {

    private final NfcChipService chipService;

    NfcController(NfcChipService chipService) {
        this.chipService = chipService;
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ouvrir une session d'association", description = "Renvoie l'URL NDEF et le message à écrire "
            + "sur la puce, et un jeton à usage unique valable 10 minutes. La carte doit être gérée par l'utilisateur.")
    @ApiResponse(responseCode = "404", description = "Carte, carte physique ou puce introuvable ou inaccessible")
    @ApiResponse(responseCode = "409", description = "La carte physique a déjà une puce active")
    @ApiResponse(responseCode = "422", description = "Cible incohérente, carte archivée, carte physique sans NFC, "
            + "puce inactive, liée à une carte physique ou déjà remplacée")
    SessionResponse openSession(@Valid @RequestBody SessionRequest request) {
        return SessionResponse.from(chipService.openSession(request.toCommand()));
    }

    @PostMapping("/sessions/{sessionId}/confirm")
    @Operation(summary = "Confirmer l'écriture de la puce", description = "Avec le jeton de la session, l'UID lu et le "
            + "modèle. L'UID n'est qu'un identifiant : il n'autorise rien.")
    @ApiResponse(responseCode = "404", description = "Session introuvable, d'un autre utilisateur ou jeton invalide")
    @ApiResponse(responseCode = "409", description = "Puce déjà associée à une carte")
    @ApiResponse(responseCode = "422", description = "Session expirée ou utilisée, UID invalide ou différent, "
            + "capacité insuffisante")
    ChipResponse confirm(@PathVariable UUID sessionId, @Valid @RequestBody ConfirmSessionRequest request) {
        return ChipResponse.detail(chipService.confirm(sessionId, request.token(), request.uid(), request.model()));
    }

    @GetMapping("/chips")
    @Operation(summary = "Lister mes puces", description = "Avec organizationId : celles de l'organisation "
            + "(ORGANIZATION_CARDS_MANAGE). Filtre facultatif par carte numérique.")
    @ApiResponse(responseCode = "403", description = "Permission ORGANIZATION_CARDS_MANAGE requise")
    PageResponse<ChipResponse> list(
            @Parameter(description = "Organisation propriétaire") @RequestParam(required = false) UUID organizationId,
            @Parameter(description = "Carte numérique") @RequestParam(required = false) UUID digitalCardId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(chipService.list(organizationId, digitalCardId, pageable), ChipResponse::summary);
    }

    @GetMapping("/chips/{chipId}")
    @Operation(summary = "Détail et historique d'une puce")
    @ApiResponse(responseCode = "404", description = "Puce introuvable ou inaccessible")
    ChipResponse get(@PathVariable UUID chipId) {
        return ChipResponse.detail(chipService.get(chipId));
    }

    @PostMapping("/chips/{chipId}/deactivate")
    @Operation(summary = "Désactiver une puce", description = "Perte, vol ou dommage. La puce écrite ouvre toujours "
            + "l'URL publique de la carte : suspendre la carte numérique pour la rendre inaccessible.")
    @ApiResponse(responseCode = "404", description = "Puce introuvable ou inaccessible")
    @ApiResponse(responseCode = "422", description = "Puce déjà inactive")
    ChipResponse deactivate(@PathVariable UUID chipId, @Valid @RequestBody(required = false) DeactivateChipRequest request) {
        String reason = request == null || request.reason() == null || request.reason().isBlank()
                ? null : request.reason().strip();
        return ChipResponse.detail(chipService.deactivate(chipId, reason));
    }
}
