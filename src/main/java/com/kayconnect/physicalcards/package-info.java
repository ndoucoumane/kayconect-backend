/**
 * Module PhysicalCards : vente des cartes physiques KayConnect (PVC, premium, métal ; QR seul ou NFC).
 *
 * <p>Catalogue et stock administrés par la plateforme, zones de livraison à forfait, commandes réglées
 * d'avance (module Payments, références {@code CMD-XXXXXXXX}) et facturées (module Invoicing), suivi de
 * fabrication et de livraison. Chaque exemplaire payé devient une carte physique, distincte de la carte
 * numérique à laquelle elle est liée et dont elle porte l'URL publique permanente.
 *
 * <p>API publique : {@link com.kayconnect.physicalcards.PhysicalCardDirectory} (lecture).
 */
package com.kayconnect.physicalcards;
