package com.kayconect.sharing.application;

import com.kayconect.cards.CardReference;
import com.kayconect.sharing.domain.CardScan;
import com.kayconect.sharing.domain.DeviceType;
import com.kayconect.sharing.domain.ScanSource;
import com.kayconect.sharing.infrastructure.CardScanRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enregistre chaque accès à l'URL publique d'une carte visible. Les robots (dont les aperçus de
 * liens) et les accès répétés d'un même visiteur sont conservés mais marqués, pour être exclus des
 * statistiques.
 */
@Service
public class ScanRecorder {

    private final CardScanRepository scanRepository;
    private final VisitorFingerprint fingerprint;
    private final SharingProperties properties;
    private final Clock clock;

    ScanRecorder(CardScanRepository scanRepository, VisitorFingerprint fingerprint, SharingProperties properties,
            Clock clock) {
        this.scanRepository = scanRepository;
        this.fingerprint = fingerprint;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public CardScan record(CardReference card, ScanSource source, String userAgent, String ipAddress) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        String visitorHash = fingerprint.of(ipAddress, now.atOffset(ZoneOffset.UTC).toLocalDate());
        DeviceType deviceType = DeviceType.fromUserAgent(userAgent);
        boolean duplicate = deviceType != DeviceType.BOT && scanRepository.existsByCardIdAndVisitorHashAndOccurredAtAfter(
                card.id(), visitorHash, now.minus(properties.duplicateScanWindow()));
        return scanRepository.save(new CardScan(card.id(), source, deviceType, visitorHash, duplicate, now));
    }
}
