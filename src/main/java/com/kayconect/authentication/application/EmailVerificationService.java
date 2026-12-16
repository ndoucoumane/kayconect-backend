package com.kayconect.authentication.application;

import com.kayconect.authentication.config.AuthenticationProperties;
import com.kayconect.authentication.domain.OneTimeToken;
import com.kayconect.authentication.domain.OneTimeTokenPurpose;
import com.kayconect.authentication.infrastructure.UserCredentialsRepository;
import com.kayconect.identity.UserService;
import com.kayconect.identity.UserStatus;
import com.kayconect.identity.UserSummary;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vérification de l'adresse email. La vérification active un compte en attente.
 */
@Service
@Transactional
public class EmailVerificationService {

    private final OneTimeTokenService oneTimeTokenService;
    private final UserCredentialsRepository credentialsRepository;
    private final UserService userService;
    private final AccountLinks accountLinks;
    private final ApplicationEventPublisher eventPublisher;
    private final AuthenticationProperties properties;
    private final Clock clock;

    EmailVerificationService(
            OneTimeTokenService oneTimeTokenService,
            UserCredentialsRepository credentialsRepository,
            UserService userService,
            AccountLinks accountLinks,
            ApplicationEventPublisher eventPublisher,
            AuthenticationProperties properties,
            Clock clock) {
        this.oneTimeTokenService = oneTimeTokenService;
        this.credentialsRepository = credentialsRepository;
        this.userService = userService;
        this.accountLinks = accountLinks;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.clock = clock;
    }

    void sendVerification(UserSummary user) {
        String token = oneTimeTokenService.issue(
                user.id(), OneTimeTokenPurpose.EMAIL_VERIFICATION, properties.emailVerificationTtl());
        eventPublisher.publishEvent(new AccountEmail(
                AccountEmail.Type.EMAIL_VERIFICATION, user.email(), user.firstName(),
                accountLinks.emailVerification(token)));
    }

    public void verify(String token) {
        OneTimeToken verification = oneTimeTokenService.requireUsable(token, OneTimeTokenPurpose.EMAIL_VERIFICATION);
        oneTimeTokenService.consume(verification);
        markVerified(verification.getUserId());
    }

    /**
     * Renvoie l'email de vérification. Silencieux si l'adresse est inconnue, déjà vérifiée ou si un
     * email vient d'être envoyé : la réponse ne révèle rien sur l'existence du compte.
     */
    public void resend(String email) {
        userService.findByEmail(email)
                .filter(user -> user.status() == UserStatus.PENDING_VERIFICATION)
                .filter(user -> credentialsRepository.findByUserId(user.id()).isPresent())
                .filter(user -> !oneTimeTokenService.issuedRecently(user.id(), OneTimeTokenPurpose.EMAIL_VERIFICATION,
                        properties.emailVerificationTtl(), properties.emailResendCooldown()))
                .ifPresent(this::sendVerification);
    }

    /** Marque l'email comme vérifié et active le compte s'il était en attente. */
    void markVerified(UUID userId) {
        credentialsRepository.findByUserId(userId)
                .ifPresent(credentials -> credentials.markEmailVerified(clock.instant().truncatedTo(ChronoUnit.MICROS)));
        if (userService.getUser(userId).status() == UserStatus.PENDING_VERIFICATION) {
            userService.changeStatus(userId, UserStatus.ACTIVE);
        }
        oneTimeTokenService.revokePending(userId, OneTimeTokenPurpose.EMAIL_VERIFICATION);
    }
}
