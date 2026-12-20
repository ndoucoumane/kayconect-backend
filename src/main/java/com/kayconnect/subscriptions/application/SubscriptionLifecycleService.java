package com.kayconnect.subscriptions.application;

import com.kayconnect.subscriptions.domain.Plan;
import com.kayconnect.subscriptions.domain.Subscription;
import com.kayconnect.subscriptions.infrastructure.PlanRepository;
import com.kayconnect.subscriptions.infrastructure.SubscriptionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tâche quotidienne : rappel de renouvellement avant l'échéance, puis avis de fin des droits.
 *
 * <p>Les droits ne dépendent pas de cette tâche (ils sont déduits des dates à chaque lecture) : elle
 * ne fait qu'informer, une seule fois par période. Protégée par un verrou PostgreSQL.
 */
@Service
public class SubscriptionLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionLifecycleService.class);

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;
    private final BillingMails mails;
    private final ApplicationEventPublisher eventPublisher;
    private final JdbcTemplate jdbc;
    private final BillingProperties properties;
    private final Clock clock;

    SubscriptionLifecycleService(SubscriptionRepository subscriptionRepository, PlanRepository planRepository,
            BillingMails mails, ApplicationEventPublisher eventPublisher, JdbcTemplate jdbc,
            BillingProperties properties, Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.mails = mails;
        this.eventPublisher = eventPublisher;
        this.jdbc = jdbc;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(cron = "${kayconnect.billing.lifecycle-cron}", zone = "UTC")
    void scheduledRun() {
        LifecycleResult result = run();
        log.info("Subscription lifecycle: {} renewal reminders, {} end notices", result.reminded(), result.ended());
    }

    public record LifecycleResult(int reminded, int ended) {
    }

    @Transactional
    public LifecycleResult run() {
        Boolean locked = jdbc.queryForObject(
                "select pg_try_advisory_xact_lock(hashtextextended('subscription-lifecycle', 0))", Boolean.class);
        if (!Boolean.TRUE.equals(locked)) {
            return new LifecycleResult(0, 0);
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        int reminded = 0;
        for (Subscription subscription : subscriptionRepository.findDueForRenewalReminder(now,
                now.plus(properties.renewalReminder()))) {
            eventPublisher.publishEvent(mails.renewalReminder(subscription, planOf(subscription)));
            subscription.markRenewalReminded(now);
            reminded++;
        }
        int ended = 0;
        for (Subscription subscription : subscriptionRepository.findEndedWithoutNotice(now,
                now.minus(properties.gracePeriod()))) {
            eventPublisher.publishEvent(mails.ended(subscription, planOf(subscription)));
            subscription.markExpiryNotified(now);
            ended++;
        }
        subscriptionRepository.flush();
        return new LifecycleResult(reminded, ended);
    }

    private Plan planOf(Subscription subscription) {
        return planRepository.findById(subscription.getPlanId()).orElseThrow();
    }
}
