package com.kayconnect.contacts.infrastructure;

import com.kayconnect.contacts.domain.Contact;
import com.kayconnect.contacts.domain.ContactCategory;
import com.kayconnect.contacts.domain.LeadStatus;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContactRepository extends JpaRepository<Contact, UUID> {

    /**
     * Recherche dans un périmètre : contacts personnels d'un utilisateur ({@code organizationId} nul),
     * ou contacts d'une organisation, éventuellement restreints à un collecteur.
     */
    @Query("""
            select c from Contact c
            where ((:organizationId is null and c.organizationId is null and c.ownerUserId = :userId)
                   or (:organizationId is not null and c.organizationId = :organizationId
                       and (:restrictToUser = false or c.ownerUserId = :userId)))
              and (:category is null or c.category = :category)
              and (:leadStatus is null or c.leadStatus = :leadStatus)
              and (:tag is null or exists (select 1 from ContactTag t where t.id.contactId = c.id and t.id.tag = :tag))
              and (:query is null
                   or lower(coalesce(c.firstName, '')) like :query or lower(coalesce(c.lastName, '')) like :query
                   or lower(coalesce(c.company, '')) like :query or lower(coalesce(c.email, '')) like :query)
            """)
    Page<Contact> search(@Param("userId") UUID userId, @Param("organizationId") UUID organizationId,
            @Param("restrictToUser") boolean restrictToUser, @Param("category") ContactCategory category,
            @Param("leadStatus") LeadStatus leadStatus, @Param("tag") String tag, @Param("query") String query,
            Pageable pageable);

    long countBySubmitterHashAndCreatedAtAfter(String submitterHash, Instant since);
}
