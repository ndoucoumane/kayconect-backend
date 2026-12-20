package com.kayconnect.contacts.infrastructure;

import com.kayconnect.contacts.domain.ContactNote;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContactNoteRepository extends JpaRepository<ContactNote, UUID> {

    List<ContactNote> findByContactIdOrderByCreatedAtDesc(UUID contactId);

    Optional<ContactNote> findByIdAndContactId(UUID id, UUID contactId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ContactNote n where n.contactId = :contactId")
    void deleteByContactId(@Param("contactId") UUID contactId);
}
