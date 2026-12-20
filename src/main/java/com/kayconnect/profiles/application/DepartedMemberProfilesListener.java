package com.kayconnect.profiles.application;

import com.kayconnect.memberships.MembershipEnded;
import com.kayconnect.profiles.infrastructure.ProfileRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Au départ d'un collaborateur, ses profils personnels cessent d'être associés à l'organisation
 * (qui perd donc l'accès en lecture). Les profils d'entreprise restent à l'organisation.
 */
@Component
class DepartedMemberProfilesListener {

    private final ProfileRepository profileRepository;

    DepartedMemberProfilesListener(ProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @EventListener
    void onMembershipEnded(MembershipEnded event) {
        profileRepository.findByOwnerUserIdAndOrganizationId(event.userId(), event.organizationId()).forEach(profile -> {
            profile.detachFromOrganization();
            profileRepository.save(profile);
        });
    }
}
