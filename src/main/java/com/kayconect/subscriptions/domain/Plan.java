package com.kayconect.subscriptions.domain;

import com.kayconect.common.exception.BusinessRuleException;
import com.kayconect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * Offre du catalogue. Le code, le périmètre, la gratuité et la facturation par siège sont fixés par
 * la migration ; l'administration ajuste libellés, limites, tarifs et disponibilité.
 *
 * <p>Offre par siège : les limites de profils et de cartes s'entendent par siège, le nombre de sièges
 * est choisi à la commande. Sinon les limites sont absolues ({@code maxSeats} pour une organisation).
 */
@Entity
@Table(name = "plans")
public class Plan extends AuditableEntity {

    public static final String CURRENCY = "XOF";

    @Column(name = "code", nullable = false, updatable = false)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, updatable = false)
    private PlanScope scope;

    @Column(name = "free", nullable = false, updatable = false)
    private boolean free;

    @Column(name = "per_seat", nullable = false, updatable = false)
    private boolean perSeat;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "max_profiles", nullable = false)
    private int maxProfiles;

    @Column(name = "max_cards", nullable = false)
    private int maxCards;

    @Column(name = "max_seats")
    private Integer maxSeats;

    @Column(name = "premium_templates", nullable = false)
    private boolean premiumTemplates;

    @Column(name = "analytics_history_days")
    private Integer analyticsHistoryDays;

    @Column(name = "monthly_price")
    private Long monthlyPrice;

    @Column(name = "yearly_price")
    private Long yearlyPrice;

    @Column(name = "currency", nullable = false, updatable = false)
    private String currency;

    @Column(name = "available", nullable = false)
    private boolean available;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    protected Plan() {
    }

    /**
     * Valeurs modifiables par l'administration.
     *
     * @param maxSeats             organisation sans facturation par siège uniquement
     * @param analyticsHistoryDays {@code null} : pas de limite propre à l'offre
     * @param monthlyPrice         offres payantes uniquement, comme {@code yearlyPrice}
     */
    public record Settings(String name, String description, int maxProfiles, int maxCards, Integer maxSeats,
            boolean premiumTemplates, Integer analyticsHistoryDays, Long monthlyPrice, Long yearlyPrice,
            boolean available, int displayOrder) {
    }

    public void update(Settings settings) {
        if (free != (settings.monthlyPrice() == null) || free != (settings.yearlyPrice() == null)) {
            throw new BusinessRuleException("PLAN_INVALID",
                    free ? "Une offre gratuite n'a pas de tarif." : "Une offre payante a un tarif mensuel et annuel.");
        }
        if ((scope == PlanScope.ORGANIZATION && !perSeat) != (settings.maxSeats() != null)) {
            throw new BusinessRuleException("PLAN_INVALID",
                    "Le nombre de sièges ne se fixe que pour une offre d'organisation non facturée par siège.");
        }
        if (free && !settings.available()) {
            throw new BusinessRuleException("PLAN_INVALID", "L'offre gratuite reste toujours disponible.");
        }
        this.name = settings.name().strip();
        this.description = settings.description() == null || settings.description().isBlank()
                ? null
                : settings.description().strip();
        this.maxProfiles = settings.maxProfiles();
        this.maxCards = settings.maxCards();
        this.maxSeats = settings.maxSeats();
        this.premiumTemplates = settings.premiumTemplates();
        this.analyticsHistoryDays = settings.analyticsHistoryDays();
        this.monthlyPrice = settings.monthlyPrice();
        this.yearlyPrice = settings.yearlyPrice();
        this.available = settings.available();
        this.displayOrder = settings.displayOrder();
    }

    /** Prix d'une période, multiplié par le nombre de sièges pour une offre par siège. */
    public long price(BillingPeriod period, int seats) {
        if (free) {
            return 0;
        }
        long unit = period == BillingPeriod.MONTHLY ? monthlyPrice : yearlyPrice;
        return perSeat ? Math.multiplyExact(unit, seats) : unit;
    }

    public int profileLimit(int seats) {
        return perSeat ? Math.multiplyExact(maxProfiles, seats) : maxProfiles;
    }

    public int cardLimit(int seats) {
        return perSeat ? Math.multiplyExact(maxCards, seats) : maxCards;
    }

    /** Sièges d'une organisation ; {@code null} pour une offre personnelle. */
    public Integer seatLimit(int seats) {
        if (scope == PlanScope.PERSONAL) {
            return null;
        }
        return perSeat ? seats : maxSeats;
    }

    public String getCode() {
        return code;
    }

    public PlanScope getScope() {
        return scope;
    }

    public boolean isFree() {
        return free;
    }

    public boolean isPerSeat() {
        return perSeat;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public int getMaxProfiles() {
        return maxProfiles;
    }

    public int getMaxCards() {
        return maxCards;
    }

    public Integer getMaxSeats() {
        return maxSeats;
    }

    public boolean isPremiumTemplates() {
        return premiumTemplates;
    }

    public Integer getAnalyticsHistoryDays() {
        return analyticsHistoryDays;
    }

    public Long getMonthlyPrice() {
        return monthlyPrice;
    }

    public Long getYearlyPrice() {
        return yearlyPrice;
    }

    public String getCurrency() {
        return currency;
    }

    public boolean isAvailable() {
        return available;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }
}
