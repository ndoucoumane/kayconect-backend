package com.kayconnect.contacts.infrastructure;

import com.kayconnect.contacts.domain.ContactInteraction;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContactInteractionRepository extends JpaRepository<ContactInteraction, UUID> {

    List<ContactInteraction> findByContactIdOrderByOccurredAtDesc(UUID contactId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ContactInteraction i where i.contactId = :contactId")
    void deleteByContactId(@Param("contactId") UUID contactId);
}
