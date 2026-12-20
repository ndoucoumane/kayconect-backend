package com.kayconnect.authentication.web;

import com.kayconnect.authentication.application.AccountService;
import com.kayconnect.authentication.application.PasswordService;
import com.kayconnect.authentication.application.SessionService;
import com.kayconnect.common.security.AuthenticatedUser;
import com.kayconnect.common.security.CurrentUserProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
@Tag(name = "Mon compte", description = "Profil, mot de passe et appareils connectés de l'utilisateur courant")
@ApiResponse(responseCode = "401", description = "Non authentifié ou session révoquée")
public class AccountController {

    private final AccountService accountService;
    private final PasswordService passwordService;
    private final SessionService sessionService;
    private final CurrentUserProvider currentUserProvider;

    AccountController(
            AccountService accountService,
            PasswordService passwordService,
            SessionService sessionService,
            CurrentUserProvider currentUserProvider) {
        this.accountService = accountService;
        this.passwordService = passwordService;
        this.sessionService = sessionService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    @Operation(summary = "Consulter mon profil")
    @ApiResponse(responseCode = "200", description = "Profil")
    AccountResponse get() {
        return AccountResponse.from(accountService.get(currentUserProvider.requireCurrentUserId()));
    }

    @PutMapping
    @Operation(summary = "Modifier mes informations personnelles", description = "Remplacement complet ; l'email n'est pas modifiable.")
    @ApiResponse(responseCode = "200", description = "Profil modifié")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    AccountResponse update(@Valid @RequestBody UpdateAccountRequest request) {
        return AccountResponse.from(accountService.update(currentUserProvider.requireCurrentUserId(), request.toCommand()));
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Changer mon mot de passe", description = "Les autres sessions sont déconnectées.")
    @ApiResponse(responseCode = "204", description = "Mot de passe modifié")
    @ApiResponse(responseCode = "422", description = "Mot de passe actuel incorrect, inchangé ou trop faible")
    void changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser();
        passwordService.changePassword(user.userId(), user.sessionId(), request.currentPassword(), request.newPassword());
    }

    @GetMapping("/sessions")
    @Operation(summary = "Lister mes sessions actives (appareils connectés)")
    @ApiResponse(responseCode = "200", description = "Sessions, la plus récemment utilisée en premier")
    List<SessionResponse> sessions() {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser();
        return sessionService.activeSessions(user.userId(), user.sessionId()).stream()
                .map(SessionResponse::from)
                .toList();
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Déconnecter un appareil")
    @ApiResponse(responseCode = "204", description = "Session révoquée")
    @ApiResponse(responseCode = "404", description = "Session introuvable")
    void revokeSession(@PathVariable UUID sessionId) {
        sessionService.revokeOwnSession(currentUserProvider.requireCurrentUserId(), sessionId);
    }
}
