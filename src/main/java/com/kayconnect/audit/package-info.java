/**
 * Module Audit : journal des actions sensibles (administration KayConnect, sécurité des comptes, rôles
 * dans les organisations, cartes, paiements, NFC).
 *
 * <p>Une entrée est enregistrée dans la transaction de l'action ({@link com.kayconnect.audit.AuditLog#record}) :
 * une action annulée n'est pas journalisée. Le journal est en ajout seul (garanti par la base) et chaque
 * entrée est chaînée à la précédente par une empreinte SHA-256 : toute modification ou suppression est
 * détectée par la vérification de la chaîne.
 */
package com.kayconnect.audit;
