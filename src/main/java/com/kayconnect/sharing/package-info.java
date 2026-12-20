/**
 * Module Sharing : partage des cartes. QR Codes (génération PNG/SVG, rendu versionné), point
 * d'entrée public {@code /p/{publicId}} qui enregistre l'accès puis redirige vers la page publique,
 * et statistiques de scans.
 *
 * <p>Le QR Code n'encode que l'URL permanente de la carte (jamais de coordonnées) : le profil peut
 * évoluer sans réimpression. La même URL servira aux puces NFC (lot 13).
 */
package com.kayconnect.sharing;
