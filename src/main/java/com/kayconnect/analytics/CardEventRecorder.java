package com.kayconnect.analytics;

import com.kayconnect.analytics.application.AnalyticsProperties;
import com.kayconnect.analytics.application.VisitorFingerprint;
import com.kayconnect.analytics.domain.CardEvent;
import com.kayconnect.analytics.domain.DeviceType;
import com.kayconnect.analytics.infrastructure.CardEventRepository;
import com.kayconnect.cards.CardReference;
import com.kayconnect.common.exception.TooManyRequestsException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * API publique du module Analytics : enregistrement des événements d'une carte publiquement visible.
 *
 * <p>Protection contre les événements frauduleux : robots (dont aperçus de liens) et répétitions
 * d'un même visiteur dans la fenêtre de doublon sont conservés mais marqués ; les événements
 * déclarés par le navigateur sont limités par visiteur et par heure.
 */
@Service
public class CardEventRecorder {

    private static final Logger log = LoggerFactory.getLogger(CardEventRecorder.class);
    private static final String COUNTRY_PATTERN = "^[A-Z]{2}$";

    private final CardEventRepository repository;
    private final VisitorFingerprint fingerprint;
    private final AnalyticsProperties properties;
    private final Clock clock;

    CardEventRecorder(CardEventRepository repository, VisitorFingerprint fingerprint, AnalyticsProperties properties,
            Clock clock) {
        this.repository = repository;
        this.fingerprint = fingerprint;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Événement constaté par le serveur (scan, consultation, vCard). Un échec n'interrompt jamais le
     * parcours du visiteur : il est journalisé.
     *
     * @param source origine du scan ({@link EventType#SCAN} uniquement), sinon {@code null}
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordServerEvent(CardReference card, EventType type, EventSource source, HttpServletRequest request) {
        try {
            record(card, type, source, request);
        } catch (RuntimeException ex) {
            log.error("Could not record {} event for card {}", type, card.id(), ex);
        }
    }

    /**
     * Événement déclaré par le navigateur (clic, partage).
     *
     * @throws TooManyRequestsException au-delà du nombre d'événements autorisés par heure
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordClientEvent(CardReference card, EventType type, HttpServletRequest request) {
        if (!EventType.CLIENT_REPORTED.contains(type)) {
            throw new IllegalArgumentException("Event type not reportable by clients: " + type);
        }
        Instant now = now();
        String visitor = visitorHash(request, now);
        if (repository.countByVisitorHashAndOccurredAtAfter(visitor, now.minus(1, ChronoUnit.HOURS))
                >= properties.maxClientEventsPerHour()) {
            throw new TooManyRequestsException("TOO_MANY_EVENTS", "Trop d'événements. Réessayez plus tard.");
        }
        record(card, type, null, request);
    }

    private void record(CardReference card, EventType type, EventSource source, HttpServletRequest request) {
        Instant now = now();
        String visitor = visitorHash(request, now);
        DeviceType device = DeviceType.fromUserAgent(request.getHeader(HttpHeaders.USER_AGENT));
        boolean duplicate = device != DeviceType.BOT && repository.existsByCardIdAndTypeAndVisitorHashAndOccurredAtAfter(
                card.id(), type, visitor, now.minus(properties.duplicateWindow()));
        repository.save(new CardEvent(card.id(), type, source, device, visitor, duplicate, country(request), now));
    }

    private String visitorHash(HttpServletRequest request, Instant now) {
        return fingerprint.of(request.getRemoteAddr(), now.atOffset(ZoneOffset.UTC).toLocalDate());
    }

    /** Pays ISO fourni par le proxy/CDN de confiance ; codes spéciaux (XX, T1...) et valeurs invalides ignorés. */
    private String country(HttpServletRequest request) {
        String value = request.getHeader(properties.countryHeader());
        if (value == null) {
            return null;
        }
        String code = value.strip().toUpperCase(Locale.ROOT);
        return code.matches(COUNTRY_PATTERN) && !code.equals("XX") && !code.equals("T1") ? code : null;
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
