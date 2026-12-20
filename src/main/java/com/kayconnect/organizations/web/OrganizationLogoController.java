package com.kayconnect.organizations.web;

import com.kayconnect.organizations.application.OrganizationLogoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/logo")
@Tag(name = "Organisations")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Permission BRANDING_MANAGE requise")
@ApiResponse(responseCode = "404", description = "Organisation introuvable ou inaccessible")
public class OrganizationLogoController {

    private final OrganizationLogoService logoService;

    OrganizationLogoController(OrganizationLogoService logoService) {
        this.logoService = logoService;
    }

    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Définir le logo", description = "PNG, JPEG ou WebP, 2 Mo maximum (SVG refusé).")
    @ApiResponse(responseCode = "422", description = "Type non autorisé, fichier vide ou trop volumineux")
    OrganizationResponse replaceLogo(@PathVariable UUID organizationId, @RequestPart("file") MultipartFile file)
            throws IOException {
        return OrganizationResponse.from(logoService.replaceLogo(organizationId, file.getBytes()));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Retirer le logo")
    void removeLogo(@PathVariable UUID organizationId) {
        logoService.removeLogo(organizationId);
    }
}
