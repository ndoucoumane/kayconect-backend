# ADR 0006 — QR Codes, URL publique et statistiques de scans

- **Statut :** accepté (enregistrement et statistiques des scans repris par l'ADR 0011)
- **Date :** 2026-12-16

## Contexte

Le QR Code est imprimé une fois pour toutes : il ne doit contenir aucune coordonnée, rester valable
quand le profil change, et pointer vers la même URL que la future puce NFC. Il faut pourtant savoir
combien de fois une carte est scannée, sans collecter de données personnelles inutiles.

## Décisions

| Sujet | Décision |
|---|---|
| Contenu du QR | `{KAYCONNECT_PUBLIC_BASE_URL}/p/{publicId}?src=qr`. Même URL permanente que le NFC (`?src=nfc`, lot 13) et le partage (sans paramètre) ; `src` n'est qu'un indicateur de source. |
| Génération | ZXing (cœur uniquement). PNG 256–2048 px aux modules entiers, SVG vectoriel produit directement depuis la matrice. Générés à la demande, jamais stockés. |
| Régénération contrôlée | Seul le rendu change (correction d'erreur L/M/Q/H, marge 1–10, couleurs) ; `render_version` est incrémentée. L'URL encodée n'est pas modifiable. Couleurs : modules plus foncés que le fond, contraste WCAG ≥ 4,5:1. |
| Carte archivée | Plus de téléchargement ni de régénération (422). |
| Redirection | `GET /p/{publicId}` et `GET /c/{alias}` (publics) enregistrent l'accès puis redirigent (302, `no-store`, `noindex`) vers `{KAYCONNECT_FRONTEND_BASE_URL}/cards/{publicId}`. Carte indisponible : `/cards/unavailable`, rien n'est enregistré. Un échec d'enregistrement n'empêche jamais la redirection. |
| Données de scan | Date, source, type d'appareil (déduit du user-agent, non conservé), empreinte `HMAC-SHA256(secret, jour + IP)` (IP non conservée, non corrélable d'un jour à l'autre). |
| Qualité des statistiques | Robots (dont aperçus de liens WhatsApp, Facebook, Slack...) et accès répétés d'un même visiteur dans les 30 minutes sont enregistrés mais exclus des compteurs. |
| Statistiques | Par jour UTC et par source ; visiteurs uniques journaliers ; 30 jours par défaut, 366 jours maximum ; disponibles aussi pour une carte archivée. |

## Déploiement

Le reverse proxy doit router `https://kayconnect.com/p/*` et `/c/*` vers le backend, le reste vers
le frontend. `KAYCONNECT_VISITOR_HASH_SECRET` (≥ 32 caractères) est obligatoire en production.

## Conséquences

- Les statistiques détaillées (consultations, clics, géographie) et la rétention des scans seront
  traitées par le module Analytics (lot 10).
- L'adresse IP réelle derrière un proxy nécessitera `server.forward-headers-strategy` (lot 16).
