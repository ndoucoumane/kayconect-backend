# ADR 0012 — Abonnements : offres, droits, commandes et paiement manuel

- **Statut :** accepté
- **Date :** 2026-12-16
- **Remplace partiellement :** ADR 0004 (quota de profils), ADR 0005 (quota de cartes), ADR 0008 (accès premium)

## Contexte

KayConect doit monétiser des offres personnelles et des offres d'entreprise. Le marché visé (zone UEMOA)
règle surtout par virement et mobile money, sans prélèvement récurrent ; aucun prestataire de paiement
en ligne n'est encore retenu. Les modules Cards, Profiles, Design et Memberships appliquaient déjà des
limites fixées par configuration, derrière des ports prévus pour ce lot.

## Décisions

| Sujet | Décision |
|---|---|
| Module | `subscriptions` implémente les ports déclarés par les autres modules, désormais publics à leur racine : `CardQuotaPolicy`, `ProfileQuotaPolicy`, `TemplateAccessPolicy`, `SeatPolicy` (Memberships), `AnalyticsHistoryPolicy` (Analytics). Aucun module ne dépend de `subscriptions`. Les limites par configuration (`KAYCONECT_CARDS_MAX_PER_USER`, `KAYCONECT_PROFILES_MAX_PER_USER`, `KAYCONECT_DESIGN_PREMIUM_OPEN`) sont supprimées. |
| Catalogue | Table `plans`, initialisée par la migration V11, tarifs en XOF (entiers). Code, périmètre (`PERSONAL`/`ORGANIZATION`), gratuité et facturation par siège sont fixes ; libellés, limites, tarifs et disponibilité sont modifiables par SUPER_ADMIN et s'appliquent aussitôt. Une offre gratuite par périmètre, toujours disponible. |
| Offres initiales | `FREE` : 1 profil, 1 carte, 30 jours de statistiques. `PRO` : 3 profils, 5 cartes, modèles premium, statistiques complètes — 3 000 XOF/mois, 30 000 XOF/an. `ORGANIZATION_FREE` : 3 sièges, 2 profils et 3 cartes d'entreprise, 30 jours. `BUSINESS` (par siège) : 1 profil et 2 cartes par siège, premium, statistiques complètes — 2 500 XOF/siège/mois, 25 000 XOF/siège/an. |
| Droits | Déduits à chaque lecture des dates de l'abonnement (pas d'état à synchroniser) : offre payante tant que la période court, puis pendant 7 jours de grâce si elle n'a pas été résiliée ; sinon offre gratuite du périmètre. Les limites ne bloquent que les créations : rien n'est supprimé après un passage à une offre inférieure. |
| Sièges | Membres actifs + invitations en attente non expirées, vérifiés à l'invitation, au renvoi d'une invitation expirée et à l'acceptation (membres actifs seuls), sous verrou PostgreSQL par organisation. Une commande par siège couvre au moins les sièges occupés. |
| Commande | Fige offre, périodicité (mensuelle/annuelle), sièges et montant ; référence `KC-XXXXXXXX` ; valable 7 jours ; une seule en attente par titulaire (la nouvelle remplace l'ancienne). Nature : `NEW`, `RENEWAL` (mêmes conditions, la période est prolongée depuis son échéance) ou `CHANGE` (nouvelle période au paiement, crédit au prorata du temps restant de la période active, plafonné au prix ; montant nul : effet immédiat). |
| Paiement | Port `PaymentProvider`. Prestataire `MANUAL` : consignes configurables (`KAYCONECT_BILLING_MANUAL_INSTRUCTIONS`) portant la référence, envoyées par email ; SUPER_ADMIN confirme le règlement reçu (référence de l'opération facultative), ce qui active ou prolonge l'abonnement. |
| Droits d'accès | Abonnement personnel : l'utilisateur. Abonnement d'organisation : permission `BILLING_MANAGE` (propriétaires uniquement). Catalogue des offres disponibles : public. |
| Résiliation | À échéance, sans délai de grâce ; annulable tant que la période court. |
| Notifications | Emails : commande (consignes), activation, rappel 7 jours avant l'échéance, fin de l'offre ; une seule fois par période, par une tâche quotidienne (08:00 UTC, verrou PostgreSQL) qui n'influe pas sur les droits. |

## Conséquences

- Les abonnements sans prélèvement automatique reposent sur les rappels : un client qui ne renouvelle
  pas revient à l'offre gratuite après le délai de grâce.
- Brancher un prestataire en ligne (mobile money, carte) consiste à implémenter `PaymentProvider` et à
  confirmer le paiement sur sa notification signée, sans changer le domaine.
- Pas de facture fiscale ni de remboursement : hors périmètre de ce lot.
- Le changement de tarif ne touche pas les commandes passées ; les nouvelles limites s'appliquent aux
  abonnés en cours dès la modification.
