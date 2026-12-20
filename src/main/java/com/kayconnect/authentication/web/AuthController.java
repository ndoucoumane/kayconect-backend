package com.kayconnect.authentication.web;

import com.kayconnect.authentication.application.AuthenticationService;
import com.kayconnect.authentication.application.EmailVerificationService;
import com.kayconnect.authentication.application.PasswordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Clock;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@SecurityRequirements
@Tag(name = "Authentification", description = "Inscription, connexion, tokens et récupération de compte")
@ApiResponse(responseCode = "400", description = "Données invalides")
public class AuthController {

    private static final String ACCEPTED_MESSAGE =
            "Si cette adresse correspond à un compte, un email vient d'être envoyé.";

    private final AuthenticationService authenticationService;
    private final EmailVerificationService emailVerificationService;
    private final PasswordService passwordService;
    private final Clock clock;

    AuthController(
            AuthenticationService authenticationService,
            EmailVerificationService emailVerificationService,
            PasswordService passwordService,
            Clock clock) {
        this.authenticationService = authenticationService;
        this.emailVerificationService = emailVerificationService;
        this.passwordService = passwordService;
        this.clock = clock;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Créer un compte",
            description = "Réponse identique que l'adresse soit libre ou déjà utilisée (anti-énumération). "
                    + "Un email de vérification est envoyé ; le compte reste en attente jusqu'à vérification.")
    @ApiResponse(responseCode = "202", description = "Demande prise en compte")
    @ApiResponse(responseCode = "422", description = "Mot de passe trop faible (WEAK_PASSWORD)")
    MessageResponse register(@Valid @RequestBody RegisterRequest request) {
        authenticationService.register(request.toCommand());
        return new MessageResponse("Inscription prise en compte. Consultez votre boîte mail pour confirmer votre adresse.");
    }

    @PostMapping("/login")
    @Operation(summary = "Se connecter", description = "Ouvre une session et renvoie un access token et un refresh token.")
    @ApiResponse(responseCode = "200", description = "Connecté")
    @ApiResponse(responseCode = "401", description = "Identifiants incorrects (INVALID_CREDENTIALS)")
    @ApiResponse(responseCode = "403", description = "Compte suspendu ou désactivé")
    @ApiResponse(responseCode = "429", description = "Trop de tentatives : compte temporairement verrouillé")
    AuthTokensResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return AuthTokensResponse.from(authenticationService.login(
                request.email(), request.password(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT), httpRequest.getRemoteAddr()), clock.instant());
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renouveler les tokens",
            description = "Rotation : le refresh token fourni est invalidé et remplacé. Réutiliser un ancien "
                    + "refresh token révoque la session.")
    @ApiResponse(responseCode = "200", description = "Nouveaux tokens")
    @ApiResponse(responseCode = "401", description = "Refresh token invalide, expiré ou révoqué")
    AuthTokensResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return AuthTokensResponse.from(authenticationService.refresh(request.refreshToken()), clock.instant());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Se déconnecter", description = "Révoque la session du refresh token. Idempotent.")
    @ApiResponse(responseCode = "204", description = "Session révoquée")
    void logout(@Valid @RequestBody RefreshTokenRequest request) {
        authenticationService.logout(request.refreshToken());
    }

    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Vérifier l'adresse email", description = "Active le compte en attente.")
    @ApiResponse(responseCode = "204", description = "Adresse vérifiée")
    @ApiResponse(responseCode = "422", description = "Lien invalide ou expiré (INVALID_TOKEN)")
    void verifyEmail(@Valid @RequestBody TokenRequest request) {
        emailVerificationService.verify(request.token());
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Renvoyer l'email de vérification")
    @ApiResponse(responseCode = "202", description = "Demande prise en compte")
    MessageResponse resendVerification(@Valid @RequestBody EmailRequest request) {
        emailVerificationService.resend(request.email());
        return new MessageResponse(ACCEPTED_MESSAGE);
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Mot de passe oublié", description = "Envoie un lien de réinitialisation valable 1 heure.")
    @ApiResponse(responseCode = "202", description = "Demande prise en compte")
    MessageResponse forgotPassword(@Valid @RequestBody EmailRequest request) {
        passwordService.requestReset(request.email());
        return new MessageResponse(ACCEPTED_MESSAGE);
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Réinitialiser le mot de passe", description = "Toutes les sessions sont déconnectées.")
    @ApiResponse(responseCode = "204", description = "Mot de passe réinitialisé")
    @ApiResponse(responseCode = "422", description = "Lien invalide ou expiré, ou mot de passe trop faible")
    void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordService.resetPassword(request.token(), request.newPassword());
    }
}
