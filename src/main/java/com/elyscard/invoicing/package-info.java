/**
 * Module Invoicing : factures des ventes ElysCard (abonnements, puis commandes de cartes physiques).
 *
 * <p>Une facture est émise une seule fois par opération source, numérotée sans trou par année,
 * immuable (garanti par la base) et conserve les mentions du vendeur et du client à la date
 * d'émission. Son PDF est stocké dans le stockage objet.
 *
 * <p>API publique : {@link com.elyscard.invoicing.InvoiceService}.
 */
package com.elyscard.invoicing;
