package com.kayconnect.common.validation;

/**
 * Expressions régulières partagées par les validations Jakarta.
 */
public final class ValidationPatterns {

    /** Numéro de téléphone international au format E.164 (ex. +221771234567). */
    public static final String E164_PHONE = "^\\+[1-9]\\d{6,14}$";

    /** Identifiant d'URL : minuscules, chiffres et tirets non consécutifs. */
    public static final String SLUG = "^[a-z0-9]+(-[a-z0-9]+)*$";

    /** Couleur hexadécimale #RRGGBB. */
    public static final String HEX_COLOR = "^#[0-9A-Fa-f]{6}$";

    /** Langue BCP 47 simplifiée (ex. fr, fr-SN, en). */
    public static final String LOCALE = "^[a-z]{2}(-[A-Z]{2})?$";

    /** URL HTTPS. */
    public static final String HTTPS_URL = "^https://\\S+$";

    /** URL HTTP ou HTTPS. */
    public static final String HTTP_URL = "^https?://\\S+$";

    /**
     * Valeur de configuration effectivement résolue : rejette un {@code ${VARIABLE}} resté littéral
     * parce que la variable d'environnement est absente.
     */
    public static final String RESOLVED_VALUE = "^(?!\\$\\{).+$";

    private ValidationPatterns() {
    }
}
