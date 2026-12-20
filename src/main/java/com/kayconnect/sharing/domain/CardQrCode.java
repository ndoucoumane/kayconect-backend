package com.kayconnect.sharing.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Réglages de rendu du QR Code d'une carte. Le contenu encodé n'est pas stocké : c'est toujours
 * l'URL permanente de la carte, qui ne peut pas changer.
 */
@Entity
@Table(name = "card_qr_codes")
public class CardQrCode extends AuditableEntity {

    public static final ErrorCorrection DEFAULT_ERROR_CORRECTION = ErrorCorrection.H;
    public static final int DEFAULT_MARGIN = 4;
    public static final String DEFAULT_FOREGROUND = "#000000";
    public static final String DEFAULT_BACKGROUND = "#FFFFFF";

    @Column(name = "card_id", nullable = false, updatable = false)
    private UUID cardId;

    @Enumerated(EnumType.STRING)
    @Column(name = "error_correction", nullable = false)
    private ErrorCorrection errorCorrection;

    @Column(name = "margin", nullable = false)
    private int margin;

    @Column(name = "foreground_color", nullable = false)
    private String foregroundColor;

    @Column(name = "background_color", nullable = false)
    private String backgroundColor;

    @Column(name = "render_version", nullable = false)
    private int renderVersion;

    @Column(name = "regenerated_at")
    private Instant regeneratedAt;

    protected CardQrCode() {
    }

    public CardQrCode(UUID cardId) {
        this.cardId = Objects.requireNonNull(cardId, "cardId");
        this.errorCorrection = DEFAULT_ERROR_CORRECTION;
        this.margin = DEFAULT_MARGIN;
        this.foregroundColor = DEFAULT_FOREGROUND;
        this.backgroundColor = DEFAULT_BACKGROUND;
        this.renderVersion = 1;
    }

    /**
     * Régénération contrôlée : seul le rendu change, l'URL encodée reste la même ; chaque
     * régénération incrémente la version (utile pour identifier un tirage imprimé).
     */
    public void regenerate(ErrorCorrection errorCorrection, int margin, String foregroundColor,
            String backgroundColor, Instant now) {
        String foreground = QrColors.normalize(foregroundColor);
        String background = QrColors.normalize(backgroundColor);
        QrColors.requireReadable(foreground, background);
        this.errorCorrection = Objects.requireNonNull(errorCorrection, "errorCorrection");
        this.margin = margin;
        this.foregroundColor = foreground;
        this.backgroundColor = background;
        this.renderVersion++;
        this.regeneratedAt = now;
    }

    public UUID getCardId() {
        return cardId;
    }

    public ErrorCorrection getErrorCorrection() {
        return errorCorrection;
    }

    public int getMargin() {
        return margin;
    }

    public String getForegroundColor() {
        return foregroundColor;
    }

    public String getBackgroundColor() {
        return backgroundColor;
    }

    public int getRenderVersion() {
        return renderVersion;
    }

    public Instant getRegeneratedAt() {
        return regeneratedAt;
    }
}
