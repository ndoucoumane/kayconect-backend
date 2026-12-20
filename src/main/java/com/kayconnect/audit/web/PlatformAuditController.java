package com.kayconnect.audit.web;

import com.kayconnect.audit.application.AuditQueryService;
import com.kayconnect.common.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/audit-events")
@Tag(name = "Administration — audit", description = "Journal d'audit en ajout seul, chaîné par empreintes (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformAuditController {

    private final AuditQueryService queryService;

    PlatformAuditController(AuditQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    @Operation(summary = "Rechercher dans le journal", description = "Plus récentes d'abord. Période [from, to).")
    PageResponse<AuditEventResponse> search(@RequestParam(required = false) UUID actorId,
            @RequestParam(required = false) String action, @RequestParam(required = false) String targetType,
            @RequestParam(required = false) String targetId, @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to,
            @ParameterObject @PageableDefault(size = 50) Pageable pageable) {
        return PageResponse.from(queryService.search(new AuditQueryService.Filter(actorId, action, targetType, targetId,
                organizationId, from, to), pageable), AuditEventResponse::from);
    }

    public record VerificationResponse(long checkedEntries, boolean valid, Long firstInvalidSequence, String lastHash) {
    }

    @GetMapping("/verification")
    @Operation(summary = "Vérifier l'intégrité du journal", description = "Recalcule chaque empreinte et son chaînage : "
            + "toute entrée modifiée ou supprimée est détectée. Conserver lastHash hors de la base permet de "
            + "détecter aussi la suppression des dernières entrées.")
    VerificationResponse verify() {
        AuditQueryService.Verification result = queryService.verify();
        return new VerificationResponse(result.checkedEntries(), result.valid(), result.firstInvalidSequence(),
                result.lastHash());
    }
}
