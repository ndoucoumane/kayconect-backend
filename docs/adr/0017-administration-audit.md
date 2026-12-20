# ADR 0017 — Administration globale, journal d'audit et remboursements

- **Statut :** accepté
- **Date :** 2026-12-17

## Contexte

L'équipe KayConnect doit administrer la plateforme (comptes, organisations, cartes, abonnements,
commandes, paiements, statistiques) et tracer les actions sensibles dans un journal protégé contre les
modifications. Les remboursements, écartés des lots 11 et 12, sont traités ici.

## Décisions

| Sujet | Décision |
|---|---|
| Répartition | Chaque module administre ses objets (`/api/v1/platform/...`) : organisations (`organizations`), cartes (`cards`), abonnements (`subscriptions`), commandes et catalogue (`physicalcards`)… Le module `administration` porte ce qui n'appartient à aucun module : comptes utilisateurs (Identity ne peut dépendre d'Authorization) et statistiques globales. |
| Comptes | Recherche ; suspension (connexion refusée, sessions révoquées), réactivation, désactivation ; rôle plateforme. Un administrateur n'agit jamais sur son propre compte ; au moins un SUPER_ADMIN actif subsiste (verrou sur les administrateurs). |
| Organisations | Recherche, détail (sièges utilisés), suspension (lecture seule, cartes d'entreprise dépubliées) et réactivation. |
| Cartes | Recherche par identifiant public ou alias ; suspension pour abus (`platform_suspended_at`) : la carte n'est plus publiée et son propriétaire ne peut ni la publier ni la réactiver ; seule la plateforme lève la suspension. |
| Statistiques | Comptes, organisations et cartes par statut, abonnements payants en cours par offre, essais, chiffre d'affaires mensuel sur 12 mois (factures moins avoirs), commandes par statut, puces NFC actives, scans sur 30 jours. Requêtes SQL de reporting en lecture seule sur les tables des modules, assumées pour ce tableau de bord. |
| Journal d'audit | Module `audit` : `AuditLog.record` dans la transaction de l'action (une action annulée n'est pas journalisée). Auteur (utilisateur courant, absent pour le système), action, objet, organisation, détails JSON (clés triées, jamais de secret). |
| Périmètre | Toute action d'administration (offres, devis, paiements, remboursements, catalogue, stock, zones, commandes, modèles, NFC atelier, notifications, comptes, organisations, cartes) et les actions sensibles des utilisateurs : changement et réinitialisation du mot de passe, rôle ou départ d'un membre, suspension et archivage d'une carte, désactivation d'une puce NFC. Les connexions restent dans les sessions et le verrouillage du lot 2. |
| Inaltérabilité | Triggers PostgreSQL refusant `UPDATE`, `DELETE` et `TRUNCATE`. Chaque entrée porte `SHA-256(empreinte précédente ‖ contenu canonique)` ; les écritures sont sérialisées par un verrou PostgreSQL jusqu'à la fin de la transaction. La vérification recalcule la chaîne et signale la première entrée altérée ; conserver la dernière empreinte hors de la base permet de détecter aussi la suppression des dernières entrées. |
| Avoirs | Document immuable de la table des factures (`kind = CREDIT_NOTE`), numéroté `AV-AAAA-NNNNNN` dans sa propre séquence sans trou, reprenant vendeur, client, devise et taxe de la facture créditée ; le total des avoirs d'une facture ne dépasse jamais son montant. PDF « AVOIR ». |
| Remboursements | Le virement est effectué hors plateforme ; sa référence est conservée. Commande de cartes réglée non encore fabriquée → `REFUNDED` : avoir, stock rendu, exemplaires annulés, client prévenu. Paiement d'abonnement réglé → `REFUNDED` : avoir ; si sa période n'est pas terminée, elle doit être la dernière et est retirée (renouvellement non commencé : retour à l'échéance précédente ; période en cours : fin immédiate des droits, sans délai de grâce). Remboursement total uniquement. |

## Conséquences

- Les écritures auditées sont sérialisées : acceptable pour le volume d'actions sensibles ; à revoir
  (journal partitionné, horodatage externe) si ce volume devient important.
- Un accès privilégié à la base peut désactiver les triggers : la chaîne d'empreintes le révèle à la
  vérification. Exporter régulièrement la dernière empreinte renforce la preuve.
- Remboursements partiels et remboursement d'une commande en fabrication : non pris en charge.
