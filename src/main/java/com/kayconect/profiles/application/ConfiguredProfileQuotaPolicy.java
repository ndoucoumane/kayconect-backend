package com.kayconect.profiles.application;

import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Quota identique pour tous les utilisateurs, issu de la configuration.
 */
@Component
class ConfiguredProfileQuotaPolicy implements ProfileQuotaPolicy {

    private final ProfileProperties properties;

    ConfiguredProfileQuotaPolicy(ProfileProperties properties) {
        this.properties = properties;
    }

    @Override
    public int maxProfiles(UUID userId) {
        return properties.maxPerUser();
    }
}
