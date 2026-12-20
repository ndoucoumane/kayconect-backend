package com.kayconnect.analytics.infrastructure;

import com.kayconnect.analytics.EventSource;
import com.kayconnect.analytics.EventType;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lecture des indicateurs : agrégats quotidiens pour les jours déjà agrégés, événements bruts pour
 * les jours suivants (dont aujourd'hui). Le résultat est identique avant et après agrégation.
 */
@Repository
public class AnalyticsQueries {

    private static final String NO_SOURCE = "NONE";

    private final NamedParameterJdbcTemplate jdbc;

    AnalyticsQueries(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param events         événements comptés (hors robots et doublons)
     * @param uniqueVisitors visiteurs distincts du jour pour ce type et cette source
     */
    public record DailyRow(UUID cardId, LocalDate day, EventType type, EventSource source, long events,
            long uniqueVisitors, long bots, long duplicates) {
    }

    public record CountryRow(UUID cardId, String countryCode, long events) {
    }

    public Optional<LocalDate> lastRolledDay() {
        return Optional.ofNullable(jdbc.getJdbcTemplate()
                .queryForObject("select last_rolled_day from analytics_rollup_state where id = 1", LocalDate.class));
    }

    public List<DailyRow> daily(Collection<UUID> cardIds, LocalDate from, LocalDate to) {
        if (cardIds.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource params = range(cardIds, from, to);
        return jdbc.query("""
                select card_id, day, type, source, events, unique_visitors, bots, duplicates
                from card_event_daily
                where card_id in (:cardIds) and day >= :from and day <= :rolledTo
                union all
                select card_id, (occurred_at at time zone 'UTC')::date as day, type, coalesce(source, 'NONE') as source,
                       count(*) filter (where not duplicate and device_type <> 'BOT'),
                       count(distinct visitor_hash) filter (where device_type <> 'BOT'),
                       count(*) filter (where device_type = 'BOT'),
                       count(*) filter (where duplicate and device_type <> 'BOT')
                from card_events
                where card_id in (:cardIds) and occurred_at >= :rawFrom and occurred_at < :rawTo
                group by 1, 2, 3, 4
                """, params, (rs, rowNum) -> new DailyRow(
                        rs.getObject("card_id", UUID.class),
                        rs.getObject("day", LocalDate.class),
                        EventType.valueOf(rs.getString("type")),
                        NO_SOURCE.equals(rs.getString("source")) ? null : EventSource.valueOf(rs.getString("source")),
                        rs.getLong(5), rs.getLong(6), rs.getLong(7), rs.getLong(8)));
    }

    /** Événements comptés par pays (pays connus uniquement). */
    public List<CountryRow> countries(Collection<UUID> cardIds, LocalDate from, LocalDate to) {
        if (cardIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                select card_id, country_code, sum(events) as events from (
                    select card_id, country_code, events
                    from card_event_country_daily
                    where card_id in (:cardIds) and day >= :from and day <= :rolledTo
                    union all
                    select card_id, country_code, count(*)
                    from card_events
                    where card_id in (:cardIds) and occurred_at >= :rawFrom and occurred_at < :rawTo
                      and country_code is not null and not duplicate and device_type <> 'BOT'
                    group by 1, 2
                ) c
                group by 1, 2
                """, range(cardIds, from, to),
                (rs, rowNum) -> new CountryRow(rs.getObject("card_id", UUID.class), rs.getString("country_code"),
                        rs.getLong("events")));
    }

    public Optional<Instant> lastCountedScan(UUID cardId) {
        Timestamp last = jdbc.queryForObject("""
                select greatest(
                    (select max(occurred_at) from card_events
                     where card_id = :cardId and type = 'SCAN' and not duplicate and device_type <> 'BOT'),
                    (select max(day)::timestamp at time zone 'UTC' from card_event_daily
                     where card_id = :cardId and type = 'SCAN' and events > 0))
                """, new MapSqlParameterSource("cardId", cardId), Timestamp.class);
        return Optional.ofNullable(last).map(Timestamp::toInstant);
    }

    private MapSqlParameterSource range(Collection<UUID> cardIds, LocalDate from, LocalDate to) {
        LocalDate rolled = lastRolledDay().orElse(null);
        LocalDate rolledTo = rolled == null || rolled.isBefore(from) ? from.minusDays(1) : (rolled.isAfter(to) ? to : rolled);
        LocalDate rawFrom = rolled == null || rolled.isBefore(from) ? from : rolled.plusDays(1);
        return new MapSqlParameterSource()
                .addValue("cardIds", cardIds)
                .addValue("from", Date.valueOf(from))
                .addValue("rolledTo", Date.valueOf(rolledTo))
                .addValue("rawFrom", Timestamp.from(rawFrom.atStartOfDay(ZoneOffset.UTC).toInstant()))
                .addValue("rawTo", Timestamp.from(to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()));
    }
}
