package com.kayconnect.invoicing.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.invoicing.application.InvoiceQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/invoices")
@Tag(name = "Factures", description = "Factures personnelles, ou d'une organisation (paramètre organizationId)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
public class InvoiceController {

    private final InvoiceQueryService queryService;

    InvoiceController(InvoiceQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    @Operation(summary = "Lister mes factures", description = "Avec organizationId : celles de l'organisation (BILLING_MANAGE).")
    @ApiResponse(responseCode = "403", description = "Permission BILLING_MANAGE requise")
    PageResponse<InvoiceResponse> list(
            @Parameter(description = "Organisation cliente") @RequestParam(required = false) UUID organizationId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(queryService.list(organizationId, pageable), InvoiceResponse::summary);
    }

    @GetMapping("/{invoiceId}")
    @Operation(summary = "Détail d'une facture")
    @ApiResponse(responseCode = "404", description = "Facture introuvable ou inaccessible")
    InvoiceResponse get(@PathVariable UUID invoiceId) {
        return InvoiceResponse.detail(queryService.get(invoiceId));
    }

    @GetMapping(value = "/{invoiceId}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Télécharger la facture (PDF)")
    @ApiResponse(responseCode = "404", description = "Facture introuvable ou inaccessible")
    ResponseEntity<byte[]> pdf(@PathVariable UUID invoiceId) {
        InvoiceQueryService.InvoicePdf pdf = queryService.pdf(invoiceId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(pdf.number() + ".pdf").build().toString())
                .body(pdf.content());
    }
}
