# ADR 0008 — Design Studio : modèles versionnés et personnalisation

- **Statut :** accepté (accès aux modèles premium fixé par l'offre : ADR 0012)
- **Date :** 2026-12-16

## Contexte

Les cartes doivent pouvoir être personnalisées (couleurs, typographies, arrière-plan, boutons, ordre
des informations) à partir d'un catalogue de modèles gratuits et premium, sans coder les modèles
dans les entités métier, et sans qu'une évolution du catalogue n'altère les cartes déjà diffusées.

## Décisions

| Sujet | Décision |
|---|---|
| Représentation | Un design est un document de configuration (`DesignConfig`, schéma v1) stocké en JSONB : thème, 6 couleurs, typographies, arrière-plan, boutons, mise en page, ordre et visibilité des 6 sections. Toutes les valeurs sont des énumérations ou des couleurs `#RRGGBB` : aucune valeur libre (CSS, URL, script). |
| Validation | `DesignValidator` : structure complète, couleurs, cohérence de l'arrière-plan, chaque section exactement une fois, lisibilité (texte/fond et texte/surface ≥ 4,5:1, aux deux extrémités d'un dégradé ; texte secondaire/surface ≥ 3:1). Appliquée à chaque version de modèle et à chaque design de carte. |
| Versionnage | Un modèle = métadonnées + versions immuables numérotées. Les nouvelles cartes reçoivent la dernière version ; une carte **épingle** sa version : publier une nouvelle version ou retirer le modèle ne change jamais son apparence. Passage à la dernière version sur demande explicite (`upgradeToLatest`). |
| Personnalisation | `DesignOverrides` partiels : couleurs et typographie fusionnées champ par champ, arrière-plan, boutons et sections remplacés en bloc. Design effectif = version épinglée + personnalisations, revalidé. |
| Cycle de vie | `DRAFT` (hors catalogue) → `PUBLISHED` → `RETIRED` (hors catalogue, plus sélectionnable ; conservé par ses cartes). Le modèle par défaut (`kayconnect-classic`) ne peut pas être retiré. |
| Administration | Endpoints `/api/v1/platform/design/templates` réservés au contexte PLATFORM (SUPER_ADMIN). Modèles initiaux créés par migration. |
| Premium | Port `TemplateAccessPolicy` ; implémentation par configuration (`KAYCONNECT_DESIGN_PREMIUM_OPEN`, ouvert par défaut) jusqu'aux abonnements (lot 11). |
| Page publique | Expose le design effectif (`design.templateKey`, `templateVersion`, `config`) ; modèle par défaut si aucun design choisi. Les types de `design.config` sont l'interface nommée du module. |

## Conséquences

- Faire évoluer le schéma (nouvelle propriété) impose une `schema_version` supérieure et une
  migration des documents existants.
- Images d'arrière-plan et polices personnalisées : hors périmètre du lot 7.
