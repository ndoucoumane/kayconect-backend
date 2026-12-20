package com.kayconnect.analytics.application;

import com.kayconnect.analytics.AnalyticsHistoryPolicy;
import com.kayconnect.analytics.EventType;
import com.kayconnect.analytics.application.OrganizationAnalytics.CardPerformance;
import com.kayconnect.analytics.application.OrganizationAnalytics.CollaboratorPerformance;
import com.kayconnect.analytics.infrastructure.AnalyticsQueries;
import com.kayconnect.analytics.infrastructure.AnalyticsQueries.DailyRow;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.cards.CardDirectory;
import com.kayconnect.cards.CardReference;
import com.kayconnect.identity.UserService;
import com.kayconnect.identity.UserSummary;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Indicateurs d'une organisation (permission {@link Permission#ANALYTICS_READ}). Les événements d'une
 * carte sont attribués à son titulaire actuel.
 */
@Service
@Transactional(readOnly = true)
public class OrganizationAnalyticsService {

    private static final Comparator<EventTotals> BY_ACTIVITY = Comparator.comparingLong(
            (EventTotals totals) -> totals.events(EventType.SCAN) + totals.events(EventType.VIEW) + totals.clicks()).reversed();

    private final AnalyticsQueries queries;
    private final CardDirectory cardDirectory;
    private final AuthorizationService authorizationService;
    private final UserService userService;
    private final AnalyticsHistoryPolicy historyPolicy;
    private final AnalyticsProperties properties;
    private final Clock clock;

    OrganizationAnalyticsService(AnalyticsQueries queries, CardDirectory cardDirectory,
            AuthorizationService authorizationService, UserService userService, AnalyticsHistoryPolicy historyPolicy,
            AnalyticsProperties properties, Clock clock) {
        this.queries = queries;
        this.cardDirectory = cardDirectory;
        this.authorizationService = authorizationService;
        this.userService = userService;
        this.historyPolicy = historyPolicy;
        this.properties = properties;
        this.clock = clock;
    }

    public OrganizationAnalytics forOrganization(UUID organizationId, LocalDate from, LocalDate to) {
        authorizationService.requirePermission(organizationId, Permission.ANALYTICS_READ);
        StatsPeriod period = StatsPeriod.resolve(from, to, clock, properties,
                historyPolicy.organizationHistoryDays(organizationId));
        List<CardReference> cards = cardDirectory.organizationCards(organizationId);
        Map<UUID, EventTotals> byCard = new HashMap<>();
        EventTotals totals = new EventTotals();
        for (DailyRow row : queries.daily(cards.stream().map(CardReference::id).toList(), period.from(), period.to())) {
            totals.add(row);
            byCard.computeIfAbsent(row.cardId(), id -> new EventTotals()).add(row);
        }

        List<CardPerformance> cardPerformances = cards.stream()
                .map(card -> new CardPerformance(card.id(), card.publicId(), card.label(), card.holderUserId(),
                        byCard.getOrDefault(card.id(), new EventTotals())))
                .sorted(Comparator.comparing(CardPerformance::totals, BY_ACTIVITY))
                .toList();

        Map<UUID, List<CardPerformance>> byHolder = cardPerformances.stream()
                .filter(card -> card.holderUserId() != null)
                .collect(Collectors.groupingBy(CardPerformance::holderUserId));
        Map<UUID, UserSummary> holders = userService.findAllByIds(byHolder.keySet()).stream()
                .collect(Collectors.toMap(UserSummary::id, Function.identity()));
        List<CollaboratorPerformance> collaborators = byHolder.entrySet().stream()
                .map(entry -> {
                    EventTotals sum = new EventTotals();
                    entry.getValue().forEach(card -> sum.merge(card.totals()));
                    UserSummary holder = holders.get(entry.getKey());
                    return new CollaboratorPerformance(entry.getKey(),
                            holder == null ? null : holder.firstName(), holder == null ? null : holder.lastName(),
                            entry.getValue().size(), sum);
                })
                .sorted(Comparator.comparing(CollaboratorPerformance::totals, BY_ACTIVITY))
                .toList();
        return new OrganizationAnalytics(organizationId, period, totals, cardPerformances, collaborators);
    }
}
