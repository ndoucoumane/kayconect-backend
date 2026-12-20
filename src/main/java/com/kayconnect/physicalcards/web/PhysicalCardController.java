package com.kayconnect.physicalcards.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.physicalcards.application.PhysicalCardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Cartes physiques")
@ApiResponse(responseCode = "401", description = "Non authentifié")
public class PhysicalCardController {

    private final PhysicalCardService physicalCardService;

    PhysicalCardController(PhysicalCardService physicalCardService) {
        this.physicalCardService = physicalCardService;
    }

    @GetMapping("/api/v1/physical-cards")
    @Operation(summary = "Lister mes cartes physiques", description = "Exemplaires payés et la carte numérique liée. "
            + "Avec organizationId : ceux de l'organisation (BILLING_MANAGE).")
    @ApiResponse(responseCode = "403", description = "Permission BILLING_MANAGE requise")
    PageResponse<PhysicalCardResponse> list(
            @Parameter(description = "Organisation propriétaire") @RequestParam(required = false) UUID organizationId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(physicalCardService.list(organizationId, pageable), PhysicalCardResponse::from);
    }
}
