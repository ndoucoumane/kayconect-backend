package com.kayconnect.authentication.application;

import com.kayconnect.authentication.config.AuthenticationProperties;
import com.kayconnect.authentication.domain.UserCredentials;
import com.kayconnect.authentication.infrastructure.UserCredentialsRepository;
import com.kayconnect.common.exception.ForbiddenException;
import com.kayconnect.common.exception.KayconnectException;
import com.kayconnect.common.exception.TooManyRequestsException;
import com.kayconnect.common.exception.UnauthorizedException;
import com.kayconnect.common.security.SecureTokens;
import com.kayconnect.identity.CreateUserCommand;
import com.kayconnect.identity.UserService;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.UserSummary;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inscription, connexion, renouvellement et déconnexion.
 *
 * <p>Protection contre l'énumération des comptes : l'inscription répond de la même façon que
 * l'email soit libre ou non, et un échec de connexion renvoie toujours le même message (avec un
 * hachage factice quand le compte n'existe pas, pour un temps de réponse comparable).
 */
@Service
@Transactional(readOnly = true)
public class AuthenticationService {

    private static final Logger log = LoggerFactory.getLogger(AuthenticationService.class);

    private final UserService userService;
    private final UserCredentialsRepository credentialsRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final SessionService sessionService;
    private final AccessTokenService accessTokenService;
    private final EmailVerificationService emailVerificationService;
    private final AccountLinks accountLinks;
    private final ApplicationEventPublisher eventPublisher;
    private final AuthenticationProperties properties;
    private final Clock clock;
    private final String dummyPasswordHash;

    AuthenticationService(
            UserService userService,
            UserCredentialsRepository credentialsRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            SessionService sessionService,
            AccessTokenService accessTokenService,
            EmailVerificationService emailVerificationService,
            AccountLinks accountLinks,
            ApplicationEventPublisher eventPublisher,
            AuthenticationProperties properties,
            Clock clock) {
        this.userService = userService;
        this.credentialsRepository = credentialsRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.sessionService = sessionService;
        this.accessTokenService = accessTokenService;
        this.emailVerificationService = emailVerificationService;
        this.accountLinks = accountLinks;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode(SecureTokens.generate());
    }

    /**
     * Crée un compte en attente de vérification et envoie l'email de vérification. Si l'adresse est
     * déjà utilisée, aucun compte n'est créé et son titulaire est prévenu par email.
     */
    @Transactional
    public void register(RegistrationCommand command) {
        passwordPolicy.check(command.password(), command.email());
        String passwordHash = passwordEncoder.encode(command.password());

        Optional<UserSummary> existing = userService.findByEmail(command.email());
        if (existing.isPresent()) {
            UserSummary user = existing.get();
            eventPublisher.publishEvent(new AccountEmail(
                    AccountEmail.Type.ACCOUNT_ALREADY_EXISTS, user.email(), user.firstName(), accountLinks.login()));
            return;
        }

        UserSummary user = userService.createUser(new CreateUserCommand(
                command.email(), command.firstName(), command.lastName(), command.phone(), command.locale()));
        credentialsRepository.save(new UserCredentials(user.id(), passwordHash, now()));
        emailVerificationService.sendVerification(user);
    }

    /**
     * Les échecs (compteur, verrouillage) sont enregistrés même si une exception est levée.
     */
    @Transactional(noRollbackFor = KayconnectException.class)
    public AuthTokens login(String email, String password, String userAgent, String ipAddress) {
        Optional<UserSummary> found = userService.findByEmail(email);
        Optional<UserCredentials> credentials = found.flatMap(user -> credentialsRepository.lockByUserId(user.id()));
        if (credentials.isEmpty()) {
            passwordEncoder.matches(password, dummyPasswordHash);
            throw invalidCredentials();
        }
        UserSummary user = found.get();
        UserCredentials userCredentials = credentials.get();
        Instant now = now();

        if (userCredentials.isLocked(now)) {
            throw new TooManyRequestsException("TOO_MANY_ATTEMPTS",
                    "Trop de tentatives de connexion. Réessayez dans quelques minutes.");
        }
        if (!passwordEncoder.matches(password, userCredentials.getPasswordHash())) {
            if (userCredentials.recordFailedLogin(
                    now, properties.maxFailedLoginAttempts(), properties.loginLockDuration())) {
                log.warn("Account {} temporarily locked after repeated failed logins", user.id());
            }
            throw invalidCredentials();
        }
        if (user.status() == UserStatus.SUSPENDED) {
            throw new ForbiddenException("ACCOUNT_SUSPENDED", "Ce compte est suspendu.");
        }
        if (user.status() == UserStatus.DEACTIVATED) {
            throw new ForbiddenException("ACCOUNT_DEACTIVATED", "Ce compte est désactivé.");
        }

        userCredentials.recordSuccessfulLogin(now);
        if (passwordEncoder.upgradeEncoding(userCredentials.getPasswordHash())) {
            userCredentials.changePassword(passwordEncoder.encode(password), now);
        }
        IssuedSession session = sessionService.open(user.id(), userAgent, ipAddress);
        return new AuthTokens(accessTokenService.issue(user.id(), session.sessionId()), session);
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthTokens refresh(String refreshToken) {
        IssuedSession session = sessionService.refresh(refreshToken);
        return new AuthTokens(accessTokenService.issue(session.userId(), session.sessionId()), session);
    }

    @Transactional
    public void logout(String refreshToken) {
        sessionService.revokeByRefreshToken(refreshToken);
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static UnauthorizedException invalidCredentials() {
        return new UnauthorizedException("INVALID_CREDENTIALS", "Email ou mot de passe incorrect.");
    }
}
