package com.kayconnect.memberships.web;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.memberships.application.UnitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/units")
@Tag(name = "Départements et équipes")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Permission insuffisante")
@ApiResponse(responseCode = "404", description = "Organisation ou unité introuvable")
public class UnitController {

    private final UnitService unitService;

    UnitController(UnitService unitService) {
        this.unitService = unitService;
    }

    @GetMapping
    @Operation(summary = "Lister les départements et équipes", description = "Permission MEMBER_READ.")
    List<UnitResponse> list(@PathVariable UUID organizationId) {
        return unitService.list(organizationId).stream().map(UnitResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un département ou une équipe", description = "Permission TEAM_MANAGE.")
    @ApiResponse(responseCode = "409", description = "Nom déjà utilisé")
    UnitResponse create(@PathVariable UUID organizationId, @Valid @RequestBody UnitRequest request) {
        if (request.type() == null) {
            throw new BusinessRuleException("UNIT_TYPE_REQUIRED", "Le type (DEPARTMENT ou TEAM) est obligatoire.");
        }
        return UnitResponse.from(unitService.create(organizationId, request.type(), request.name(),
                request.description(), request.parentId()));
    }

    @PutMapping("/{unitId}")
    @Operation(summary = "Modifier un département ou une équipe")
    UnitResponse update(@PathVariable UUID organizationId, @PathVariable UUID unitId, @Valid @RequestBody UnitRequest request) {
        return UnitResponse.from(unitService.update(organizationId, unitId, request.name(), request.description(),
                request.parentId()));
    }

    @DeleteMapping("/{unitId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un département ou une équipe", description = "Un département doit être vide d'équipes.")
    @ApiResponse(responseCode = "409", description = "Département non vide")
    void delete(@PathVariable UUID organizationId, @PathVariable UUID unitId) {
        unitService.delete(organizationId, unitId);
    }
}
