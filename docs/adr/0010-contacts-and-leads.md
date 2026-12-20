# ADR 0010 — Contacts et gestion des prospects

- **Statut :** accepté
- **Date :** 2026-12-16

## Contexte

KayConnect devient un outil de networking : les utilisateurs enregistrent les personnes rencontrées
et en assurent le suivi ; les visiteurs d'une carte peuvent laisser leurs coordonnées. Ce sont des
données personnelles de tiers, soumises au consentement, à la minimisation et au droit à l'effacement.

## Décisions

| Sujet | Décision |
|---|---|
| Propriété | Contact **personnel** (propriétaire seul) ou **d'entreprise** (appartient à l'organisation ; `owner_user_id` = collecteur). |
| Visibilité | Règle unique `ContactAccess` : contact d'entreprise visible par son collecteur tant qu'il est membre (`CONTACTS_COLLECT` : tous sauf VIEWER) et par `CONTACTS_MANAGE` (OWNER, ADMIN, MANAGER). Pour tout autre, introuvable (404). |
| Départ | Les contacts d'entreprise restent à l'organisation ; les rappels du collaborateur sur ces contacts sont supprimés (`MembershipEnded`). |
| Suivi | Catégorie, statut de prospect (`NEW` → `WON`/`LOST`), tags normalisés (20 max), notes (suppression par leur auteur), interactions horodatées, rappels personnels (notification au lot 14). |
| Consentement | Date, origine (`FORM` : case cochée par la personne ; `DECLARED` : recueilli de vive voix), version du texte, accord marketing séparé. Obligatoire pour un contact issu du formulaire (contrainte en base). |
| Formulaire public | `POST /api/v1/public/cards/{publicId}/contact-requests` sur carte active : consentement obligatoire, champ piège (robot ignoré silencieusement), 5 envois/heure/IP via empreinte HMAC (IP non stockée). Destinataire : propriétaire (carte personnelle) ou organisation avec le titulaire comme collecteur (carte d'entreprise), prévenu par email après validation. |
| Export | CSV UTF-8 avec BOM, séparateur `;` (Excel FR), **cellules commençant par `= + - @` neutralisées** (injection de formules) ; vCard 3.0. L'export respecte la visibilité. |
| Effacement | Suppression définitive du contact, tags, notes, interactions et rappels ; trace `contact_erasures` (identifiant, organisation, auteur, date) sans donnée personnelle. |

## Conséquences

- La recherche textuelle utilise `LIKE` ; un index trigramme pourra être ajouté si les volumes le
  justifient (lot 16).
- Durée de conservation automatique des contacts : à définir (lot 15/16).
