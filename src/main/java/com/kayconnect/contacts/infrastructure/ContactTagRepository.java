package com.kayconnect.contacts.infrastructure;

import com.kayconnect.contacts.domain.ContactTag;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContactTagRepository extends JpaRepository<ContactTag, ContactTag.Key> {

    @Query("select t from ContactTag t where t.id.contactId in :contactIds order by t.id.tag")
    List<ContactTag> findByContactIds(@Param("contactIds") Collection<UUID> contactIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ContactTag t where t.id.contactId = :contactId")
    void deleteByContactId(@Param("contactId") UUID contactId);

    /** Tags utilisés dans un périmètre (mêmes règles que la recherche de contacts). */
    @Query("""
            select distinct t.id.tag from ContactTag t, Contact c
            where t.id.contactId = c.id
              and ((:organizationId is null and c.organizationId is null and c.ownerUserId = :userId)
                   or (:organizationId is not null and c.organizationId = :organizationId
                       and (:restrictToUser = false or c.ownerUserId = :userId)))
            order by t.id.tag
            """)
    List<String> tagsInScope(@Param("userId") UUID userId, @Param("organizationId") UUID organizationId,
            @Param("restrictToUser") boolean restrictToUser);
}
