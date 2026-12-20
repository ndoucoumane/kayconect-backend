package com.kayconnect.memberships.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record MemberUnitsRequest(
        @Schema(description = "Département (au plus un), ou absent") UUID departmentId,
        @Schema(description = "Équipes (liste complète, remplace l'existante)") @NotNull @Size(max = 50) List<@NotNull UUID> teamIds) {
}
