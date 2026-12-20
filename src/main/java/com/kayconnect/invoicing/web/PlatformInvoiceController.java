package com.kayconnect.invoicing.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.invoicing.application.InvoiceQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Administration — factures", description = "Factures émises (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformInvoiceController {

    private final InvoiceQueryService queryService;

    PlatformInvoiceController(InvoiceQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/api/v1/platform/invoices")
    @Operation(summary = "Rechercher des factures", description = "Toutes les factures, ou par numéro exact.")
    PageResponse<InvoiceResponse> search(@RequestParam(required = false) String number,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(queryService.search(number, pageable), InvoiceResponse::summary);
    }
}
