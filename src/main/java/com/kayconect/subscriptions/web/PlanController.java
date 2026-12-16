package com.kayconect.subscriptions.web;

import com.kayconect.subscriptions.application.PlanCatalogService;
import com.kayconect.subscriptions.domain.PlanScope;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Abonnements")
public class PlanController {

    private final PlanCatalogService catalogService;

    PlanController(PlanCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/api/v1/public/plans")
    @Operation(summary = "Offres disponibles", description = "Sans authentification (page de tarifs). Tarifs en XOF.")
    List<PlanResponse> list(@RequestParam(required = false) PlanScope scope) {
        return catalogService.available(scope).stream().map(PlanResponse::from).toList();
    }
}
