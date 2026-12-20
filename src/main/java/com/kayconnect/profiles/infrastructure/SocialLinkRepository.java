package com.kayconnect.profiles.infrastructure;

import com.kayconnect.profiles.domain.SocialLink;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SocialLinkRepository extends JpaRepository<SocialLink, UUID> {

    List<SocialLink> findByProfileIdOrderByPositionAsc(UUID profileId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from SocialLink s where s.profileId = :profileId")
    void deleteByProfileId(@Param("profileId") UUID profileId);
}
