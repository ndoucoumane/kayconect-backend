package com.elyscard.organizations.application;

import com.elyscard.organizations.domain.Organization;
import com.elyscard.storage.ObjectStorage;
import org.springframework.stereotype.Component;

/**
 * URL de lecture temporaire du logo d'une organisation.
 */
@Component
public class OrganizationLogos {

    private final ObjectStorage objectStorage;

    OrganizationLogos(ObjectStorage objectStorage) {
        this.objectStorage = objectStorage;
    }

    public String urlOf(Organization organization) {
        return organization.getLogoStorageKey() == null
                ? null
                : objectStorage.presignedGetUrl(organization.getLogoStorageKey());
    }
}
