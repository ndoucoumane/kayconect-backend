package com.kayconnect.organizations.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.authorization.TenantContext;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.organizations.domain.Organization;
import com.kayconnect.organizations.infrastructure.OrganizationRepository;
import com.kayconnect.storage.FileType;
import com.kayconnect.storage.FileTypeDetector;
import com.kayconnect.storage.ObjectStorage;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Logo de l'organisation (permission {@link Permission#BRANDING_MANAGE}). PNG, JPEG ou WebP de 2 Mo au
 * plus, type vérifié sur le contenu ; le SVG est refusé (il peut contenir du script).
 */
@Service
@Transactional
public class OrganizationLogoService {

    static final long MAX_LOGO_BYTES = 2L * 1024 * 1024;
    private static final Set<FileType> LOGO_TYPES = EnumSet.of(FileType.PNG, FileType.JPEG, FileType.WEBP);
    private static final Logger log = LoggerFactory.getLogger(OrganizationLogoService.class);

    private final OrganizationRepository organizationRepository;
    private final AuthorizationService authorizationService;
    private final ObjectStorage objectStorage;
    private final OrganizationLogos logos;

    OrganizationLogoService(OrganizationRepository organizationRepository, AuthorizationService authorizationService,
            ObjectStorage objectStorage, OrganizationLogos logos) {
        this.organizationRepository = organizationRepository;
        this.authorizationService = authorizationService;
        this.objectStorage = objectStorage;
        this.logos = logos;
    }

    public OrganizationMembership replaceLogo(UUID organizationId, byte[] content) {
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.BRANDING_MANAGE);
        Organization organization = find(organizationId);
        organization.requireActive();
        if (content == null || content.length == 0) {
            throw new BusinessRuleException("EMPTY_FILE", "Le fichier est vide.");
        }
        if (content.length > MAX_LOGO_BYTES) {
            throw new BusinessRuleException("FILE_TOO_LARGE", "Le logo dépasse la taille maximale autorisée (2 Mo).");
        }
        FileType type = FileTypeDetector.detect(content).filter(LOGO_TYPES::contains)
                .orElseThrow(() -> new BusinessRuleException("UNSUPPORTED_FILE_TYPE", "Type de fichier non autorisé."));

        String key = "media/logos/" + UUID.randomUUID();
        objectStorage.put(key, content, type.mediaType(), null);
        afterCompletion(key, false);
        String previous = organization.changeLogo(key, type.mediaType());
        organizationRepository.saveAndFlush(organization);
        if (previous != null) {
            afterCompletion(previous, true);
        }
        return new OrganizationMembership(organization, context.role(), logos.urlOf(organization));
    }

    public void removeLogo(UUID organizationId) {
        authorizationService.requirePermission(organizationId, Permission.BRANDING_MANAGE);
        Organization organization = find(organizationId);
        String previous = organization.changeLogo(null, null);
        if (previous == null) {
            throw new ResourceNotFoundException("LOGO_NOT_FOUND", "Cette organisation n'a pas de logo.");
        }
        organizationRepository.saveAndFlush(organization);
        afterCompletion(previous, true);
    }

    /**
     * @param onCommit {@code true} : supprimer l'objet après validation (fichier remplacé) ;
     *                 {@code false} : le supprimer si la transaction échoue (nouveau fichier)
     */
    private void afterCompletion(String key, boolean onCommit) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if ((status == STATUS_COMMITTED) == onCommit) {
                    try {
                        objectStorage.delete(key);
                    } catch (RuntimeException ex) {
                        log.warn("Could not delete stored object {}", key, ex);
                    }
                }
            }
        });
    }

    private Organization find(UUID organizationId) {
        return organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organisation introuvable."));
    }
}
