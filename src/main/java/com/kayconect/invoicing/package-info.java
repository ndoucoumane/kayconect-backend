/**
 * Module Invoicing : factures des ventes KayConect (abonnements, puis commandes de cartes physiques).
 *
 * <p>Une facture est émise une seule fois par opération source, numérotée sans trou par année,
 * immuable (garanti par la base) et conserve les mentions du vendeur et du client à la date
 * d'émission. Son PDF est stocké dans le stockage objet.
 *
 * <p>API publique : {@link com.kayconect.invoicing.InvoiceService}.
 */
package com.kayconect.invoicing;
