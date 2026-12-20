package com.kayconnect.memberships.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.memberships.application.InvitationService;
import com.kayconnect.memberships.domain.InvitationStatus;
import io.swagger.v3.oas.annotations.Operation;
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
@RequestMapping("/api/v1/organizations/{organizationId}/invitations")
@Tag(name = "Invitations", description = "Inviter des collaborateurs (permission INVITATION_MANAGE)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Permission insuffisante")
@ApiResponse(responseCode = "404", description = "Organisation ou invitation introuvable")
public class OrganizationInvitationController {

    private final InvitationService invitationService;

    OrganizationInvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Inviter un collaborateur", description = "Envoie un lien valable 7 jours. Inviter un propriétaire exige MEMBER_MANAGE_OWNERS.")
    @ApiResponse(responseCode = "409", description = "Déjà membre ou invitation déjà en attente")
    InvitationResponse invite(@PathVariable UUID organizationId, @Valid @RequestBody InvitationRequest request) {
        return InvitationResponse.from(invitationService.invite(organizationId, request.email(), request.role()));
    }

    @GetMapping
    @Operation(summary = "Lister les invitations", description = "Les plus récentes en premier ; filtre par statut.")
    PageResponse<InvitationResponse> list(
            @PathVariable UUID organizationId,
            @RequestParam(required = false) InvitationStatus status,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(invitationService.list(organizationId, status, pageable), InvitationResponse::from);
    }

    @PostMapping("/{invitationId}/resend")
    @Operation(summary = "Renvoyer une invitation", description = "Nouveau lien (l'ancien devient invalide), nouvelle échéance.")
    @ApiResponse(responseCode = "422", description = "Invitation non en attente ou renvoyée il y a moins d'une minute")
    InvitationResponse resend(@PathVariable UUID organizationId, @PathVariable UUID invitationId) {
        return InvitationResponse.from(invitationService.resend(organizationId, invitationId));
    }

    @PostMapping("/{invitationId}/revoke")
    @Operation(summary = "Révoquer une invitation")
    @ApiResponse(responseCode = "422", description = "Invitation non en attente")
    InvitationResponse revoke(@PathVariable UUID organizationId, @PathVariable UUID invitationId) {
        return InvitationResponse.from(invitationService.revoke(organizationId, invitationId));
    }
}
