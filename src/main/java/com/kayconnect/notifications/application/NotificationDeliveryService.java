package com.kayconnect.notifications.application;

import com.kayconnect.notifications.infrastructure.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Livraison des notifications : aussitôt après la validation de l'opération qui les produit, puis par
 * une tâche planifiée pour les nouvelles tentatives, avec un délai croissant. La livraison est « au moins
 * une fois » : si l'enregistrement de la réussite échoue après l'envoi, le message peut être renvoyé.
 * Le contenu des notifications anciennes est effacé chaque jour (minimisation).
 */
@Service
public class NotificationDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryService.class);
    private static final int BATCH_SIZE = 100;

    private final NotificationRepository notificationRepository;
    private final NotificationDeliverer deliverer;
    private final NotificationsProperties properties;
    private final Clock clock;

    NotificationDeliveryService(NotificationRepository notificationRepository, NotificationDeliverer deliverer,
            NotificationsProperties properties, Clock clock) {
        this.notificationRepository = notificationRepository;
        this.deliverer = deliverer;
        this.properties = properties;
        this.clock = clock;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void onQueued(NotificationQueued event) {
        try {
            deliverer.deliver(event.notificationId());
        } catch (RuntimeException ex) {
            log.error("Notification {} could not be processed; it will be retried", event.notificationId(), ex);
        }
    }

    @Scheduled(cron = "${kayconnect.notifications.retry-cron}", zone = "UTC")
    void scheduledRetry() {
        int attempted = retryDue();
        if (attempted > 0) {
            log.info("Notification retries: {} attempted", attempted);
        }
    }

    /**
     * Nouvelles tentatives des notifications dues (par lot).
     *
     * @return nombre de tentatives effectuées
     */
    public int retryDue() {
        int attempted = 0;
        for (UUID id : notificationRepository.findDueIds(now(), PageRequest.of(0, BATCH_SIZE))) {
            if (deliverer.deliver(id)) {
                attempted++;
            }
        }
        return attempted;
    }

    @Scheduled(cron = "${kayconnect.notifications.purge-cron}", zone = "UTC")
    void scheduledPurge() {
        int erased = purgeContent();
        if (erased > 0) {
            log.info("Notification content purge: {} erased", erased);
        }
    }

    /**
     * Efface le contenu des notifications délivrées ou abandonnées plus anciennes que la durée de
     * conservation ; l'objet et les métadonnées restent au journal.
     *
     * @return nombre de notifications effacées
     */
    @Transactional
    public int purgeContent() {
        Instant now = now();
        return notificationRepository.eraseContentCreatedBefore(now.minus(properties.contentRetention()), now);
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
