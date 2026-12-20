package com.kayconnect.sharing.application;

import com.kayconnect.cards.CardDirectory;
import com.kayconnect.cards.CardReference;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.persistence.DatabaseClock;
import com.kayconnect.sharing.domain.CardQrCode;
import com.kayconnect.sharing.domain.ScanSource;
import com.kayconnect.sharing.infrastructure.CardQrCodeRepository;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * QR Codes des cartes de l'utilisateur courant.
 *
 * <p>Le contenu encodé est {@code {URL permanente}?src=qr} : la même URL que le NFC et le partage,
 * le paramètre ne servant qu'à identifier la source dans les statistiques.
 */
@Service
@Transactional(readOnly = true)
public class QrCodeService {

    private final CardQrCodeRepository qrCodeRepository;
    private final CardDirectory cardDirectory;
    private final QrCodeRenderer renderer;

    QrCodeService(
            CardQrCodeRepository qrCodeRepository,
            CardDirectory cardDirectory,
            QrCodeRenderer renderer) {
        this.qrCodeRepository = qrCodeRepository;
        this.cardDirectory = cardDirectory;
        this.renderer = renderer;
    }

    public static String encodedUrl(CardReference card) {
        return card.permanentUrl() + "?" + ScanSource.PARAMETER + "=" + ScanSource.QR.parameterValue();
    }

    /** Les réglages par défaut s'appliquent tant que le QR Code n'a jamais été régénéré. */
    public QrCodeView get(UUID cardId) {
        CardReference card = requireOwnedCard(cardId);
        return view(card, settingsOf(card));
    }

    @Transactional
    public QrCodeView regenerate(UUID cardId, QrRenderOptions options) {
        CardReference card = requireUsableCard(cardId);
        CardQrCode qrCode = qrCodeRepository.findByCardId(card.id()).orElseGet(() -> new CardQrCode(card.id()));
        qrCode.regenerate(options.errorCorrection(), options.margin(), options.foregroundColor(),
                options.backgroundColor(), DatabaseClock.now());
        return view(card, qrCodeRepository.saveAndFlush(qrCode));
    }

    public RenderedQrCode png(UUID cardId, int size) {
        CardReference card = requireUsableCard(cardId);
        CardQrCode settings = settingsOf(card);
        return new RenderedQrCode(renderer.png(encodedUrl(card), QrRenderOptions.of(settings), size),
                filename(card, settings, "png"));
    }

    public RenderedQrCode svg(UUID cardId) {
        CardReference card = requireUsableCard(cardId);
        CardQrCode settings = settingsOf(card);
        return new RenderedQrCode(renderer.svg(encodedUrl(card), QrRenderOptions.of(settings))
                .getBytes(StandardCharsets.UTF_8), filename(card, settings, "svg"));
    }

    private CardQrCode settingsOf(CardReference card) {
        return qrCodeRepository.findByCardId(card.id()).orElseGet(() -> new CardQrCode(card.id()));
    }

    /** Carte personnelle de l'utilisateur, ou carte d'entreprise qu'il administre. */
    private CardReference requireOwnedCard(UUID cardId) {
        return cardDirectory.requireManageable(cardId);
    }

    /** Une carte archivée ne doit plus être imprimée : son URL ne sera plus jamais active. */
    private CardReference requireUsableCard(UUID cardId) {
        CardReference card = requireOwnedCard(cardId);
        if (card.archived()) {
            throw new BusinessRuleException("CARD_ARCHIVED", "Une carte archivée n'a plus de QR Code utilisable.");
        }
        return card;
    }

    private static QrCodeView view(CardReference card, CardQrCode qrCode) {
        return new QrCodeView(card.id(), card.publicId(), encodedUrl(card), QrRenderOptions.of(qrCode),
                qrCode.getRenderVersion(), qrCode.getRegeneratedAt());
    }

    private static String filename(CardReference card, CardQrCode qrCode, String extension) {
        return "kayconnect-qr-" + card.publicId() + "-v" + qrCode.getRenderVersion() + "." + extension;
    }
}
