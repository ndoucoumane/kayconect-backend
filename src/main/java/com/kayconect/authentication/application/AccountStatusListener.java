package com.kayconect.authentication.application;

import com.kayconect.authentication.domain.SessionRevocationReason;
import com.kayconect.identity.UserStatus;
import com.kayconect.identity.UserStatusChanged;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Coupe immédiatement toutes les sessions d'un compte suspendu ou désactivé (dans la même
 * transaction que le changement de statut).
 */
@Component
class AccountStatusListener {

    private final SessionService sessionService;

    AccountStatusListener(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @EventListener
    void onStatusChanged(UserStatusChanged event) {
        if (event.newStatus() == UserStatus.SUSPENDED) {
            sessionService.revokeAll(event.userId(), SessionRevocationReason.ACCOUNT_SUSPENDED, null);
        } else if (event.newStatus() == UserStatus.DEACTIVATED) {
            sessionService.revokeAll(event.userId(), SessionRevocationReason.ACCOUNT_DEACTIVATED, null);
        }
    }
}
