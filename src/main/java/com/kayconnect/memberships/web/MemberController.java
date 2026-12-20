package com.kayconnect.memberships.web;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.common.web.PageResponse;
import com.kayconnect.memberships.application.MemberManagementService;
import com.kayconnect.memberships.application.UnitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/members")
@Tag(name = "Membres", description = "Collaborateurs d'une organisation (l'ajout se fait par invitation)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Compte inactif ou permission insuffisante")
@ApiResponse(responseCode = "404", description = "Organisation introuvable ou inaccessible")
public class MemberController {

    private final MemberManagementService memberManagementService;
    private final UnitService unitService;

    MemberController(MemberManagementService memberManagementService, UnitService unitService) {
        this.memberManagementService = memberManagementService;
        this.unitService = unitService;
    }

    @GetMapping
    @Operation(summary = "Lister les membres actifs", description = "Permission MEMBER_READ. Tri par date d'arrivée.")
    PageResponse<MemberResponse> listMembers(
            @PathVariable UUID organizationId,
            @Parameter(description = "Filtre par rôle") @RequestParam(required = false) OrganizationRole role,
            @Parameter(description = "Filtre par département ou équipe") @RequestParam(required = false) UUID unitId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(
                memberManagementService.listMembers(organizationId, role, unitId, pageable), MemberResponse::from);
    }

    @PatchMapping("/{membershipId}")
    @Operation(summary = "Modifier le rôle d'un membre",
            description = "Permission MEMBER_MANAGE ; toucher au rôle propriétaire exige MEMBER_MANAGE_OWNERS.")
    @ApiResponse(responseCode = "409", description = "Le dernier propriétaire ne peut pas être rétrogradé")
    MemberResponse changeRole(
            @PathVariable UUID organizationId,
            @PathVariable UUID membershipId,
            @Valid @RequestBody ChangeMemberRoleRequest request) {
        return MemberResponse.from(memberManagementService.changeRole(organizationId, membershipId, request.role()));
    }

    @PutMapping("/{membershipId}/units")
    @Operation(summary = "Affecter à un département et des équipes", description = "Permission TEAM_MANAGE. Remplace l'affectation.")
    @ApiResponse(responseCode = "422", description = "Type d'unité incohérent")
    List<UnitResponse> assignUnits(
            @PathVariable UUID organizationId,
            @PathVariable UUID membershipId,
            @Valid @RequestBody MemberUnitsRequest request) {
        return unitService.assign(organizationId, membershipId, request.departmentId(), request.teamIds()).stream()
                .map(UnitResponse::from).toList();
    }

    @DeleteMapping("/{membershipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Retirer un membre",
            description = "Retrait logique. Ses cartes d'entreprise sont suspendues et retirées de son nom.")
    @ApiResponse(responseCode = "409", description = "Le dernier propriétaire ne peut pas être retiré")
    void removeMember(@PathVariable UUID organizationId, @PathVariable UUID membershipId) {
        memberManagementService.removeMember(organizationId, membershipId);
    }

    @PostMapping("/me/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Quitter l'organisation", description = "Impossible pour le dernier propriétaire.")
    @ApiResponse(responseCode = "409", description = "Dernier propriétaire")
    void leave(@PathVariable UUID organizationId) {
        memberManagementService.leave(organizationId);
    }
}
