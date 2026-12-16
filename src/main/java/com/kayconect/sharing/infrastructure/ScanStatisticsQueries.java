package com.kayconect.sharing.infrastructure;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Agrégations SQL des scans (une requête par appel, calcul en base).
 */
@Repository
public class ScanStatisticsQueries {

    private final JdbcTemplate jdbcTemplate;

    ScanStatisticsQueries(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record DailyRow(LocalDate day, long scans, long qr, long nfc, long link, long visitors, long bots,
            long duplicates) {
    }

    public List<DailyRow> daily(UUID cardId, Instant from, Instant toExclusive) {
        return jdbcTemplate.query("""
                select (occurred_at at time zone 'UTC')::date as day,
                       count(*) filter (where not duplicate and device_type <> 'BOT') as scans,
                       count(*) filter (where not duplicate and device_type <> 'BOT' and source = 'QR') as qr,
                       count(*) filter (where not duplicate and device_type <> 'BOT' and source = 'NFC') as nfc,
                       count(*) filter (where not duplicate and device_type <> 'BOT' and source = 'LINK') as link,
                       count(distinct visitor_hash) filter (where device_type <> 'BOT') as visitors,
                       count(*) filter (where device_type = 'BOT') as bots,
                       count(*) filter (where duplicate and device_type <> 'BOT') as duplicates
                from card_scans
                where card_id = ? and occurred_at >= ? and occurred_at < ?
                group by day
                order by day
                """,
                (rs, rowNum) -> new DailyRow(rs.getObject("day", LocalDate.class), rs.getLong("scans"),
                        rs.getLong("qr"), rs.getLong("nfc"), rs.getLong("link"), rs.getLong("visitors"),
                        rs.getLong("bots"), rs.getLong("duplicates")),
                cardId, Timestamp.from(from), Timestamp.from(toExclusive));
    }

    public Optional<Instant> lastCountedScan(UUID cardId) {
        Timestamp last = jdbcTemplate.queryForObject("""
                select max(occurred_at) from card_scans
                where card_id = ? and not duplicate and device_type <> 'BOT'
                """, Timestamp.class, cardId);
        return Optional.ofNullable(last).map(Timestamp::toInstant);
    }
}
