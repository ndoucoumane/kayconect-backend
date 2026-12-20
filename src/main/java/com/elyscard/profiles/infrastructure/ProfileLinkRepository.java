package com.elyscard.profiles.infrastructure;

import com.elyscard.profiles.domain.ProfileLink;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileLinkRepository extends JpaRepository<ProfileLink, UUID> {

    List<ProfileLink> findByProfileIdOrderByPositionAscCreatedAtAsc(UUID profileId);

    Optional<ProfileLink> findByIdAndProfileId(UUID id, UUID profileId);

    long countByProfileId(UUID profileId);
}
