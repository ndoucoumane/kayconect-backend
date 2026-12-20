package com.kayconnect.memberships.web;

import com.kayconnect.memberships.application.InvitationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/invitations")
@Tag(name = "Mes invitations", description = "Invitations reçues par l'utilisateur courant (compte vérifié requis)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Compte non actif (email à vérifier)")
public class MyInvitationController {

    private final InvitationService invitationService;

    MyInvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @GetMapping
    @Operation(summary = "Mes invitations en attente")
    List<InvitationResponse> mine() {
        return invitationService.myInvitations().stream().map(InvitationResponse::from).toList();
    }

    @PostMapping("/resolve")
    @Operation(summary = "Ouvrir le lien reçu par email", description = "Renvoie l'invitation si elle est adressée à l'utilisateur courant.")
    @ApiResponse(responseCode = "404", description = "Lien invalide ou destiné à une autre adresse")
    InvitationResponse resolve(@Valid @RequestBody InvitationTokenRequest request) {
        return InvitationResponse.from(invitationService.resolve(request.token()));
    }

    @PostMapping("/{invitationId}/accept")
    @Operation(summary = "Accepter une invitation", description = "Crée l'appartenance avec le rôle prévu.")
    @ApiResponse(responseCode = "404", description = "Invitation introuvable ou destinée à une autre adresse")
    @ApiResponse(responseCode = "409", description = "Déjà membre")
    @ApiResponse(responseCode = "422", description = "Invitation expirée ou plus en attente")
    InvitationResponse accept(@PathVariable UUID invitationId) {
        return InvitationResponse.from(invitationService.accept(invitationId));
    }

    @PostMapping("/{invitationId}/decline")
    @Operation(summary = "Refuser une invitation")
    @ApiResponse(responseCode = "422", description = "Invitation expirée ou plus en attente")
    InvitationResponse decline(@PathVariable UUID invitationId) {
        return InvitationResponse.from(invitationService.decline(invitationId));
    }
}
