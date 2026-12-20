# ADR 0016 — Notifications

- **Statut :** accepté
- **Date :** 2026-12-17

## Contexte

Jusqu'au lot 13, chaque module envoyait ses emails directement en SMTP après validation de sa
transaction : un échec était journalisé puis perdu, sans reprise ni trace consultable. Le lot 14
centralise les notifications (compte, invitations, organisations, contacts, abonnements, commandes,
administration), avec tentatives, erreurs et journal, et doit permettre d'ajouter WhatsApp et SMS.

## Décisions

| Sujet | Décision |
|---|---|
| Module | `notifications`, dépendant de `mailing`, `identity`, `authorization`. API : `NotificationService.enqueue(NotificationRequest)` et `notifyOperations`. Les modules qui notifient en dépendent ; il ne dépend d'aucun d'eux. |
| Boîte d'envoi transactionnelle | La notification est enregistrée (`notifications`) dans la transaction de l'opération qui la produit : une opération annulée n'envoie rien, une opération validée est notifiée. Les modules publient leurs événements de message (`AccountEmail`, `InvitationMail`, `BillingMail`, `OrderMail`…) traités dans la transaction (`@EventListener`). |
| Livraison | Première tentative aussitôt après validation, dans sa propre transaction ; la notification est verrouillée (`FOR UPDATE SKIP LOCKED`) : jamais deux livraisons simultanées, même à plusieurs instances. Livraison « au moins une fois ». |
| Reprises | Délais croissants configurables (1 min, 5 min, 30 min, 2 h), tâche toutes les minutes ; au-delà, `ABANDONED`. SUPER_ADMIN peut relancer une notification abandonnée (nouveau cycle de délais, journal continu). |
| Journal | Chaque tentative (`notification_attempts`) : rang, date, succès, erreur. Consultation et filtres par statut, catégorie, destinataire (SUPER_ADMIN). |
| Canaux | Port `NotificationChannel` ; adaptateur email (module Mailing). `SMS` et `WHATSAPP` sont prévus dans le modèle (adresse E.164) : brancher un prestataire consiste à ajouter un adaptateur. Une notification vers un canal sans adaptateur est refusée. |
| Données sensibles | Une notification portant un lien à usage unique (vérification d'email, réinitialisation du mot de passe, invitation) est sensible : son contenu est effacé dès qu'elle est délivrée ou abandonnée (objet et métadonnées conservés). Tout contenu est effacé après 90 jours. |
| Organisations | Invitation acceptée ou déclinée (à son auteur), départ ou retrait d'un collaborateur (aux propriétaires et administrateurs), carte d'entreprise attribuée (au titulaire, sauf auto-attribution). |
| Administration | Boîte d'exploitation `KAYCONNECT_OPS_EMAIL` (rien si vide) : règlement manuel attendu (abonnement, commande de cartes), commande réglée à fabriquer. Le port `PaymentProvider` indique si le prestataire exige une confirmation manuelle. |

## Conséquences

- En test, l'envoi SMTP est remplacé par une capture en mémoire ; les reprises planifiées sont
  désactivées et déclenchées par les tests.
- Pas de préférences de notification : ce sont des messages transactionnels. Un centre de notifications
  dans l'application reste possible sur la même table.
- Le module Mailing ne sert plus qu'au canal email.
