package com.kayconnect.profiles.infrastructure;

import com.kayconnect.profiles.domain.MediaKind;
import com.kayconnect.profiles.domain.MediaStatus;
import com.kayconnect.profiles.domain.ProfileMedia;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileMediaRepository extends JpaRepository<ProfileMedia, UUID> {

    List<ProfileMedia> findByProfileIdAndKindAndStatusOrderByCreatedAtAsc(
            UUID profileId, MediaKind kind, MediaStatus status);

    Optional<ProfileMedia> findByIdAndProfileIdAndKindAndStatus(
            UUID id, UUID profileId, MediaKind kind, MediaStatus status);

    long countByProfileIdAndKindAndStatus(UUID profileId, MediaKind kind, MediaStatus status);

    List<ProfileMedia> findByIdIn(Collection<UUID> ids);
}
