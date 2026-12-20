package com.elyscard.contacts.infrastructure;

import com.elyscard.contacts.domain.ContactErasure;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactErasureRepository extends JpaRepository<ContactErasure, UUID> {
}
