# ADR 0004 — Profils professionnels et stockage des médias

- **Statut :** accepté (quota de profils fixé par l'offre : ADR 0012)
- **Date :** 2026-12-16

## Contexte

Chaque utilisateur doit pouvoir gérer une ou plusieurs identités professionnelles (personnelles ou
d'entreprise), avec photo, documents, réseaux sociaux et liens, et décider de ce qui sera public.

## Décisions

| Sujet | Décision |
|---|---|
| Multi-profils | Quota par utilisateur derrière le port `ProfileQuotaPolicy` (3 par défaut, configurable). Le lot 11 branchera les limites de l'offre. Les créations concurrentes sont sérialisées par un verrou consultatif PostgreSQL par utilisateur. |
| Profil d'entreprise | `organization_id` facultatif ; exige d'être membre actif. Les OWNER/ADMIN le consultent via la permission `ORGANIZATION_PROFILES_READ`. |
| Visibilité | Portée par le modèle : `contact_visibility` (JSONB, un réglage par coordonnée, adresse privée par défaut) et `visibility` sur chaque lien, réseau et document. La page publique (lot 6) ne lira que le `PUBLIC`. |
| Slug | Unique globalement (index unique), format URL, mots réservés aux routes de la plateforme, modifiable. Le QR/NFC (lots 4-5, 13) pointera vers l'identifiant opaque de la carte, pas vers le slug. |
| URLs | `http(s)` uniquement (validation applicative + contrainte `CHECK` en base) ; l'URL d'un réseau connu doit appartenir à son domaine. |
| Stockage | Module `storage` : port `ObjectStorage`, adaptateur S3 (AWS SDK v2, client HTTP JDK), MinIO en développement et en test. Objets privés, lus par URL pré-signée (1 h). Clés `media/{photos|documents}/{uuid}` non devinables et sans identifiant interne (elles apparaissent dans les URLs pré-signées publiques, lot 6). L'identifiant de clé d'accès S3 figure par conception dans ces URLs : utiliser en production une clé dédiée, limitée au bucket. |
| Contrôle des fichiers | Type déterminé par la signature binaire (JPEG, PNG, WebP pour la photo, 5 Mo ; PDF pour les documents, 10 Mo, 10 par profil). Le nom et le type déclarés par le client sont ignorés ; le nom est assaini pour `Content-Disposition`. |
| Cohérence fichier/base | Écriture du fichier avant validation de la transaction, suppression compensatoire en cas d'échec ; suppression physique d'un fichier remplacé ou supprimé uniquement après validation. La ligne `profile_media` est conservée (`DELETED`). |

## Conséquences

- Un fichier orphelin peut subsister si le processus s'arrête entre l'écriture et la validation ;
  une purge périodique pourra être ajoutée (lot 16).
- Pas de redimensionnement d'image au lot 3 ; à prévoir avec le Design Studio (lot 7) si nécessaire.
