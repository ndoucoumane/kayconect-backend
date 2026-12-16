# ADR 0009 — Fonctionnalités B2B : invitations, cartes d'entreprise, branding, équipes

- **Statut :** accepté (sièges, profils et cartes d'entreprise limités par l'offre : ADR 0012)
- **Date :** 2026-12-16

## Contexte

Une entreprise équipe ses collaborateurs de cartes (souvent imprimées ou NFC, donc payées). Elle doit
pouvoir les inviter, leur attribuer des cartes à son image, organiser ses équipes et récupérer les
cartes au départ d'un collaborateur.

## Décisions

| Sujet | Décision |
|---|---|
| Entrée dans une organisation | **Uniquement par invitation acceptée** (l'ajout direct du lot 1 est retiré : consentement et aucune fuite sur l'existence d'un compte). Token 256 bits (empreinte SHA-256), 7 jours, renvoi (nouveau token, 1/min), révocation, refus. Acceptation par un compte actif dont l'email vérifié est celui de l'invitation ; pour toute autre personne, l'invitation est introuvable. Inviter un propriétaire exige `MEMBER_MANAGE_OWNERS`. |
| Propriété | Profils et cartes d'entreprise **appartiennent à l'organisation** (`owner_user_id` nul, `owner_organization_id`), avec un **titulaire** facultatif (collaborateur actif). Contraintes en base : un seul propriétaire, titulaire seulement pour une carte d'entreprise, jamais carte principale. |
| Gestion | Règle d'accès unique (`ProfileAccess`, `CardAccess`) : propriétaire individuel, ou membre de l'organisation propriétaire disposant de `ORGANIZATION_CARDS_MANAGE`. Tous les endpoints existants (profil, médias, cycle de vie, alias, QR, statistiques) servent ainsi aux deux. Le titulaire consulte ses cartes (`/cards/assigned`). |
| Départ | Retrait ou départ volontaire → événement `MembershipEnded` : cartes d'entreprise du collaborateur suspendues et désattribuées, profils personnels détachés de l'organisation. La carte est réattribuable sur la même URL (puce NFC réutilisable). |
| Branding | Logo téléversé (PNG/JPEG/WebP ≤ 2 Mo, SVG refusé), remplaçant l'URL libre du lot 1. Design d'entreprise **imposé** aux cartes d'entreprise (`organization_designs`, même mécanisme de version épinglée que l'ADR 0008). Page publique : bloc `organization` (nom, logo, couleur). Carte d'entreprise non exposée si l'organisation n'est pas active. |
| Équipes | Départements (1 au plus par collaborateur, index unique partiel) et équipes (rattachables à un département, plusieurs par collaborateur). Gestion : `TEAM_MANAGE` (OWNER, ADMIN, MANAGER). |
| Emails | Module `mailing` (port `Mailer`, SMTP) partagé par les emails de compte et les invitations, envoi après validation de la transaction. |
| Découplage | `memberships` publie l'événement ; `cards` et `profiles` réagissent. Le nom des organisations est obtenu par le port `OrganizationNameProvider` (implémenté par `organizations`). |

## Conséquences

- Quotas des cartes et profils d'entreprise : à définir avec les abonnements (lot 11).
- Le titulaire ne modifie pas lui-même sa carte d'entreprise ; une délégation fine pourra être
  ajoutée si le besoin apparaît.
