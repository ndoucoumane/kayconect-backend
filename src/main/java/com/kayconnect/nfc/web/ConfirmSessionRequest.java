package com.kayconnect.nfc.web;

import com.kayconnect.nfc.domain.ChipModel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ConfirmSessionRequest(
        @Schema(description = "Jeton reçu à l'ouverture de la session") @NotBlank @Size(max = 100) String token,
        @Schema(description = "UID lu sur la puce écrite (identification seulement)", example = "04:A2:3B:4C:5D:6E:80")
        @NotBlank @Size(max = 40) String uid,
        @NotNull ChipModel model) {
}
