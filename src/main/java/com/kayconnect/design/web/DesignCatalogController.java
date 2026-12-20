package com.kayconnect.design.web;

import com.kayconnect.design.application.CardDesignService;
import com.kayconnect.design.application.TemplateCatalogService;
import com.kayconnect.design.config.DesignConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/design")
@Tag(name = "Design Studio", description = "Catalogue de modèles et aperçu")
@ApiResponse(responseCode = "401", description = "Non authentifié")
public class DesignCatalogController {

    private final TemplateCatalogService catalogService;
    private final CardDesignService cardDesignService;

    DesignCatalogController(TemplateCatalogService catalogService, CardDesignService cardDesignService) {
        this.catalogService = catalogService;
        this.cardDesignService = cardDesignService;
    }

    @GetMapping("/templates")
    @Operation(summary = "Catalogue des modèles publiés", description = "Avec l'aperçu de leur configuration et l'accès selon l'offre.")
    List<TemplateResponse> catalog() {
        return catalogService.list().stream()
                .map(entry -> TemplateResponse.forCatalog(entry.view(), entry.accessible()))
                .toList();
    }

    @GetMapping("/templates/{key}")
    @Operation(summary = "Consulter un modèle publié")
    @ApiResponse(responseCode = "404", description = "Modèle introuvable ou non publié")
    TemplateResponse template(@PathVariable String key) {
        TemplateCatalogService.CatalogEntry entry = catalogService.get(key);
        return TemplateResponse.forCatalog(entry.view(), entry.accessible());
    }

    @PostMapping("/preview")
    @Operation(summary = "Prévisualiser un design", description = "Applique et valide les personnalisations sans rien enregistrer.")
    @ApiResponse(responseCode = "422", description = "Design invalide ou modèle indisponible")
    DesignConfig preview(@Valid @RequestBody DesignPreviewRequest request) {
        return cardDesignService.preview(request.templateKey(), request.overrides());
    }
}
