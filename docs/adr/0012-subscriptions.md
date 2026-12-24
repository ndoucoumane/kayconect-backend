# ADR 0012 — Abonnements : offres, droits, essais, devis, commandes et paiements

- **Statut :** accepté
- **Date :** 2026-12-16
- **Remplace partiellement :** ADR 0004 (quota de profils), ADR 0005 (quota de cartes), ADR 0008 (accès premium)

## Contexte

ElysCard doit monétiser des offres personnelles et des offres d'entreprise. Le marché visé (zone UEMOA)
règle surtout par virement et mobile money, sans prélèvement récurrent ; aucun prestataire de paiement
en ligne n'est encore retenu. Les modules Cards, Profiles, Design et Memberships appliquaient déjà des
limites fixées par configuration, derrière des ports prévus pour ce lot.

## Décisions

| Sujet | Décision |
|---|---|
| Module | `subscriptions` implémente les ports déclarés par les autres modules, désormais publics à leur racine : `CardQuotaPolicy`, `ProfileQuotaPolicy`, `TemplateAccessPolicy`, `SeatPolicy` (Memberships), `AnalyticsHistoryPolicy` (Analytics). Aucun module ne dépend de `subscriptions`. Les limites par configuration (`ELYSCARD_CARDS_MAX_PER_USER`, `ELYSCARD_PROFILES_MAX_PER_USER`, `ELYSCARD_DESIGN_PREMIUM_OPEN`) sont supprimées. |
| Catalogue | Table `plans`, initialisée par la migration V11, tarifs en XOF (entiers). Code, périmètre (`PERSONAL`/`ORGANIZATION`), gratuité et facturation par siège sont fixes ; libellés, limites, tarifs et disponibilité sont modifiables par SUPER_ADMIN et s'appliquent aussitôt. Une offre gratuite par périmètre, toujours disponible. Depuis V19, offres personnelles BASIC (9 900), PRO (14 900) et ELITE (34 900) à l'année seulement : le tarif mensuel est facultatif, une période non proposée est refusée (`BILLING_PERIOD_NOT_OFFERED`). L'offre gratuite reste l'offre par défaut. |
| Carte incluse | `included_card_product_code` : support physique offert. Le paiement qui démarre un abonnement à une telle offre (pas un renouvellement aux mêmes conditions, ni un essai) publie `IncludedCardGranted` ; le module PhysicalCards accorde la carte, que le client commande ensuite gratuitement (un exemplaire, livraison offerte, commande réglée aussitôt, sans facture). |
| Offres initiales | `FREE` : 1 profil, 1 carte, 30 jours de statistiques. `PRO` : 3 profils, 5 cartes, modèles premium, statistiques complètes — 3 000 XOF/mois, 30 000 XOF/an, essai 14 jours. `ORGANIZATION_FREE` : 3 sièges, 2 profils et 3 cartes d'entreprise, 30 jours. `BUSINESS` (par siège) : 1 profil et 2 cartes par siège, premium, statistiques complètes — 2 500 XOF/siège/mois, 25 000 XOF/siège/an, essai 14 jours. `ENTERPRISE` : sur devis (migration V12). |
| Sur devis | Offre `quoteOnly` (ENTERPRISE) : visible au catalogue sans tarif, refusée en commande en ligne (`PLAN_ON_QUOTE`). SUPER_ADMIN établit un contrat pour une organisation (`POST /platform/organizations/{id}/quotes`) : prix, sièges, profils et cartes négociés, adressé à un propriétaire actif. Les limites négociées, figées sur la commande puis sur l'abonnement, remplacent celles de l'offre ; un nouveau devis aux mêmes conditions renouvelle. |
| Essai | `trialDays` par offre à tarif public (14 pour PRO et BUSINESS, configurable). Une seule fois, et seulement pour un titulaire qui n'a jamais eu d'abonnement. Prend fin à l'échéance sans délai de grâce, avec rappel avant la fin ; un paiement pendant l'essai ouvre aussitôt une période payée (sans crédit). |
| Droits | Déduits à chaque lecture des dates de l'abonnement (pas d'état à synchroniser) : offre payante tant que la période court, puis pendant 7 jours de grâce si elle n'a pas été résiliée ; sinon offre gratuite du périmètre. Les limites ne bloquent que les créations : rien n'est supprimé après un passage à une offre inférieure. |
| Sièges | Membres actifs + invitations en attente non expirées, vérifiés à l'invitation, au renvoi d'une invitation expirée et à l'acceptation (membres actifs seuls), sous verrou PostgreSQL par organisation. Une commande par siège couvre au moins les sièges occupés. |
| Commande | Fige offre, périodicité (mensuelle/annuelle), sièges et montant ; référence `KC-XXXXXXXX` ; valable 7 jours ; une seule en attente par titulaire (la nouvelle remplace l'ancienne). Nature : `NEW`, `RENEWAL` (mêmes conditions, la période est prolongée depuis son échéance) ou `CHANGE` (nouvelle période au paiement, crédit au prorata du temps restant de la période active, plafonné au prix ; montant nul : effet immédiat). |
| Paiement | Module `payments` depuis le lot 12 ([ADR 0014](0014-physical-card-orders.md)). Port `PaymentProvider`, plusieurs prestataires possibles ; le client choisit son moyen de règlement à la commande (`paymentProvider`, sinon `ELYSCARD_BILLING_DEFAULT_PROVIDER`). Prestataire `MANUAL` : consignes configurables (`ELYSCARD_BILLING_MANUAL_INSTRUCTIONS`) portant la référence, envoyées par email ; SUPER_ADMIN confirme le règlement reçu (référence de l'opération facultative), ce qui active ou prolonge l'abonnement. |
| Notifications de paiement | Webhook public `POST /api/v1/public/payments/{provider}/notifications` ; le prestataire vérifie la signature (401 sinon). Idempotence : table `payment_events`, unique par (prestataire, identifiant d'événement), traitée sous le verrou du titulaire ; un renvoi répond `DUPLICATE`. Un règlement n'est appliqué (`APPLIED`) que pour une commande en attente du même prestataire, au montant et à la devise exacts (`REJECTED` sinon) ; un second règlement d'une commande réglée répond `ALREADY_PAID` ; un échec (`FAILURE_RECORDED`) laisse la commande payable. Toute notification authentique est acquittée (200). |
| Facturation | Chaque paiement non nul est facturé dans la transaction qui l'applique (module `invoicing`, [ADR 0013](0013-invoicing.md)) ; le paiement référence sa facture. |
| Droits d'accès | Abonnement personnel : l'utilisateur. Abonnement d'organisation : permission `BILLING_MANAGE` (propriétaires uniquement). Catalogue des offres disponibles : public. |
| Résiliation | À échéance, sans délai de grâce ; annulable tant que la période court. |
| Notifications | Emails : commande (consignes), activation, rappel 7 jours avant l'échéance, fin de l'offre ; une seule fois par période, par une tâche quotidienne (08:00 UTC, verrou PostgreSQL) qui n'influe pas sur les droits. |

## Conséquences

- Les abonnements sans prélèvement automatique reposent sur les rappels : un client qui ne renouvelle
  pas revient à l'offre gratuite après le délai de grâce.
- Brancher un prestataire en ligne (mobile money, carte) consiste à implémenter `PaymentProvider`
  (`initiate`, `verifyNotification`), sans changer le domaine. Aucun n'est encore livré : seul le
  prestataire manuel est disponible en production ; les tests utilisent un prestataire simulé signé HMAC.
- Remboursements et avoirs : [ADR 0017](0017-administration-audit.md).
- Le changement de tarif ne touche pas les commandes passées ; les nouvelles limites s'appliquent aux
  abonnés en cours dès la modification.
