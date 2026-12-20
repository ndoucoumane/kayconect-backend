package com.kayconnect.notifications.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.notifications.NotificationCategory;
import com.kayconnect.notifications.domain.Notification;
import com.kayconnect.notifications.domain.NotificationStatus;
import com.kayconnect.notifications.infrastructure.NotificationAttemptRepository;
import com.kayconnect.notifications.infrastructure.NotificationRepository;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Journal des notifications pour l'administration KayConnect (SUPER_ADMIN) : recherche, détail des
 * tentatives et relance d'une notification abandonnée.
 */
@Service
@Transactional(readOnly = true)
public class NotificationAdminService {

    private final NotificationRepository notificationRepository;
    private final NotificationAttemptRepository attemptRepository;
    private final AuthorizationService authorizationService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;
    private final AuditLog auditLog;

    NotificationAdminService(NotificationRepository notificationRepository,
            NotificationAttemptRepository attemptRepository, AuthorizationService authorizationService,
            ApplicationEventPublisher eventPublisher, Clock clock, AuditLog auditLog) {
        this.auditLog = auditLog;
        this.notificationRepository = notificationRepository;
        this.attemptRepository = attemptRepository;
        this.authorizationService = authorizationService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    public Page<Notification> search(NotificationStatus status, NotificationCategory category, String recipient,
            Pageable pageable) {
        authorizationService.platformContext();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return notificationRepository.search(status, category,
                recipient == null || recipient.isBlank() ? null : recipient.strip().toLowerCase(Locale.ROOT), sorted);
    }

    public NotificationDetails get(UUID notificationId) {
        authorizationService.platformContext();
        return details(requireNotification(notificationId));
    }

    /** Relance une notification abandonnée (contenu non effacé) pour un nouveau cycle de tentatives. */
    @Transactional
    public NotificationDetails retry(UUID notificationId) {
        authorizationService.platformContext();
        Notification notification = requireNotification(notificationId);
        notification.retry(clock.instant().truncatedTo(ChronoUnit.MICROS));
        notificationRepository.saveAndFlush(notification);
        auditLog.record("NOTIFICATION_RETRIED", "NOTIFICATION", notification.getId(), null,
                AuditLog.details("type", notification.getType(), "recipient", notification.getRecipientAddress()));
        eventPublisher.publishEvent(new NotificationQueued(notification.getId()));
        return details(notification);
    }

    private NotificationDetails details(Notification notification) {
        return new NotificationDetails(notification,
                attemptRepository.findByNotificationIdOrderByAttemptAsc(notification.getId()));
    }

    private Notification requireNotification(UUID notificationId) {
        return notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("NOTIFICATION_NOT_FOUND", "Notification introuvable."));
    }
}
