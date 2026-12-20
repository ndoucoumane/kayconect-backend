package com.elyscard.authentication.application;

import com.elyscard.authentication.domain.UserCredentials;
import com.elyscard.authentication.infrastructure.UserCredentialsRepository;
import com.elyscard.identity.UpdateUserProfileCommand;
import com.elyscard.identity.UserService;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Compte de l'utilisateur connecté (profil et état de vérification).
 */
@Service
@Transactional(readOnly = true)
public class AccountService {

    private final UserService userService;
    private final UserCredentialsRepository credentialsRepository;

    AccountService(UserService userService, UserCredentialsRepository credentialsRepository) {
        this.userService = userService;
        this.credentialsRepository = credentialsRepository;
    }

    public AccountDetails get(UUID userId) {
        return new AccountDetails(userService.getUser(userId), isEmailVerified(userId));
    }

    @Transactional
    public AccountDetails update(UUID userId, UpdateUserProfileCommand command) {
        return new AccountDetails(userService.updateProfile(userId, command), isEmailVerified(userId));
    }

    private boolean isEmailVerified(UUID userId) {
        return credentialsRepository.findByUserId(userId).map(UserCredentials::isEmailVerified).orElse(false);
    }
}
