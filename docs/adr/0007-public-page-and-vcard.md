# ADR 0007 — Page publique et vCard

- **Statut :** accepté
- **Date :** 2026-12-16

## Contexte

La page publique et la vCard sont accessibles sans authentification, à toute personne qui scanne
une carte. Elles ne doivent exposer que ce que le propriétaire a explicitement rendu public.

## Décisions

| Sujet | Décision |
|---|---|
| Filtrage | Effectué **dans le module Profiles** (`PublicProfileAssembler`), seul point de sortie des données de profil vers le public. Le module `publicpage` ne reçoit que la vue `PublicProfile`, déjà filtrée : coordonnée privée = `null`, liens/réseaux/documents privés absents, aucun identifiant interne. |
| Contenu | Accroche de la carte, identité professionnelle, coordonnées publiques, adresse postale seulement si publique (ville et pays toujours), photo et documents publics par URL pré-signée (1 h), réseaux sociaux, liens et portfolio. |
| Actions | Liens prêts à l'emploi : `tel:`, `https://wa.me/`, `mailto:`, site, vCard, URL de partage (URL permanente, sans `?src`). |
| vCard | Version 3.0 (meilleure compatibilité iOS/Android), générée par ez-vcard (échappement garanti : un retour à la ligne injecté ne crée pas de propriété). Réseaux sociaux en `X-SOCIALPROFILE`. Photo intégrée si JPEG/PNG ≤ 1 Mo (le WebP est mal supporté par les carnets d'adresses). |
| Indisponibilité | Même 404 pour la page et la vCard (carte inconnue, brouillon, suspendue, archivée, profil désactivé). |
| Cache | `Cache-Control: no-store` : une suspension doit être immédiate et les URLs de médias sont temporaires. |
| Branding d'entreprise | Reporté au lot 8 ; la page utilise le champ « entreprise » du profil. |
| Clés de stockage | `media/{type}/{uuid}` : aucune donnée interne dans les URLs pré-signées exposées publiquement. |

## Conséquences

- Tout nouveau champ de profil est privé pour le public tant qu'il n'est pas ajouté explicitement
  à `PublicProfileAssembler` (sécurité par défaut).
- Le suivi des consultations et clics (téléphone, WhatsApp, vCard...) relève du lot 10 (Analytics).
