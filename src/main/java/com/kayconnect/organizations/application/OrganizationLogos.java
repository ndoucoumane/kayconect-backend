package com.kayconnect.organizations.application;

import com.kayconnect.organizations.domain.Organization;
import com.kayconnect.storage.ObjectStorage;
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
