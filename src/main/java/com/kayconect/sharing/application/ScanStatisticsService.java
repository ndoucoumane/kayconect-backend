package com.kayconect.sharing.application;

import com.kayconect.authorization.AuthorizationService;
import com.kayconect.cards.CardDirectory;
import com.kayconect.cards.CardReference;
import com.kayconect.common.exception.BusinessRuleException;
import com.kayconect.common.exception.ResourceNotFoundException;
import com.kayconect.sharing.application.ScanStatistics.DailyScans;
import com.kayconect.sharing.infrastructure.ScanStatisticsQueries;
import com.kayconect.sharing.infrastructure.ScanStatisticsQueries.DailyRow;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Statistiques de scans des cartes de l'utilisateur courant (y compris archivées).
 */
@Service
@Transactional(readOnly = true)
public class ScanStatisticsService {

    static final int DEFAULT_PERIOD_DAYS = 30;

    private final ScanStatisticsQueries queries;
    private final CardDirectory cardDirectory;
    private final AuthorizationService authorizationService;
    private final SharingProperties properties;
    private final Clock clock;

    ScanStatisticsService(
            ScanStatisticsQueries queries,
            CardDirectory cardDirectory,
            AuthorizationService authorizationService,
            SharingProperties properties,
            Clock clock) {
        this.queries = queries;
        this.cardDirectory = cardDirectory;
        this.authorizationService = authorizationService;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * @param from premier jour inclus (UTC), par défaut 29 jours avant {@code to}
     * @param to dernier jour inclus (UTC), par défaut aujourd'hui
     */
    public ScanStatistics forCard(UUID cardId, LocalDate from, LocalDate to) {
        UUID userId = authorizationService.personalContext().userId();
        CardReference card = cardDirectory.findOwned(cardId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("CARD_NOT_FOUND", "Carte introuvable."));

        LocalDate end = to == null ? LocalDate.now(clock.withZone(ZoneOffset.UTC)) : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_PERIOD_DAYS - 1L) : from;
        if (start.isAfter(end)) {
            throw new BusinessRuleException("INVALID_PERIOD", "La date de début doit précéder la date de fin.");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > properties.maxStatsPeriod().toDays()) {
            throw new BusinessRuleException("PERIOD_TOO_LONG",
                    "La période ne peut pas dépasser " + properties.maxStatsPeriod().toDays() + " jours.");
        }

        Map<LocalDate, DailyRow> rows = queries.daily(card.id(),
                        start.atStartOfDay(ZoneOffset.UTC).toInstant(),
                        end.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant())
                .stream()
                .collect(Collectors.toMap(DailyRow::day, Function.identity()));

        List<DailyScans> daily = new ArrayList<>();
        long scans = 0;
        long qr = 0;
        long nfc = 0;
        long link = 0;
        long visitors = 0;
        long bots = 0;
        long duplicates = 0;
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            DailyRow row = rows.get(day);
            if (row == null) {
                daily.add(DailyScans.empty(day));
                continue;
            }
            daily.add(new DailyScans(day, row.scans(), row.qr(), row.nfc(), row.link(), row.visitors()));
            scans += row.scans();
            qr += row.qr();
            nfc += row.nfc();
            link += row.link();
            visitors += row.visitors();
            bots += row.bots();
            duplicates += row.duplicates();
        }
        return new ScanStatistics(card.id(), start, end, scans, qr, nfc, link, visitors, bots, duplicates,
                queries.lastCountedScan(card.id()).orElse(null), daily);
    }
}
