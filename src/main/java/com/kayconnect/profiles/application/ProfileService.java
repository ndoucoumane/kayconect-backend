package com.kayconnect.profiles.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.authorization.TenantContext;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.common.text.SlugGenerator;
import com.kayconnect.profiles.ProfileQuotaPolicy;
import com.kayconnect.profiles.domain.ProfessionalProfile;
import com.kayconnect.common.text.PublicSlugs;
import com.kayconnect.profiles.domain.ProfileStatus;
import com.kayconnect.profiles.infrastructure.ProfileRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cycle de vie des profils professionnels de l'utilisateur courant.
 *
 * <p>Règles : compte actif requis ; nombre de profils limité par {@link ProfileQuotaPolicy} ;
 * un profil associé à une organisation exige d'en être membre actif ; slug unique et non réservé.
 */
@Service
@Transactional(readOnly = true)
public class ProfileService {

    private static final int MAX_SLUG_ATTEMPTS = 5;
    private static final Sort CREATION_ORDER = Sort.by("createdAt", "id");

    private final ProfileRepository profileRepository;
    private final ProfileAccess profileAccess;
    private final AuthorizationService authorizationService;
    private final ProfileQuotaPolicy quotaPolicy;
    private final ProfileViewAssembler assembler;

    ProfileService(
            ProfileRepository profileRepository,
            ProfileAccess profileAccess,
            AuthorizationService authorizationService,
            ProfileQuotaPolicy quotaPolicy,
            ProfileViewAssembler assembler) {
        this.profileRepository = profileRepository;
        this.profileAccess = profileAccess;
        this.authorizationService = authorizationService;
        this.quotaPolicy = quotaPolicy;
        this.assembler = assembler;
    }

    /**
     * @param requestedSlug slug souhaité, ou {@code null} pour le générer à partir du nom
     */
    @Transactional
    public ProfileView create(ProfileCommand command, String requestedSlug) {
        TenantContext context = authorizationService.personalContext();
        requireMembershipIfAny(command.organizationId());

        profileRepository.lockOwnerForCreation(context.userId());
        int maxProfiles = quotaPolicy.maxProfiles(context.userId());
        if (profileRepository.countByOwnerUserId(context.userId()) >= maxProfiles) {
            throw new BusinessRuleException("PROFILE_QUOTA_EXCEEDED",
                    "Vous avez atteint le nombre maximal de profils de votre offre (" + maxProfiles + ").");
        }

        String slug = requestedSlug == null
                ? generateSlug(command.details().firstName() + " " + command.details().lastName())
                : reserveSlug(requestedSlug);
        ProfessionalProfile profile = profileRepository.saveAndFlush(new ProfessionalProfile(
                context.userId(), command.organizationId(), slug, command.details(), command.contactVisibility()));
        return assembler.full(profile);
    }

