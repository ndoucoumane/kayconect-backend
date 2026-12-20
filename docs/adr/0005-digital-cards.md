# ADR 0005 — Cartes de visite numériques et URL publique permanente

- **Statut :** accepté (quota de cartes fixé par l'offre : ADR 0012)
- **Date :** 2026-12-16

## Contexte

Une carte est imprimée (QR Code) ou programmée (puce NFC) une fois pour toutes. Son URL doit donc
survivre à toute modification du profil, ne jamais encoder de données personnelles et ne pas
permettre d'énumérer les cartes des autres utilisateurs.

## Décisions

| Sujet | Décision |
|---|---|
| URL permanente | `{KAYCONNECT_PUBLIC_BASE_URL}/p/{publicId}`. `publicId` : 12 caractères base62 (`SecureRandom`, ~71 bits), unique, **jamais modifié**. C'est la seule URL à encoder dans un QR Code (lot 5) ou une puce NFC (lot 13). |
| Alias | Facultatif, lisible (`/c/{alias}`), unique, modifiable, mêmes règles que les slugs (`PublicSlugs` : format, mots réservés). Libéré à l'archivage. |
| Indépendance profil/carte | La carte référence un profil par identifiant ; modifier le profil, son slug ou même changer de profil ne change pas l'URL. |
| Cycle de vie | `DRAFT → ACTIVE ⇄ SUSPENDED`, et `DRAFT/ACTIVE/SUSPENDED → ARCHIVED` (terminal : on duplique pour repartir). Les transitions sont portées par l'entité. |
| Exposition publique | Uniquement si la carte est `ACTIVE` **et** son profil actif. Inconnue, brouillon, suspendue, archivée ou profil désactivé : même réponse 404, rien n'est divulgué. Les routes `GET /api/v1/public/**` sont les seules publiques en lecture. |
| Profil valide | Le profil doit appartenir au propriétaire de la carte ; publication et réactivation exigent un profil actif. |
| Carte principale | Une par utilisateur (index unique partiel). La première carte non archivée le devient automatiquement ; l'archivage retire le statut. |
| Quota | 5 cartes non archivées par défaut, derrière le port `CardQuotaPolicy` (lot 11). |
| Concurrence | Créations, duplications et changement de carte principale sérialisés par un verrou consultatif PostgreSQL par utilisateur. |

## Conséquences

- L'URL publique pointe vers le frontend ; celui-ci appelle `GET /api/v1/public/cards/{publicId}`.
  Le contenu public du profil sera ajouté au lot 6, la redirection et les statistiques de scans au lot 5.
- Le module `profiles` expose désormais `ProfileDirectory` (lecture seule) aux autres modules.
