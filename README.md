# elyscard-backend

> **ElysCard — Le contact devient connexion.**

Backend REST API de ElysCard, une plateforme SaaS d'identité professionnelle numérique et de networking intelligent. Développé avec Java 21 et Spring Boot, il gère les profils professionnels, les cartes de visite numériques, les QR Codes, les accès NFC, les organisations, les contacts, les analytics et les abonnements.

## Stack

| Domaine | Technologie |
|---|---|
| Langage / framework | Java 21, Spring Boot 3.5, Maven (wrapper inclus) |
| Architecture | Monolithe modulaire vérifié par Spring Modulith ([ADR 0001](docs/adr/0001-modular-monolith.md)) |
| Données | PostgreSQL 16, Spring Data JPA / Hibernate, Flyway |
| Sécurité | Spring Security (stateless), JWT Bearer, refresh tokens avec rotation ([ADR 0003](docs/adr/0003-authentication.md)) |
| Stockage | Compatible S3 (AWS SDK v2), MinIO en développement ([ADR 0004](docs/adr/0004-professional-profiles-and-media.md)) |
| Documentation | springdoc-openapi, Swagger UI |
| Tests | JUnit 5, Mockito, Spring Boot Test, MockMvc, Testcontainers |

## Prérequis

- JDK 21
- Docker + Docker Compose (base locale et tests d'intégration)

## Démarrage rapide

```bash
make dev                        # crée .env si besoin, démarre l'infrastructure puis le backend (profil dev)
```

Équivalent sans Make :

```bash
cp .env.example .env            # adapter les valeurs si besoin
docker compose up -d            # PostgreSQL (5440), Mailpit (SMTP 1026, UI 8026), MinIO (API 9010, console 9011)
./mvnw spring-boot:run          # profil dev par défaut
```

`make help` liste toutes les commandes : `make up` / `down` (infrastructure), `make run` (backend seul),
`make test` (unitaires), `make verify` (suite complète), `make it IT=RefundIT` (un test d'intégration),
`make db` (psql), `make docker-build`, `make prod-up` / `prod-logs` / `backup` (production).

| URL | Description |
|---|---|
| http://localhost:8080/actuator/health | Santé de l'application et de la base |
| http://localhost:8080/swagger-ui.html | Swagger UI |
| http://localhost:8080/v3/api-docs | Spécification OpenAPI |
| http://localhost:8026 | Mailpit : emails envoyés en développement |
| http://localhost:9011 | Console MinIO (identifiants dans `.env`) |

## Profils

| Profil | Usage | Particularités |
|---|---|---|
| `dev` | Développement local | Valeurs par défaut pour la base Docker, détails de santé visibles |
| `test` | Tests automatisés | Base fournie par Testcontainers |
| `prod` | Production | Aucun secret par défaut, logs JSON (ECS), Swagger désactivé par défaut |

En `prod`, sont obligatoires : `ELYSCARD_DB_URL`, `ELYSCARD_DB_USERNAME`, `ELYSCARD_DB_PASSWORD`,
`ELYSCARD_JWT_SECRET` (≥ 32 caractères, ex. `openssl rand -base64 48`), `ELYSCARD_MAIL_HOST`,
`ELYSCARD_FRONTEND_BASE_URL`, `ELYSCARD_STORAGE_ENDPOINT`, `ELYSCARD_STORAGE_ACCESS_KEY` et
`ELYSCARD_STORAGE_SECRET_KEY` (le bucket doit exister en production) et
`ELYSCARD_PUBLIC_BASE_URL` (base des URLs publiques des cartes, ex. `https://elyscard.com`) et
`ELYSCARD_VISITOR_HASH_SECRET` (≥ 32 caractères), et éventuellement `ELYSCARD_ANALYTICS_COUNTRY_HEADER`
(en-tête de pays du CDN, `CF-IPCountry` par défaut), `ELYSCARD_BILLING_MANUAL_INSTRUCTIONS` (consignes
de règlement des commandes), `ELYSCARD_CORS_ALLOWED_ORIGINS` (origines du frontend, par défaut `ELYSCARD_FRONTEND_BASE_URL`),
`ELYSCARD_PICKUP_ADDRESS` (point de retrait des cartes physiques), `ELYSCARD_OPS_EMAIL` (boîte d'exploitation :
règlements à confirmer, commandes à fabriquer) et les mentions de facturation `ELYSCARD_INVOICE_SELLER_*` (raison sociale, adresse,
NINEA, RCCM, email) et `ELYSCARD_INVOICE_TAX_RATE_BP` (taxe incluse, 0 par défaut). Le reverse proxy doit router `/p/*` et `/c/*`
vers le backend ([ADR 0006](docs/adr/0006-qr-codes-and-scans.md)). L'application refuse de démarrer sinon.

Variables d'environnement (toutes préfixées `ELYSCARD_`) : voir [.env.example](.env.example).
En `dev`, les valeurs par défaut correspondent à celles de `docker-compose.yml` ; en `prod`, `ELYSCARD_DB_URL`, `ELYSCARD_DB_USERNAME` et `ELYSCARD_DB_PASSWORD` sont obligatoires.

## Production

Déploiement sur un serveur avec Docker Compose (Caddy et HTTPS automatique, PostgreSQL, stockage S3 managé, sauvegardes) :
voir le [guide de déploiement](docs/deployment.md), [`.env.prod.example`](.env.prod.example) et
l'[audit de sécurité](docs/security-audit.md) ([ADR 0018](docs/adr/0018-production-readiness.md)).

- Image : `docker build -t elyscard-backend .` (publiée sur GHCR pour chaque étiquette `vX.Y.Z`).
- Intégration continue : `.github/workflows/ci.yml` (tests complets et image à chaque push) et `release.yml`.
- Tests de charge : [load-tests](load-tests/README.md) (k6).
- Supervision : `/actuator/health/{liveness,readiness}` et `/actuator/prometheus` sur le port interne 8081 en production.

## Tests

```bash
./mvnw test      # tests unitaires (*Tests)
./mvnw verify    # + tests d'intégration (*IT, Docker requis)
```

## Structure

```
src/main/java/com/elyscard/
├── ElysCardApplication.java
├── common/               # noyau partagé : erreurs RFC 9457, audit, pagination, validations
├── authentication/       # inscription, connexion, JWT, sessions, mots de passe, emails de compte
├── mailing/              # envoi SMTP, utilisé par le canal email des notifications
├── notifications/        # boîte d'envoi transactionnelle : canaux, reprises, journal, boîte d'exploitation
├── audit/                # journal d'audit en ajout seul, chaîné par empreintes SHA-256
├── administration/       # administration globale : comptes, statistiques
├── profiles/             # profils professionnels, réseaux sociaux, liens, photo et documents
├── cards/                # cartes numériques, URL publique permanente, alias, cycle de vie
├── sharing/              # QR Codes (PNG/SVG), redirection /p et /c
├── analytics/            # événements (scans, vues, clics, vCard, partages), agrégats, indicateurs
├── publicpage/           # page publique filtrée, liens d'action, vCard
├── design/               # Design Studio : modèles versionnés, personnalisation des cartes
├── contacts/             # contacts et prospects, suivi, export, formulaire public
├── subscriptions/        # offres (XOF), essais, devis, abonnements, commandes et paiements, droits et limites
├── payments/             # prestataires d'encaissement, notifications signées idempotentes
├── invoicing/            # factures numérotées sans trou, immuables, PDF
├── physicalcards/        # cartes physiques : catalogue, stock, livraison, commandes, suivi, exemplaires
├── nfc/                  # puces NFC (NTAG213/215/216) : association sécurisée, NDEF, historique, remplacement
├── storage/              # stockage objet compatible S3, détection du type réel des fichiers
├── core/                 # configuration technique : sécurité, OpenAPI, audit JPA
├── identity/             # utilisateurs (statut du compte, rôle plateforme)
├── authorization/        # contexte tenant, rôles d'organisation, permissions
├── memberships/          # appartenances, invitations, départements et équipes
└── organizations/        # organisations (informations légales, identité visuelle, paramètres)
src/main/resources/
├── application*.yml      # configuration par profil
└── db/migration/         # migrations Flyway
docs/adr/                 # décisions d'architecture
```

Chaque nouveau module métier est un sous-package direct de `com.elyscard`.

Graphe de dépendances (vérifié par `ModularityTests`) :
`identity → common` · `authorization → identity, common` · `memberships → authorization, identity, notifications, common` ·
`organizations → memberships, authorization, common` · `authentication → identity, notifications, common` ·
`storage → common` · `profiles → authorization, storage, common` ·
`cards → profiles, organizations, authorization, notifications, common` · `sharing → cards, analytics, common` ·
`analytics → cards, authorization, identity, common` ·
`publicpage → cards, profiles, design, organizations, common` · `design → cards, authorization, common`.
`contacts → cards, memberships, authorization, identity, notifications, common`.
`invoicing → organizations, identity, storage, authorization, common` ([ADR 0013](docs/adr/0013-invoicing.md)).
`payments → common` : chaque module vendeur implémente son port `PayableOrders` ([ADR 0014](docs/adr/0014-physical-card-orders.md)).
`subscriptions → payments, invoicing, cards, profiles, design, memberships, analytics, organizations, authorization, identity, notifications, common` :
il implémente les ports de limites déclarés par ces modules, qui n'en dépendent pas ([ADR 0012](docs/adr/0012-subscriptions.md)).
`physicalcards → payments, invoicing, cards, subscriptions (événement `IncludedCardGranted`), authorization, identity, notifications, common` ([ADR 0014](docs/adr/0014-physical-card-orders.md)).
`nfc → physicalcards, cards, authorization, common` ([ADR 0015](docs/adr/0015-nfc.md)).
`notifications → mailing, identity, authorization, common` : les modules qui notifient (authentication, memberships,
cards, contacts, subscriptions, physicalcards) en dépendent, jamais l'inverse ([ADR 0016](docs/adr/0016-notifications.md)).
`audit → authorization, common` : les modules qui journalisent en dépendent. `administration → identity, memberships,
authorization, audit, common` ([ADR 0017](docs/adr/0017-administration-audit.md)).
Les départs (`MembershipEnded`) sont propagés par événement ([ADR 0009](docs/adr/0009-business-organizations.md)).

## API (v1)

### Authentification (public)

| Méthode | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/auth/register` | Inscription (202, email de vérification) |
| POST | `/api/v1/auth/login` | Connexion → `accessToken` (15 min) + `refreshToken` (30 j) |
| POST | `/api/v1/auth/refresh` | Rotation des tokens |
| POST | `/api/v1/auth/logout` | Révocation de la session |
| POST | `/api/v1/auth/verify-email` | Vérification de l'email (active le compte) |
| POST | `/api/v1/auth/resend-verification` | Renvoi de l'email de vérification |
| POST | `/api/v1/auth/forgot-password` | Lien de réinitialisation (1 h) |
| POST | `/api/v1/auth/reset-password` | Nouveau mot de passe, déconnexion de toutes les sessions |

### Mon compte (`Authorization: Bearer <accessToken>`)

| Méthode | Endpoint | Description |
|---|---|---|
| GET / PUT | `/api/v1/users/me` | Profil |
| PUT | `/api/v1/users/me/password` | Changement de mot de passe (autres sessions déconnectées) |
| GET | `/api/v1/users/me/sessions` | Appareils connectés |
| DELETE | `/api/v1/users/me/sessions/{id}` | Déconnecter un appareil |

### Profils professionnels (`Authorization: Bearer <accessToken>`)

| Méthode | Endpoint | Description |
|---|---|---|
| POST / GET | `/api/v1/profiles` | Créer (quota par utilisateur) / lister mes profils |
| GET / PUT | `/api/v1/profiles/{id}` | Consulter / modifier (informations et visibilité) |
| PUT | `/api/v1/profiles/{id}/slug` | Changer le slug public |
| GET | `/api/v1/profiles/slug-availability?slug=` | Disponibilité d'un slug |
| POST | `/api/v1/profiles/{id}/activate` · `/deactivate` | Activer / désactiver |
| PUT | `/api/v1/profiles/{id}/social-links` | Remplacer les réseaux sociaux |
| POST / PUT / DELETE | `/api/v1/profiles/{id}/links[/{linkId}]` | Liens professionnels et portfolio |
| PUT / DELETE | `/api/v1/profiles/{id}/photo` | Photo (multipart `file` : JPEG, PNG, WebP ≤ 5 Mo) |
| POST / PUT / DELETE | `/api/v1/profiles/{id}/documents[/{documentId}]` | Documents (multipart `file` : PDF ≤ 10 Mo) |
| GET | `/api/v1/organizations/{orgId}/profiles[/{id}]` | Profils associés à l'organisation (OWNER/ADMIN) |

### Cartes numériques (`Authorization: Bearer <accessToken>`)

| Méthode | Endpoint | Description |
|---|---|---|
| POST / GET | `/api/v1/cards` | Créer (brouillon, quota) / lister (filtres `status`, `profileId`) |
| GET / PUT | `/api/v1/cards/{id}` | Consulter / modifier la présentation (l'URL ne change jamais) |
| PUT / DELETE | `/api/v1/cards/{id}/alias` | Définir / retirer l'alias `/c/{alias}` |
| GET | `/api/v1/cards/alias-availability?alias=` | Disponibilité d'un alias |
| POST | `/api/v1/cards/{id}/publish` · `/suspend` · `/reactivate` · `/archive` | Cycle de vie ([ADR 0005](docs/adr/0005-digital-cards.md)) |
| POST | `/api/v1/cards/{id}/duplicate` · `/make-primary` | Dupliquer / carte principale |

### QR Codes et statistiques (`Authorization: Bearer <accessToken>`)

| Méthode | Endpoint | Description |
|---|---|---|
| GET / PUT | `/api/v1/cards/{id}/qr-code` | Contenu encodé et rendu / régénérer le rendu (couleurs, correction, marge) |
| GET | `/api/v1/cards/{id}/qr-code.png?size=` · `.svg` | Télécharger (PNG 256–2048 px, SVG vectoriel) |
| GET | `/api/v1/cards/{id}/scan-stats?from=&to=` | Scans par jour et par source (robots et doublons exclus) |
| GET | `/api/v1/cards/{id}/analytics?from=&to=&granularity=DAY\|MONTH` | Scans, vues, clics, vCard, partages, taux de clic, pays ([ADR 0011](docs/adr/0011-analytics.md)) |
| GET | `/api/v1/organizations/{id}/analytics?from=&to=` | Totaux, classement par carte et par collaborateur (`ANALYTICS_READ`) |

### Design Studio (`Authorization: Bearer <accessToken>`)

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/api/v1/design/templates[/{key}]` | Catalogue des modèles publiés (aperçu, accès selon l'offre) |
| POST | `/api/v1/design/preview` | Design résultant d'un modèle et de personnalisations, sans enregistrer |
| GET / PUT / DELETE | `/api/v1/cards/{id}/design` | Design de la carte / choisir et personnaliser / revenir au modèle par défaut |
| GET / POST | `/api/v1/platform/design/templates` | Administration du catalogue (SUPER_ADMIN) |
| GET / PUT | `/api/v1/platform/design/templates/{key}` | Consulter / modifier les informations |
| POST | `/api/v1/platform/design/templates/{key}/versions` · `/publish` · `/retire` | Nouvelle version immuable, publication, retrait ([ADR 0008](docs/adr/0008-design-studio.md)) |

### Contacts et prospects (`Authorization: Bearer <accessToken>`) — [ADR 0010](docs/adr/0010-contacts-and-leads.md)

| Méthode | Endpoint | Description |
|---|---|---|
| POST / GET | `/api/v1/contacts[?organizationId=&q=&tag=&category=&status=]` | Enregistrer / rechercher (personnels, ou d'entreprise) |
| GET / PUT / DELETE | `/api/v1/contacts/{id}` | Détail (notes, interactions, mes rappels) / modifier / **effacer définitivement** |
| POST / DELETE | `/api/v1/contacts/{id}/notes[/{noteId}]` | Notes |
| POST | `/api/v1/contacts/{id}/interactions` · `/reminders` | Historique des échanges · rappels |
| GET · PATCH | `/api/v1/contacts/reminders/due` · `/reminders/{id}` | Mes rappels à traiter · fait / à refaire |
| GET | `/api/v1/contacts/tags` · `/export.csv` · `/export.vcf` | Tags · export (CSV protégé contre l'injection de formules, vCard) |

### Abonnements (`Authorization: Bearer <accessToken>`) — [ADR 0012](docs/adr/0012-subscriptions.md)

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/api/v1/subscriptions/me` | Mon offre : statut, échéance, limites, consommation, commande en attente |
| POST | `/api/v1/subscriptions/me/checkout` | Commander une offre personnelle (souscription, renouvellement, changement), moyen de règlement au choix : référence et consignes |
| POST | `/api/v1/subscriptions/me/trial` | Essai gratuit (14 jours, une fois, avant tout abonnement) |
| GET · POST | `/api/v1/subscriptions/me/payments` · `/payments/{id}/cancel` | Mes commandes et paiements · annuler la commande en attente |
| POST | `/api/v1/subscriptions/me/cancel` · `/resume` | Résilier à l'échéance · annuler la résiliation |
| GET · POST | `/api/v1/organizations/{id}/subscription[/checkout\|/trial\|/payments\|/cancel\|/resume]` | Idem pour l'organisation (`BILLING_MANAGE`, propriétaires) ; offre par siège |
| GET / PUT | `/api/v1/platform/plans[/{code}]` | Offres : libellés, limites, tarifs, disponibilité (SUPER_ADMIN) |
| GET · POST | `/api/v1/platform/payments[?status=&reference=]` · `/{id}/confirm` · `/{id}/cancel` | Paiements : confirmer un règlement reçu (active l'offre), annuler (SUPER_ADMIN) |
| POST | `/api/v1/platform/organizations/{id}/quotes` | Contrat ENTERPRISE sur devis : prix et limites négociés (SUPER_ADMIN) |
| GET | `/api/v1/invoices[?organizationId=]` · `/{id}` · `/{id}/pdf` | Factures personnelles ou de l'organisation (`BILLING_MANAGE`), détail, PDF ([ADR 0013](docs/adr/0013-invoicing.md)) |
| GET | `/api/v1/platform/invoices[?number=]` | Toutes les factures (SUPER_ADMIN) |

### Cartes physiques (`Authorization: Bearer <accessToken>`) — [ADR 0014](docs/adr/0014-physical-card-orders.md)

| Méthode | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/card-orders` | Commander des cartes (réglées d'avance) : supports, quantités, carte numérique liée et mentions imprimées par ligne, livraison (zone) ou retrait ; réserve le stock, renvoie référence et consignes |
| GET | `/api/v1/card-orders[?organizationId=]` · `/{id}` | Mes commandes ou celles de l'organisation (`BILLING_MANAGE`) · détail et suivi (lignes, statuts, facture, exemplaires) |
| POST | `/api/v1/card-orders/{id}/cancel` | Annuler une commande non réglée (stock rendu) |
| GET · POST | `/api/v1/card-orders/included-cards` · `/{grantId}` | Cartes NFC offertes par une offre payée (Basic, Pro, Elite) · les commander gratuitement (un exemplaire, livraison offerte, réglée aussitôt) |
| GET | `/api/v1/physical-cards[?organizationId=]` | Mes cartes physiques : numéro de série, carte numérique liée, URL portée, statut |
| GET / POST / PUT | `/api/v1/platform/card-products[/{code}]` | Supports : matière, technologie, prix, disponibilité, stock (SUPER_ADMIN) |
| GET · POST | `/api/v1/platform/card-products/{code}/stock-movements` | Historique du stock · réapprovisionnement ou ajustement (SUPER_ADMIN) |
| GET / POST / PUT | `/api/v1/platform/delivery-zones[/{code}]` | Zones de livraison et forfaits (SUPER_ADMIN) |
| GET | `/api/v1/platform/card-orders[?status=&reference=]` · `/{id}` | Commandes (SUPER_ADMIN) |
| POST | `/api/v1/platform/card-orders/{id}/confirm-payment` · `/cancel` · `/status` | Confirmer un règlement (facture et exemplaires), annuler avant paiement, faire progresser (fabrication, expédition, retrait, remise) |

### NFC (`Authorization: Bearer <accessToken>`) — [ADR 0015](docs/adr/0015-nfc.md)

| Méthode | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/nfc/sessions` | Session d'association (`ASSOCIATE` puce autonome ou de carte physique, `REASSOCIATE`, `REPLACE`) : URL et message NDEF à écrire, jeton à usage unique (10 min) |
| POST | `/api/v1/nfc/sessions/{id}/confirm` | Confirmer l'écriture : jeton, UID lu, modèle de puce |
| GET | `/api/v1/nfc/chips[?organizationId=&digitalCardId=]` · `/{id}` | Mes puces ou celles de l'organisation (`ORGANIZATION_CARDS_MANAGE`) · détail et historique |
| POST | `/api/v1/nfc/chips/{id}/deactivate` | Désactiver une puce perdue, volée ou endommagée |
| POST · GET | `/api/v1/platform/nfc/chips` · `?uid=` | Atelier : associer ou remplacer la puce d'une carte physique · rechercher par UID (SUPER_ADMIN) |

### Notifications (administration) — [ADR 0016](docs/adr/0016-notifications.md)

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/api/v1/platform/notifications[?status=&category=&recipient=]` | Journal des notifications (SUPER_ADMIN) |
| GET · POST | `/api/v1/platform/notifications/{id}` · `/{id}/retry` | Détail (contenu s'il n'est pas effacé, tentatives) · relancer une notification abandonnée |

### Administration globale et audit (SUPER_ADMIN) — [ADR 0017](docs/adr/0017-administration-audit.md)

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/api/v1/platform/users[?query=&status=&platformRole=]` · `/{id}` | Comptes : recherche, détail (organisations) |
| POST · PUT | `/api/v1/platform/users/{id}/suspend` · `/reactivate` · `/deactivate` · `/platform-role` | Suspendre (sessions révoquées), réactiver, désactiver, rôle plateforme (jamais son propre compte) |
| GET · POST | `/api/v1/platform/organizations[?query=&status=]` · `/{id}` · `/{id}/suspend` · `/{id}/reactivate` | Organisations : recherche, détail, suspension, réactivation |
| GET · POST | `/api/v1/platform/cards[?query=&status=&ownerUserId=&organizationId=]` · `/{id}/suspend` · `/{id}/reactivate` | Cartes : recherche, suspension pour abus, levée |
| GET | `/api/v1/platform/subscriptions[?planCode=&status=]` | Abonnements par offre et statut |
| POST | `/api/v1/platform/payments/{id}/refund` · `/api/v1/platform/card-orders/{id}/refund` | Rembourser (avoir `AV-…`) un paiement d'abonnement ou une commande de cartes non fabriquée |
| GET | `/api/v1/platform/statistics` | Indicateurs globaux (comptes, organisations, cartes, abonnements, chiffre d'affaires 12 mois, commandes, NFC, scans) |
| GET | `/api/v1/platform/audit-events[?actorId=&action=&targetType=&targetId=&organizationId=&from=&to=]` · `/verification` | Journal d'audit · vérification de la chaîne d'empreintes |

### Accès public (sans authentification)

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/api/v1/public/plans[?scope=PERSONAL\|ORGANIZATION]` | Offres disponibles et tarifs (XOF) |
| GET | `/api/v1/public/card-products` · `/api/v1/public/delivery-zones` | Supports de cartes physiques proposés (prix, en stock) · zones de livraison et forfaits |
| POST | `/api/v1/public/payments/{provider}/notifications` | Notification signée d'un prestataire de paiement (idempotente) : abonnements (`KC-…`) et commandes de cartes (`CMD-…`) |
| GET | `/p/{publicId}?src=qr\|nfc` | URL permanente : enregistre le scan puis redirige vers la page publique |
| GET | `/c/{alias}` | Alias : idem (compté comme lien) |
| GET | `/api/v1/public/cards/{publicId}` | Page publique : profil (champs publics uniquement), actions (appel, WhatsApp, email, vCard, partage) et design effectif ; 404 identique si indisponible ([ADR 0007](docs/adr/0007-public-page-and-vcard.md)) |
| GET | `/api/v1/public/cards/alias/{alias}` | Idem, par alias |
| POST | `/api/v1/public/cards/{publicId}/events` | Action du visiteur : `PHONE_CLICK`, `WHATSAPP_CLICK`, `EMAIL_CLICK`, `WEBSITE_CLICK`, `SHARE` |
| POST | `/api/v1/public/cards/{publicId}/contact-requests` | Laisser ses coordonnées (consentement obligatoire, 5 envois/heure/IP) |
| GET | `/api/v1/public/cards/{publicId}/vcard` | Fiche contact `.vcf` (vCard 3.0, photo intégrée si JPEG/PNG ≤ 1 Mo) |

### Organisations et membres (`Authorization: Bearer <accessToken>`)

| Méthode | Endpoint | Permission |
|---|---|---|
| POST | `/api/v1/organizations` | compte actif (le créateur devient owner) |
| GET | `/api/v1/organizations` | compte actif (mes organisations) |
| GET | `/api/v1/organizations/{id}` | `ORGANIZATION_READ` |
| PUT | `/api/v1/organizations/{id}` | `ORGANIZATION_UPDATE` |
| GET | `/api/v1/organizations/{id}/members` | `MEMBER_READ` |
| PATCH / DELETE | `/api/v1/organizations/{id}/members/{membershipId}` | `MEMBER_MANAGE` (+ `MEMBER_MANAGE_OWNERS` pour un owner) |
| POST | `/api/v1/organizations/{id}/members/me/leave` | membre (sauf dernier owner) |
| PUT | `/api/v1/organizations/{id}/members/{membershipId}/units` | `TEAM_MANAGE` |
| GET / POST / PUT / DELETE | `/api/v1/organizations/{id}/units[/{unitId}]` | lecture `MEMBER_READ`, gestion `TEAM_MANAGE` |
| POST / GET | `/api/v1/organizations/{id}/invitations` | `INVITATION_MANAGE` (+ `MEMBER_MANAGE_OWNERS` pour inviter un owner) |
| POST | `/api/v1/organizations/{id}/invitations/{invitationId}/resend` · `/revoke` | `INVITATION_MANAGE` |
| GET · POST | `/api/v1/invitations` · `/resolve` · `/{id}/accept` · `/{id}/decline` | destinataire (compte vérifié) |
| PUT / DELETE | `/api/v1/organizations/{id}/logo` | `BRANDING_MANAGE` |
| GET / PUT / DELETE | `/api/v1/organizations/{id}/design` | lecture membre, modification `BRANDING_MANAGE` |
| POST | `/api/v1/organizations/{id}/profiles` | `ORGANIZATION_CARDS_MANAGE` (profil d'entreprise) |
| POST / GET | `/api/v1/organizations/{id}/cards` | `ORGANIZATION_CARDS_MANAGE` (cartes d'entreprise) |
| PUT / DELETE | `/api/v1/organizations/{id}/cards/{cardId}/holder` | `ORGANIZATION_CARDS_MANAGE` (attribution) |
| GET | `/api/v1/cards/assigned` | cartes d'entreprise attribuées à l'utilisateur |

Toutes les erreurs suivent RFC 9457 (Problem Details) avec une propriété `code` stable.
Multi-tenant et autorisations : voir [ADR 0002](docs/adr/0002-multi-tenancy-and-authorization.md).


## Contribuer

Voir [CONTRIBUTING.md](CONTRIBUTING.md).
