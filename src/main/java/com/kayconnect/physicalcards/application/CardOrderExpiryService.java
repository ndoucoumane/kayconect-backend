package com.kayconnect.physicalcards.application;

import com.kayconnect.physicalcards.domain.CardOrder;
import com.kayconnect.physicalcards.domain.CardOrderStatus;
import com.kayconnect.physicalcards.infrastructure.CardOrderRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tâche planifiée : les commandes non réglées à leur échéance expirent et rendent leurs supports au
 * stock. Le statut effectif ne dépend pas de cette tâche (une commande échue n'est plus payable) ; elle
 * libère le stock. Protégée par un verrou PostgreSQL.
 */
@Service
public class CardOrderExpiryService {

    private static final Logger log = LoggerFactory.getLogger(CardOrderExpiryService.class);

    private final CardOrderRepository orderRepository;
    private final StockService stockService;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    CardOrderExpiryService(CardOrderRepository orderRepository, StockService stockService, JdbcTemplate jdbc,
            Clock clock) {
        this.orderRepository = orderRepository;
        this.stockService = stockService;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Scheduled(cron = "${kayconnect.physical-cards.expiry-cron}", zone = "UTC")
    void scheduledRun() {
        int expired = run();
        if (expired > 0) {
            log.info("Card order expiry: {} unpaid orders expired", expired);
        }
    }

    /**
     * @return nombre de commandes expirées
     */
    @Transactional
    public int run() {
        Boolean locked = jdbc.queryForObject(
                "select pg_try_advisory_xact_lock(hashtextextended('card-order-expiry', 0))", Boolean.class);
        if (!Boolean.TRUE.equals(locked)) {
            return 0;
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        int expired = 0;
        for (UUID orderId : orderRepository.findExpiredPendingIds(now)) {
            CardOrder order = orderRepository.findLockedById(orderId).orElseThrow();
            if (order.getStatus() == CardOrderStatus.PENDING_PAYMENT && !order.isPendingAt(now)) {
                order.expire(now);
                stockService.release(order);
                orderRepository.save(order);
                expired++;
            }
        }
        orderRepository.flush();
        return expired;
    }
}
