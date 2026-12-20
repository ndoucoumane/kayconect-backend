package com.kayconnect.identity;

import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.identity.domain.User;
import com.kayconnect.identity.infrastructure.UserRepository;
import jakarta.validation.Valid;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

/**
 * Gestion des utilisateurs. Point d'entrée public du module Identity.
 *
 * <p>Au lot 1, la création n'est exposée par aucun endpoint : l'inscription publique (lot 2)
 * s'appuiera sur {@link #createUser(CreateUserCommand)}.
 */
@Service
@Validated
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    UserService(UserRepository userRepository, ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public UserSummary createUser(@Valid CreateUserCommand command) {
        String email = User.normalizeEmail(command.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("EMAIL_ALREADY_USED", "Un compte existe déjà avec cette adresse email.");
        }
        User user = new User(email, command.firstName(), command.lastName(), command.phone(), command.locale());
        return toSummary(userRepository.saveAndFlush(user));
    }

    public UserSummary getUser(UUID userId) {
        return toSummary(findOrThrow(userId));
    }

    public Optional<UserSummary> findUser(UUID userId) {
        return userRepository.findById(userId).map(UserService::toSummary);
    }

    public Optional<UserSummary> findByEmail(String email) {
        return userRepository.findByEmail(User.normalizeEmail(email)).map(UserService::toSummary);
    }

    /**
     * Chargement groupé (une seule requête) pour éviter les problèmes N+1 côté appelant.
     */
    public List<UserSummary> findAllByIds(Collection<UUID> userIds) {
        if (userIds.isEmpty()) {
            return List.of();
        }
        return userRepository.findAllById(userIds).stream().map(UserService::toSummary).toList();
    }

    @Transactional
    public UserSummary updateProfile(UUID userId, @Valid UpdateUserProfileCommand command) {
        User user = findOrThrow(userId);
        user.updateProfile(command.firstName(), command.lastName(), command.phone(), command.locale());
        return toSummary(userRepository.saveAndFlush(user));
    }

    /**
     * Change le statut du compte et publie {@link UserStatusChanged} si le statut évolue.
     */
    @Transactional
    public UserSummary changeStatus(UUID userId, UserStatus status) {
        User user = findOrThrow(userId);
        UserStatus previous = user.getStatus();
        if (previous == status) {
            return toSummary(user);
        }
        user.changeStatus(status);
        UserSummary summary = toSummary(userRepository.saveAndFlush(user));
        eventPublisher.publishEvent(new UserStatusChanged(userId, previous, status));
        return summary;
    }

    @Transactional
    public UserSummary changePlatformRole(UUID userId, PlatformRole platformRole) {
        User user = findOrThrow(userId);
        user.changePlatformRole(platformRole);
        return toSummary(userRepository.saveAndFlush(user));
    }

    /**
     * Recherche (administration) : fragment de l'email, du prénom ou du nom, statut, rôle plateforme.
     */
    public Page<UserSummary> search(String query, UserStatus status, PlatformRole platformRole, Pageable pageable) {
        String pattern = query == null || query.isBlank() ? null : "%" + query.strip().toLowerCase(Locale.ROOT) + "%";
        return userRepository.search(pattern, status, platformRole, pageable).map(UserService::toSummary);
    }

    /** Administrateurs actifs de la plateforme, verrouillés jusqu'à la fin de la transaction. */
    @Transactional
    public List<UUID> lockActiveSuperAdmins() {
        return userRepository.lockActiveSuperAdmins().stream().map(User::getId).toList();
    }

    private User findOrThrow(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Utilisateur introuvable."));
    }

    private static UserSummary toSummary(User user) {
        return new UserSummary(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getPhone(),
                user.getStatus(),
                user.getPlatformRole(),
                user.getLocale(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }
}
