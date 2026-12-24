package com.elyscard.subscriptions.domain;

import com.elyscard.common.exception.BusinessRuleException;
import com.elyscard.common.persistence.AuditableEntity;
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

    /** Sur devis : sans tarif public, souscrit par un contrat créé par l'administration. */
    @Column(name = "quote_only", nullable = false, updatable = false)
    private boolean quoteOnly;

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

    /** Durée de l'essai gratuit, ou {@code null} : pas d'essai. */
    @Column(name = "trial_days")
    private Integer trialDays;

    @Column(name = "monthly_price")
    private Long monthlyPrice;

    @Column(name = "yearly_price")
    private Long yearlyPrice;

    /** Support de carte physique offert à chaque souscription payée, ou {@code null}. */
    @Column(name = "included_card_product_code", updatable = false)
    private String includedCardProductCode;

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
     * @param trialDays            offres payantes à tarif public uniquement ; {@code null} : pas d'essai
     * @param monthlyPrice         offres payantes à tarif public uniquement ; {@code null} : offre à l'année seulement
     * @param yearlyPrice          offres payantes à tarif public uniquement
     */
    public record Settings(String name, String description, int maxProfiles, int maxCards, Integer maxSeats,
            boolean premiumTemplates, Integer analyticsHistoryDays, Integer trialDays, Long monthlyPrice,
            Long yearlyPrice, boolean available, int displayOrder) {
    }

    public void update(Settings settings) {
        boolean priced = !free && !quoteOnly;
        if (priced != (settings.yearlyPrice() != null) || (!priced && settings.monthlyPrice() != null)) {
            throw new BusinessRuleException("PLAN_INVALID", priced
                    ? "Une offre payante a un tarif annuel."
                    : "Une offre gratuite ou sur devis n'a pas de tarif public.");
        }
        if (!priced && settings.trialDays() != null) {
            throw new BusinessRuleException("PLAN_INVALID", "Seule une offre à tarif public propose un essai.");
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
        this.trialDays = settings.trialDays();
        this.monthlyPrice = settings.monthlyPrice();
        this.yearlyPrice = settings.yearlyPrice();
        this.available = settings.available();
        this.displayOrder = settings.displayOrder();
    }

    /** Prix public d'une période, multiplié par le nombre de sièges pour une offre par siège. */
    public long price(BillingPeriod period, int seats) {
        if (free || quoteOnly) {
            throw new IllegalStateException("Plan " + code + " has no public price");
        }
        if (!offers(period)) {
            throw new BusinessRuleException("BILLING_PERIOD_NOT_OFFERED",
                    "L'offre " + name + " n'est proposée qu'à l'année.");
        }
        long unit = period == BillingPeriod.MONTHLY ? monthlyPrice : yearlyPrice;
        return perSeat ? Math.multiplyExact(unit, seats) : unit;
    }

    /** Période souscriptible : l'annuel pour toute offre payante, le mensuel si elle a un tarif mensuel. */
    public boolean offers(BillingPeriod period) {
        return period == BillingPeriod.YEARLY || monthlyPrice != null;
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

    public boolean isQuoteOnly() {
        return quoteOnly;
    }

    public Integer getTrialDays() {
        return trialDays;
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

    public String getIncludedCardProductCode() {
        return includedCardProductCode;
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