    /**
     * Crée un profil d'entreprise (propriété de l'organisation), dans la limite de l'offre de l'organisation.
     */
    @Transactional
    public ProfileView createForOrganization(UUID organizationId, ProfileCommand command, String requestedSlug) {
        authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_CARDS_MANAGE);
        profileRepository.lockOwnerForCreation(organizationId);
        int maxProfiles = quotaPolicy.maxOrganizationProfiles(organizationId);
        if (profileRepository.countByOrganizationIdAndOwnerUserIdIsNull(organizationId) >= maxProfiles) {
            throw new BusinessRuleException("PROFILE_QUOTA_EXCEEDED",
                    "L'organisation a atteint le nombre maximal de profils de son offre (" + maxProfiles + ").");
        }
        String slug = requestedSlug == null
                ? generateSlug(command.details().firstName() + " " + command.details().lastName())
                : reserveSlug(requestedSlug);
        ProfessionalProfile profile = profileRepository.saveAndFlush(ProfessionalProfile.ofOrganization(
                organizationId, slug, command.details(), command.contactVisibility()));
        return assembler.full(profile);
    }

    public Page<ProfileSummaryView> listMine(ProfileStatus status, Pageable pageable) {
        TenantContext context = authorizationService.personalContext();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), CREATION_ORDER);
        Page<ProfessionalProfile> profiles = status == null
                ? profileRepository.findByOwnerUserId(context.userId(), sorted)
                : profileRepository.findByOwnerUserIdAndStatus(context.userId(), status, sorted);
        return assembler.summaries(profiles);
    }

    public ProfileView get(UUID profileId) {
        return assembler.full(profileAccess.requireManageable(profileId));
    }

    @Transactional
    public ProfileView update(UUID profileId, ProfileCommand command) {
        ProfessionalProfile profile = profileAccess.requireManageable(profileId);
        if (!profile.isOrganizationOwned() && command.organizationId() != null
                && !command.organizationId().equals(profile.getOrganizationId())) {
            requireMembershipIfAny(command.organizationId());
        }
        profile.update(command.details(), command.organizationId(), command.contactVisibility());
        return assembler.full(profileRepository.saveAndFlush(profile));
    }

    @Transactional
    public ProfileView changeSlug(UUID profileId, String slug) {
        ProfessionalProfile profile = profileAccess.requireManageable(profileId);
        if (!slug.equals(profile.getSlug())) {
            profile.changeSlug(reserveSlug(slug));
            profileRepository.saveAndFlush(profile);
        }
        return assembler.full(profile);
    }

    @Transactional
    public ProfileView activate(UUID profileId) {
        ProfessionalProfile profile = profileAccess.requireManageable(profileId);
        profile.activate();
        return assembler.full(profileRepository.saveAndFlush(profile));
    }

    @Transactional
    public ProfileView deactivate(UUID profileId) {
        ProfessionalProfile profile = profileAccess.requireManageable(profileId);
        profile.deactivate();
        return assembler.full(profileRepository.saveAndFlush(profile));
    }

    public SlugAvailability checkSlug(String slug) {
        authorizationService.personalContext();
        Optional<PublicSlugs.Problem> problem = PublicSlugs.check(slug);
        if (problem.isPresent()) {
            return new SlugAvailability(slug, false, problem.get().name());
        }
        return profileRepository.existsBySlug(slug)
                ? new SlugAvailability(slug, false, "TAKEN")
                : new SlugAvailability(slug, true, null);
    }

    public Page<ProfileSummaryView> listForOrganization(UUID organizationId, Pageable pageable) {
        authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_PROFILES_READ);
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), CREATION_ORDER);
        return assembler.summaries(profileRepository.findByOrganizationId(organizationId, sorted));
    }

    public ProfileView getForOrganization(UUID organizationId, UUID profileId) {
        authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_PROFILES_READ);
        return assembler.full(profileRepository.findByIdAndOrganizationId(profileId, organizationId)
                .orElseThrow(ProfileAccess::notFound));
    }

    /** Un profil d'entreprise exige d'être membre actif de l'organisation (404 sinon). */
    private void requireMembershipIfAny(UUID organizationId) {
        if (organizationId != null) {
            authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_READ);
        }
    }

    private String reserveSlug(String slug) {
        PublicSlugs.check(slug).ifPresent(problem -> {
            throw problem == PublicSlugs.Problem.RESERVED
                    ? new BusinessRuleException("SLUG_RESERVED", "Cet identifiant est réservé.")
                    : new BusinessRuleException("SLUG_INVALID", "Identifiant invalide.");
        });
        if (profileRepository.existsBySlug(slug)) {
            throw new ConflictException("SLUG_ALREADY_USED", "Cet identifiant de profil est déjà utilisé.");
        }
        return slug;
    }

    private String generateSlug(String fullName) {
        String base = SlugGenerator.slugify(fullName, "profil");
        String candidate = PublicSlugs.check(base).isEmpty() ? base : SlugGenerator.withRandomSuffix(base);
        for (int attempt = 0; attempt < MAX_SLUG_ATTEMPTS; attempt++) {
            if (!profileRepository.existsBySlug(candidate)) {
                return candidate;
            }
            candidate = SlugGenerator.withRandomSuffix(base);
        }
        throw new ConflictException("SLUG_GENERATION_FAILED", "Impossible de générer un identifiant unique ; précisez-en un.");
    }
}
