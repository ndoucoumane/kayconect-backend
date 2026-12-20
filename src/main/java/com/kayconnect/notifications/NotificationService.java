package com.kayconnect.notifications;

import com.kayconnect.identity.UserService;
import com.kayconnect.notifications.application.NotificationChannel;
import com.kayconnect.notifications.application.NotificationQueued;
import com.kayconnect.notifications.application.NotificationsProperties;
import com.kayconnect.notifications.domain.Notification;
import com.kayconnect.notifications.infrastructure.NotificationRepository;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API publique du module Notifications.
 *
 * <p>À appeler dans la transaction de l'opération qui produit la notification : elle n'est enregistrée
 * que si l'opération est validée, et elle est alors délivrée, au besoin après plusieurs tentatives.
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;
    private final NotificationsProperties properties;
    private final Set<Channel> availableChannels;
    private final Clock clock;

    NotificationService(NotificationRepository notificationRepository, UserService userService,
            ApplicationEventPublisher eventPublisher, NotificationsProperties properties,
            List<NotificationChannel> channels, Clock clock) {
        this.notificationRepository = notificationRepository;
        this.userService = userService;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.availableChannels = channels.stream().map(NotificationChannel::channel).collect(Collectors.toSet());
        this.clock = clock;
    }

    /**
     * Enregistre la notification. Adressée à un utilisateur sans adresse explicite, elle part à son email
     * actuel ; un utilisateur inconnu n'est pas notifié.
     *
     * @throws IllegalArgumentException canal sans adaptateur
     */
    @Transactional
    public void enqueue(NotificationRequest request) {
        if (!availableChannels.contains(request.channel())) {
            throw new IllegalArgumentException("No adapter for channel " + request.channel());
        }
        String address = request.recipientAddress();
        if (address == null) {
            var user = userService.findUser(request.recipientUserId());
            if (user.isEmpty()) {
                return;
            }
            address = user.get().email();
        }
        Notification notification = notificationRepository.save(new Notification(request.channel(), request.category(),
                request.type(), request.recipientUserId(), address, request.subject(), request.body(),
                request.sensitive(), clock.instant().truncatedTo(ChronoUnit.MICROS)));
        eventPublisher.publishEvent(new NotificationQueued(notification.getId()));
    }

    /** Notification administrative à la boîte d'exploitation KayConnect, si elle est configurée. */
    @Transactional
    public void notifyOperations(String type, String subject, String body) {
        if (properties.hasOpsEmail()) {
            enqueue(NotificationRequest.emailTo(NotificationCategory.ADMINISTRATIVE, type, properties.opsEmail().strip(),
                    subject, body));
        }
    }
}
