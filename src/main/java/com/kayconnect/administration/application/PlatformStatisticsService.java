package com.kayconnect.administration.application;

import com.kayconnect.authorization.AuthorizationService;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Statistiques globales de la plateforme (SUPER_ADMIN).
 *
 * <p>Requêtes de reporting en lecture seule, directement sur les tables des modules : elles ne
 * modifient rien et évitent d'ajouter un compteur à chaque module pour le seul tableau de bord.
 */
@Service
@Transactional(readOnly = true)
public class PlatformStatisticsService {

    private static final int REVENUE_MONTHS = 12;
    private static final Duration SCAN_WINDOW = Duration.ofDays(30);

    private final JdbcTemplate jdbc;
    private final AuthorizationService authorizationService;
    private final Clock clock;

    PlatformStatisticsService(JdbcTemplate jdbc, AuthorizationService authorizationService, Clock clock) {
        this.jdbc = jdbc;
        this.authorizationService = authorizationService;
        this.clock = clock;
    }

    /**
     * @param activePaidSubscriptionsByPlan abonnements payants dont la période est en cours, par offre
     * @param revenueByMonth                factures moins avoirs (XOF), mois UTC, du plus ancien au plus récent
     * @param scansLast30Days               scans comptés (doublons exclus) sur 30 jours
     */
    public record PlatformStatistics(Map<String, Long> usersByStatus, long activeSuperAdmins,
            Map<String, Long> organizationsByStatus, Map<String, Long> cardsByStatus,
            Map<String, Long> activePaidSubscriptionsByPlan, long activeTrials, List<MonthlyRevenue> revenueByMonth,
            Map<String, Long> cardOrdersByStatus, long activeNfcChips, long scansLast30Days, Instant computedAt) {
    }

    public record MonthlyRevenue(YearMonth month, long amount) {
    }

    public PlatformStatistics compute() {
        authorizationService.platformContext();
        Instant now = clock.instant();
        Timestamp nowTs = Timestamp.from(now);
        return new PlatformStatistics(
                countBy("select status, count(*) from users group by status"),
                count("select count(*) from users where platform_role = 'SUPER_ADMIN' and status = 'ACTIVE'"),
                countBy("select status, count(*) from organizations group by status"),
                countBy("select status, count(*) from digital_cards group by status"),
                countBy("""
                        select p.code, count(*) from subscriptions s join plans p on p.id = s.plan_id
                        where s.current_period_end > ? and not s.trial group by p.code
                        """, nowTs),
                count("select count(*) from subscriptions where trial and current_period_end > ?", nowTs),
                revenue(now),
                countBy("select status, count(*) from card_orders group by status"),
                count("select count(*) from nfc_chips where status = 'ACTIVE'"),
                count("select count(*) from card_events where type = 'SCAN' and not duplicate and occurred_at >= ?",
                        Timestamp.from(now.minus(SCAN_WINDOW))),
                now);
    }

    private List<MonthlyRevenue> revenue(Instant now) {
        YearMonth current = YearMonth.from(now.atZone(ZoneOffset.UTC));
        YearMonth first = current.minusMonths(REVENUE_MONTHS - 1L);
        Map<String, Long> byMonth = new HashMap<>();
        jdbc.query("""
                select to_char(issued_at at time zone 'UTC', 'YYYY-MM') as month,
                       sum(case when kind = 'CREDIT_NOTE' then -total_amount else total_amount end) as amount
                from invoices where issued_at >= ? group by 1
                """, row -> {
            byMonth.put(row.getString("month"), row.getLong("amount"));
        }, Timestamp.from(first.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC)));
        List<MonthlyRevenue> months = new ArrayList<>();
        for (YearMonth month = first; !month.isAfter(current); month = month.plusMonths(1)) {
            months.add(new MonthlyRevenue(month, byMonth.getOrDefault(month.toString(), 0L)));
        }
        return months;
    }

    private Map<String, Long> countBy(String sql, Object... args) {
        Map<String, Long> counts = new TreeMap<>();
        jdbc.query(sql, row -> {
            counts.put(row.getString(1), row.getLong(2));
        }, args);
        return counts;
    }

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }
}
