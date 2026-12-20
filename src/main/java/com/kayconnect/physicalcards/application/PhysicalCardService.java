package com.kayconnect.physicalcards.application;

import com.kayconnect.physicalcards.domain.PhysicalCard;
import com.kayconnect.physicalcards.infrastructure.PhysicalCardRepository;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cartes physiques du client : personnelles, ou de l'organisation ({@code BILLING_MANAGE}).
 */
@Service
@Transactional(readOnly = true)
public class PhysicalCardService {

    private final PhysicalCardRepository physicalCardRepository;
    private final CardOrderAccess access;

    PhysicalCardService(PhysicalCardRepository physicalCardRepository, CardOrderAccess access) {
        this.physicalCardRepository = physicalCardRepository;
        this.access = access;
    }

    public Page<PhysicalCard> list(UUID organizationId, Pageable pageable) {
        Customer customer = access.requireCustomer(organizationId);
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("serialNumber")));
        return customer.isOrganization()
                ? physicalCardRepository.findByOrganizationId(customer.organizationId(), sorted)
                : physicalCardRepository.findByUserId(customer.actorId(), sorted);
    }
}
