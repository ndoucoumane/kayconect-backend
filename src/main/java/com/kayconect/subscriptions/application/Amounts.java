package com.kayconect.subscriptions.application;

import java.util.Locale;

/**
 * Montants en unités entières (XOF), affichés avec un espace comme séparateur de milliers.
 */
public final class Amounts {

    private Amounts() {
    }

    public static String format(long amount) {
        return String.format(Locale.ROOT, "%,d", amount).replace(',', ' ');
    }
}
