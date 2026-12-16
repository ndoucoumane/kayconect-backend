package com.kayconect.memberships.web;

import com.kayconect.authorization.OrganizationRole;
import com.kayconect.common.web.PageResponse;
import com.kayconect.memberships.application.MemberManagementService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/members")
@Tag(name = "Membres", description = "Gestion des membres d'une organisation")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Compte inactif ou permission insuffisante")
@ApiResponse(responseCode = "404", description = "Organisation introuvable ou inaccessible")
public class MemberController {

    private final MemberManagementService memberManagementService;

    MemberController(MemberManagementService memberManagementService) {
        this.memberManagementService = memberManagementService;
    }

    @GetMapping
    @Operation(summary = "Lister les membres actifs", description = "Permission MEMBER_READ. Tri par date d'arrivée.")
    @ApiResponse(responseCode = "200", description = "Page de membres")
    PageResponse<MemberResponse> listMembers(
            @PathVariable UUID organizationId,
            @Parameter(description = "Filtre optionnel par rôle") @RequestParam(required = false) OrganizationRole role,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(
                memberManagementService.listMembers(organizationId, role, pageable), MemberResponse::from);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter un utilisateur existant",
            description = "Permission MEMBER_MANAGE ; attribuer le rôle ORGANIZATION_OWNER exige MEMBER_MANAGE_OWNERS.")
    @ApiResponse(responseCode = "201", description = "Membre ajouté")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "409", description = "Déjà membre")
    @ApiResponse(responseCode = "422", description = "Compte non éligible (suspendu ou désactivé)")
    MemberResponse addMember(@PathVariable UUID organizationId, @Valid @RequestBody AddMemberRequest request) {
        return MemberResponse.from(memberManagementService.addMember(organizationId, request.email(), request.role()));
    }

    @PatchMapping("/{membershipId}")
    @Operation(summary = "Modifier le rôle d'un membre",
            description = "Permission MEMBER_MANAGE ; toucher au rôle propriétaire exige MEMBER_MANAGE_OWNERS.")
    @ApiResponse(responseCode = "200", description = "Rôle modifié")
    @ApiResponse(responseCode = "409", description = "Le dernier propriétaire ne peut pas être rétrogradé")
    MemberResponse changeRole(
            @PathVariable UUID organizationId,
            @PathVariable UUID membershipId,
            @Valid @RequestBody ChangeMemberRoleRequest request) {
        return MemberResponse.from(memberManagementService.changeRole(organizationId, membershipId, request.role()));
    }

    @DeleteMapping("/{membershipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Retirer un membre", description = "Retrait logique : l'historique est conservé.")
    @ApiResponse(responseCode = "204", description = "Membre retiré")
    @ApiResponse(responseCode = "409", description = "Le dernier propriétaire ne peut pas être retiré")
    void removeMember(@PathVariable UUID organizationId, @PathVariable UUID membershipId) {
        memberManagementService.removeMember(organizationId, membershipId);
    }
}
