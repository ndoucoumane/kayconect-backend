package com.kayconect.subscriptions.infrastructure;

import com.kayconect.subscriptions.domain.PaymentEvent;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, UUID> {

    boolean existsByProviderAndEventId(String provider, String eventId);
}
