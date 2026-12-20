package com.kayconnect.authentication.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authentication.config.AuthenticationProperties;
import com.kayconnect.authentication.domain.OneTimeToken;
import com.kayconnect.authentication.domain.OneTimeTokenPurpose;
import com.kayconnect.authentication.domain.SessionRevocationReason;
import com.kayconnect.authentication.domain.UserCredentials;
import com.kayconnect.authentication.infrastructure.UserCredentialsRepository;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.identity.UserService;
import com.kayconnect.identity.UserSummary;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mot de passe oublié, réinitialisation et changement de mot de passe.
 */
@Service
@Transactional
public class PasswordService {

    private final OneTimeTokenService oneTimeTokenService;
    private final UserCredentialsRepository credentialsRepository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final SessionService sessionService;
    private final EmailVerificationService emailVerificationService;
    private final AccountLinks accountLinks;
    private final ApplicationEventPublisher eventPublisher;
    private final AuthenticationProperties properties;
    private final Clock clock;
    private final AuditLog auditLog;

    PasswordService(
            OneTimeTokenService oneTimeTokenService,
            UserCredentialsRepository credentialsRepository,
            UserService userService,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            SessionService sessionService,
            EmailVerificationService emailVerificationService,
            AccountLinks accountLinks,
            ApplicationEventPublisher eventPublisher,
            AuthenticationProperties properties,
            Clock clock, AuditLog auditLog) {
        this.auditLog = auditLog;
        this.oneTimeTokenService = oneTimeTokenService;
        this.credentialsRepository = credentialsRepository;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.sessionService = sessionService;
        this.emailVerificationService = emailVerificationService;
        this.accountLinks = accountLinks;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Envoie un lien de réinitialisation. Silencieux si l'adresse est inconnue, si le compte est
     * suspendu ou désactivé, ou si un lien vient d'être envoyé.
     */
    public void requestReset(String email) {
        userService.findByEmail(email)
                .filter(user -> user.status().canJoinOrganization())
                .filter(user -> credentialsRepository.findByUserId(user.id()).isPresent())
                .filter(user -> !oneTimeTokenService.issuedRecently(user.id(), OneTimeTokenPurpose.PASSWORD_RESET,
                        properties.passwordResetTtl(), properties.emailResendCooldown()))
                .ifPresent(user -> {
                    String token = oneTimeTokenService.issue(
                            user.id(), OneTimeTokenPurpose.PASSWORD_RESET, properties.passwordResetTtl());
                    eventPublisher.publishEvent(new AccountEmail(
                            AccountEmail.Type.PASSWORD_RESET, user.email(), user.firstName(),
                            accountLinks.passwordReset(token)));
                });
    }

    /**
     * Réinitialise le mot de passe : toutes les sessions sont révoquées. Le lien prouve le contrôle de
     * la boîte mail, l'adresse est donc aussi considérée comme vérifiée.
     */
    public void resetPassword(String token, String newPassword) {
        OneTimeToken reset = oneTimeTokenService.requireUsable(token, OneTimeTokenPurpose.PASSWORD_RESET);
        UserSummary user = userService.getUser(reset.getUserId());
        passwordPolicy.check(newPassword, user.email());

        oneTimeTokenService.consume(reset);
        UserCredentials credentials = requireCredentials(user.id());
        credentials.changePassword(passwordEncoder.encode(newPassword), now());
        sessionService.revokeAll(user.id(), SessionRevocationReason.PASSWORD_RESET, null);
        emailVerificationService.markVerified(user.id());
        notifyPasswordChanged(user);
        auditLog.record("PASSWORD_RESET", "USER", user.id(), null);
    }

    /**
     * Change le mot de passe de l'utilisateur connecté ; ses autres sessions sont révoquées.
     */
    public void changePassword(UUID userId, UUID currentSessionId, String currentPassword, String newPassword) {
        UserSummary user = userService.getUser(userId);
        UserCredentials credentials = requireCredentials(userId);
        if (!passwordEncoder.matches(currentPassword, credentials.getPasswordHash())) {
            throw new BusinessRuleException("INVALID_CURRENT_PASSWORD", "Le mot de passe actuel est incorrect.");
        }
        if (passwordEncoder.matches(newPassword, credentials.getPasswordHash())) {
            throw new BusinessRuleException("PASSWORD_UNCHANGED", "Le nouveau mot de passe doit être différent de l'actuel.");
        }
        passwordPolicy.check(newPassword, user.email());

        credentials.changePassword(passwordEncoder.encode(newPassword), now());
        sessionService.revokeAll(userId, SessionRevocationReason.PASSWORD_CHANGED, currentSessionId);
        oneTimeTokenService.revokePending(userId, OneTimeTokenPurpose.PASSWORD_RESET);
        notifyPasswordChanged(user);
        auditLog.record("PASSWORD_CHANGED", "USER", userId, null);
    }

    private UserCredentials requireCredentials(UUID userId) {
        return credentialsRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("CREDENTIALS_NOT_FOUND", "Identifiants introuvables."));
    }

    private void notifyPasswordChanged(UserSummary user) {
        eventPublisher.publishEvent(new AccountEmail(
                AccountEmail.Type.PASSWORD_CHANGED, user.email(), user.firstName(), accountLinks.login()));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
