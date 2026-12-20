package com.kayconnect.notifications.application;

import com.kayconnect.notifications.Channel;
import com.kayconnect.notifications.domain.Notification;
import com.kayconnect.notifications.domain.NotificationAttempt;
import com.kayconnect.notifications.infrastructure.NotificationAttemptRepository;
import com.kayconnect.notifications.infrastructure.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Une tentative de livraison, dans sa propre transaction : la notification est verrouillée pendant
 * l'envoi et ignorée par les autres instances ({@code SKIP LOCKED}), puis la tentative est journalisée.
 */
@Component
class NotificationDeliverer {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliverer.class);

    private final NotificationRepository notificationRepository;
    private final NotificationAttemptRepository attemptRepository;
    private final Map<Channel, NotificationChannel> channels;
    private final NotificationsProperties properties;
    private final Clock clock;

    NotificationDeliverer(NotificationRepository notificationRepository, NotificationAttemptRepository attemptRepository,
            List<NotificationChannel> channels, NotificationsProperties properties, Clock clock) {
        this.notificationRepository = notificationRepository;
        this.attemptRepository = attemptRepository;
        this.channels = channels.stream().collect(Collectors.toMap(NotificationChannel::channel, Function.identity()));
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Tente de délivrer la notification si elle est due et libre.
     *
     * @return vrai si une tentative a eu lieu
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    boolean deliver(UUID notificationId) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        Notification notification = notificationRepository.lockIfDue(notificationId, now).orElse(null);
        if (notification == null) {
            return false;
        }
        String error = null;
        try {
            channels.get(notification.getChannel()).deliver(notification);
        } catch (RuntimeException ex) {
            error = ex.getClass().getSimpleName() + ": " + ex.getMessage();
        }
        if (error == null) {
            notification.delivered(now);
        } else {
            notification.failed(now, error, properties.retryDelayAfter(notification.nextAttemptInCycle()));
            log.warn("Notification {} ({}) delivery attempt {} failed: {}", notification.getId(), notification.getType(),
                    notification.getAttempts(), notification.getLastError());
        }
        notificationRepository.saveAndFlush(notification);
        attemptRepository.saveAndFlush(new NotificationAttempt(notification, now, error));
        return true;
    }
}
