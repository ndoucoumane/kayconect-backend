package com.kayconnect.contacts.infrastructure;

import com.kayconnect.contacts.domain.ContactReminder;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContactReminderRepository extends JpaRepository<ContactReminder, UUID> {

    List<ContactReminder> findByContactIdAndOwnerUserIdOrderByDueAtAsc(UUID contactId, UUID ownerUserId);

    Optional<ContactReminder> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    @Query("""
            select r from ContactReminder r
            where r.ownerUserId = :ownerUserId and r.doneAt is null and r.dueAt <= :before
            order by r.dueAt asc
            """)
    List<ContactReminder> findOpenDueBefore(@Param("ownerUserId") UUID ownerUserId, @Param("before") Instant before);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from ContactReminder r
            where r.ownerUserId = :ownerUserId
              and r.contactId in (select c.id from Contact c where c.organizationId = :organizationId)
            """)
    void deleteByOwnerInOrganization(@Param("ownerUserId") UUID ownerUserId, @Param("organizationId") UUID organizationId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ContactReminder r where r.contactId = :contactId")
    void deleteByContactId(@Param("contactId") UUID contactId);
}
