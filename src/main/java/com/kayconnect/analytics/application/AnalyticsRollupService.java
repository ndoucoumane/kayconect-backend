package com.kayconnect.analytics.application;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Agrégation quotidienne des événements (jusqu'à la veille, UTC) puis purge des événements bruts
 * plus anciens que la durée de conservation, mais seulement s'ils ont été agrégés.
 *
 * <p>Idempotente (upsert) et protégée par un verrou PostgreSQL : plusieurs instances peuvent la
 * déclencher sans double comptage.
 */
@Service
public class AnalyticsRollupService {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsRollupService.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final AnalyticsProperties properties;
    private final Clock clock;

    AnalyticsRollupService(NamedParameterJdbcTemplate jdbc, AnalyticsProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(cron = "${kayconnect.analytics.rollup-cron}", zone = "UTC")
    void scheduledRun() {
        RollupResult result = rollUpAndPurge();
        log.info("Analytics rollup: days {} to {}, {} raw events purged", result.from(), result.to(), result.purged());
    }

    public record RollupResult(LocalDate from, LocalDate to, int purged) {
    }

    @Transactional
    public RollupResult rollUpAndPurge() {
        Boolean locked = jdbc.getJdbcTemplate()
                .queryForObject("select pg_try_advisory_xact_lock(hashtextextended('analytics-rollup', 0))", Boolean.class);
        if (!Boolean.TRUE.equals(locked)) {
            return new RollupResult(null, null, 0);
        }
        LocalDate target = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC).minusDays(1);
        LocalDate watermark = jdbc.getJdbcTemplate()
                .queryForObject("select last_rolled_day from analytics_rollup_state where id = 1", LocalDate.class);
        LocalDate start = watermark != null ? watermark.plusDays(1) : jdbc.getJdbcTemplate().queryForObject(
                "select min((occurred_at at time zone 'UTC')::date) from card_events", LocalDate.class);

        if (start != null && !start.isAfter(target)) {
            MapSqlParameterSource range = new MapSqlParameterSource()
                    .addValue("from", Timestamp.from(start.atStartOfDay(ZoneOffset.UTC).toInstant()))
                    .addValue("to", Timestamp.from(target.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()));
            jdbc.update("""
                    insert into card_event_daily (card_id, day, type, source, events, unique_visitors, bots, duplicates)
                    select card_id, (occurred_at at time zone 'UTC')::date, type, coalesce(source, 'NONE'),
                           count(*) filter (where not duplicate and device_type <> 'BOT'),
                           count(distinct visitor_hash) filter (where device_type <> 'BOT'),
                           count(*) filter (where device_type = 'BOT'),
                           count(*) filter (where duplicate and device_type <> 'BOT')
                    from card_events
                    where occurred_at >= :from and occurred_at < :to
                    group by 1, 2, 3, 4
                    on conflict (card_id, day, type, source) do update set
                        events = excluded.events, unique_visitors = excluded.unique_visitors,
                        bots = excluded.bots, duplicates = excluded.duplicates
                    """, range);
            jdbc.update("""
                    insert into card_event_country_daily (card_id, day, type, country_code, events)
                    select card_id, (occurred_at at time zone 'UTC')::date, type, country_code, count(*)
                    from card_events
                    where occurred_at >= :from and occurred_at < :to
                      and country_code is not null and not duplicate and device_type <> 'BOT'
                    group by 1, 2, 3, 4
                    on conflict (card_id, day, type, country_code) do update set events = excluded.events
                    """, range);
        }
        if (start == null || !start.isAfter(target)) {
            jdbc.update("update analytics_rollup_state set last_rolled_day = :target where id = 1",
                    new MapSqlParameterSource("target", Date.valueOf(target)));
        }

        Instant retentionLimit = clock.instant().minus(properties.rawRetention());
        Instant rolledLimit = target.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant purgeBefore = retentionLimit.isBefore(rolledLimit) ? retentionLimit : rolledLimit;
        int purged = jdbc.update("delete from card_events where occurred_at < :before",
                new MapSqlParameterSource("before", Timestamp.from(purgeBefore)));
        return new RollupResult(start, target, purged);
    }
}
