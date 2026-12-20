package com.elyscard.payments.infrastructure;

import com.elyscard.payments.domain.PaymentEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, UUID> {

    boolean existsByProviderAndEventId(String provider, String eventId);
}
