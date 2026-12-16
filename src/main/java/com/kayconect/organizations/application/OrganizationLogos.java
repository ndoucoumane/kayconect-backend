package com.kayconect.organizations.application;

import com.kayconect.organizations.domain.Organization;
import com.kayconect.storage.ObjectStorage;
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
