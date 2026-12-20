/**
 * Module NFC : puces NFC associées aux cartes numériques, intégrées à une carte physique KayConnect ou
 * autonomes (autocollants, porte-clés).
 *
 * <p>Une puce porte, en enregistrement NDEF, l'URL publique permanente de sa carte numérique (la même
 * que le QR Code, avec {@code ?src=nfc}) : jamais de coordonnées. Son UID l'identifie mais n'authentifie
 * rien ; l'association exige un utilisateur authentifié qui gère la carte, au moyen d'une session à usage
 * unique, ou l'atelier KayConnect. Chaque association, remplacement et désactivation est historisé.
 * Les modèles de puces sont décrits indépendamment du fabricant ({@code ChipModel}).
 */
package com.kayconnect.nfc;
