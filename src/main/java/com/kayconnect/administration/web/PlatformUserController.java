package com.kayconnect.administration.web;

import com.kayconnect.administration.application.PlatformUserService;
import com.kayconnect.common.web.PageResponse;
import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/users")
@Tag(name = "Administration — utilisateurs", description = "Comptes et rôle plateforme (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformUserController {

    private final PlatformUserService userService;

    PlatformUserController(PlatformUserService userService) {
        this.userService = userService;
    }

    public record ReasonRequest(@Schema(description = "Motif, conservé au journal d'audit") @Size(max = 300) String reason) {
    }

    public record PlatformRoleRequest(@NotNull PlatformRole platformRole,
            @Schema(description = "Motif, conservé au journal d'audit") @Size(max = 300) String reason) {
    }

    @GetMapping
    @Operation(summary = "Rechercher des utilisateurs", description = "Par email, prénom ou nom, statut et rôle.")
    PageResponse<PlatformUserResponse> search(
            @Parameter(description = "Fragment de l'email, du prénom ou du nom") @RequestParam(required = false)
            String query,
            @RequestParam(required = false) UserStatus status, @RequestParam(required = false) PlatformRole platformRole,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(userService.search(query, status, platformRole, pageable), PlatformUserResponse::summary);
    }

    @GetMapping("/{userId}")
    @Operation(summary = "Détail d'un utilisateur", description = "Avec ses organisations.")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    PlatformUserResponse get(@PathVariable UUID userId) {
        return PlatformUserResponse.detail(userService.get(userId));
    }

    @PostMapping("/{userId}/suspend")
    @Operation(summary = "Suspendre un compte", description = "Connexion refusée et sessions révoquées.")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    @ApiResponse(responseCode = "422", description = "Statut incompatible, son propre compte, dernier administrateur")
    PlatformUserResponse suspend(@PathVariable UUID userId, @Valid @RequestBody(required = false) ReasonRequest request) {
        return PlatformUserResponse.detail(userService.suspend(userId, reason(request)));
    }

    @PostMapping("/{userId}/reactivate")
    @Operation(summary = "Réactiver un compte suspendu ou désactivé")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    @ApiResponse(responseCode = "422", description = "Statut incompatible ou son propre compte")
    PlatformUserResponse reactivate(@PathVariable UUID userId,
            @Valid @RequestBody(required = false) ReasonRequest request) {
        return PlatformUserResponse.detail(userService.reactivate(userId, reason(request)));
    }

    @PostMapping("/{userId}/deactivate")
    @Operation(summary = "Désactiver un compte", description = "Compte fermé, données conservées ; sessions révoquées.")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    @ApiResponse(responseCode = "422", description = "Statut incompatible, son propre compte, dernier administrateur")
    PlatformUserResponse deactivate(@PathVariable UUID userId,
            @Valid @RequestBody(required = false) ReasonRequest request) {
        return PlatformUserResponse.detail(userService.deactivate(userId, reason(request)));
    }

    @PutMapping("/{userId}/platform-role")
    @Operation(summary = "Changer le rôle plateforme", description = "Accorder ou retirer SUPER_ADMIN.")
    @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    @ApiResponse(responseCode = "422", description = "Son propre compte, ou dernier administrateur actif")
    PlatformUserResponse changePlatformRole(@PathVariable UUID userId, @Valid @RequestBody PlatformRoleRequest request) {
        return PlatformUserResponse.detail(userService.changePlatformRole(userId, request.platformRole(),
                request.reason()));
    }

    private static String reason(ReasonRequest request) {
        return request == null || request.reason() == null || request.reason().isBlank() ? null : request.reason().strip();
    }
}
