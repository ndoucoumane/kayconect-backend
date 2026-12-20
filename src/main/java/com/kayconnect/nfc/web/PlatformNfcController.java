package com.kayconnect.nfc.web;

import com.kayconnect.nfc.application.NfcChipService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/nfc/chips")
@Tag(name = "Administration — NFC", description = "Atelier KayConnect : puces des cartes physiques (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformNfcController {

    private final NfcChipService chipService;

    PlatformNfcController(NfcChipService chipService) {
        this.chipService = chipService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Associer la puce d'une carte physique", description = "À la fabrication, ou en remplacement "
            + "d'une puce de la même carte (replacesChipId). L'URL écrite est celle de la carte numérique liée.")
    @ApiResponse(responseCode = "404", description = "Carte physique ou puce remplacée introuvable")
    @ApiResponse(responseCode = "409", description = "Puce déjà associée, ou carte physique déjà équipée")
    @ApiResponse(responseCode = "422", description = "Carte sans NFC, UID invalide, puce d'une autre carte")
    ChipResponse associate(@Valid @RequestBody WorkshopChipRequest request) {
        return ChipResponse.detail(chipService.associateInWorkshop(request.physicalCardId(), request.uid(),
                request.model(), request.replacesChipId()));
    }

    @GetMapping
    @Operation(summary = "Rechercher une puce par UID", description = "Toutes ses associations, présentes et passées.")
    List<ChipResponse> findByUid(@RequestParam String uid) {
        return chipService.findByUid(uid).stream().map(ChipResponse::summary).toList();
    }
}
