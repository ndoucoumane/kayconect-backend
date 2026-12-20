package com.kayconnect.design.web;

import com.kayconnect.design.application.TemplateAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/design/templates")
@Tag(name = "Administration — modèles", description = "Gestion du catalogue (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformTemplateController {

    private final TemplateAdminService adminService;

    PlatformTemplateController(TemplateAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    @Operation(summary = "Lister tous les modèles", description = "Brouillons, publiés et retirés.")
    List<TemplateResponse> list() {
        return adminService.listAll().stream().map(TemplateResponse::forAdministration).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un modèle (brouillon, version 1)")
    @ApiResponse(responseCode = "409", description = "Clé déjà utilisée")
    @ApiResponse(responseCode = "422", description = "Clé ou design invalide")
    TemplateResponse create(@Valid @RequestBody CreateTemplateRequest request) {
        return TemplateResponse.forAdministration(adminService.create(request.key(), request.toMetadata(), request.design()));
    }

    @GetMapping("/{key}")
    @Operation(summary = "Consulter un modèle")
    @ApiResponse(responseCode = "404", description = "Modèle introuvable")
    TemplateResponse get(@PathVariable String key) {
        return TemplateResponse.forAdministration(adminService.get(key));
    }

    @PutMapping("/{key}")
    @Operation(summary = "Modifier les informations du modèle", description = "Nom, description, catégorie, niveau, ordre.")
    TemplateResponse updateMetadata(@PathVariable String key, @Valid @RequestBody TemplateMetadataRequest request) {
        return TemplateResponse.forAdministration(adminService.updateMetadata(key, request.toMetadata()));
    }

    @PostMapping("/{key}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Publier une nouvelle version du design",
            description = "Immuable. Les cartes existantes conservent leur version.")
    @ApiResponse(responseCode = "422", description = "Design invalide ou modèle retiré")
    TemplateResponse addVersion(@PathVariable String key, @Valid @RequestBody TemplateVersionRequest request) {
        return TemplateResponse.forAdministration(adminService.addVersion(key, request.design()));
    }

    @PostMapping("/{key}/publish")
    @Operation(summary = "Ajouter au catalogue")
    TemplateResponse publish(@PathVariable String key) {
        return TemplateResponse.forAdministration(adminService.publish(key));
    }

    @PostMapping("/{key}/retire")
    @Operation(summary = "Retirer du catalogue", description = "Les cartes qui l'utilisent le conservent.")
    @ApiResponse(responseCode = "422", description = "Modèle par défaut ou déjà retiré")
    TemplateResponse retire(@PathVariable String key) {
        return TemplateResponse.forAdministration(adminService.retire(key));
    }
}
