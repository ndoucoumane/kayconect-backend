package com.kayconect.sharing.application;

import com.kayconect.authorization.AuthorizationService;
import com.kayconect.cards.CardDirectory;
import com.kayconect.cards.CardReference;
import com.kayconect.common.exception.BusinessRuleException;
import com.kayconect.common.exception.ResourceNotFoundException;
import com.kayconect.common.persistence.DatabaseClock;
import com.kayconect.sharing.domain.CardQrCode;
import com.kayconect.sharing.domain.ScanSource;
import com.kayconect.sharing.infrastructure.CardQrCodeRepository;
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
    private final AuthorizationService authorizationService;
    private final QrCodeRenderer renderer;

    QrCodeService(
            CardQrCodeRepository qrCodeRepository,
            CardDirectory cardDirectory,
            AuthorizationService authorizationService,
            QrCodeRenderer renderer) {
        this.qrCodeRepository = qrCodeRepository;
        this.cardDirectory = cardDirectory;
        this.authorizationService = authorizationService;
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

    private CardReference requireOwnedCard(UUID cardId) {
        UUID userId = authorizationService.personalContext().userId();
        return cardDirectory.findOwned(cardId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("CARD_NOT_FOUND", "Carte introuvable."));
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
        return "kayconect-qr-" + card.publicId() + "-v" + qrCode.getRenderVersion() + "." + extension;
    }
}
