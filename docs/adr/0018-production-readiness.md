# ADR 0018 — Préparation à la production

- **Statut :** accepté
- **Date :** 2026-12-17

## Contexte

Dernier lot avant la mise en production : sécuriser l'exposition de l'API, mesurer ses performances,
outiller le déploiement, l'intégration continue et les sauvegardes, pour un lancement sur un seul serveur.

## Décisions

| Sujet | Décision |
|---|---|
| Hébergement | Serveur unique, Docker Compose (`docker-compose.prod.yml`) : Caddy, API, frontend, PostgreSQL 16, sauvegardes. Fichiers dans un stockage objet S3 managé (OVH Object Storage) : MinIO, sans images publiques maintenues depuis octobre 2025, reste réservé au développement et aux tests, et les URLs pré-signées doivent viser une adresse publique. Caddy obtient et renouvelle les certificats (Let's Encrypt), seul service exposé. |
| Image | Dockerfile multi-étapes : build Maven, image JRE 21 Alpine, couches Spring Boot séparées, utilisateur non root, `HEALTHCHECK` sur la disponibilité, mémoire bornée (75 % du conteneur). |
| Supervision | Actuator sur un port interne (8081) : sondes liveness/readiness, métriques Prometheus ; journaux JSON ECS. |
| Proxy | `server.forward-headers-strategy: native` : schéma et IP du client repris des en-têtes de Caddy (proxys internes seulement) ; HSTS émis sur HTTPS. |
| CORS | Origines du frontend (`ELYSCARD_CORS_ALLOWED_ORIGINS`) ; authentification par en-tête, sans cookie ni identifiants CORS. |
| En-têtes | CSP stricte hors documentation, anti-cadre, `nosniff`, sans référent, `Permissions-Policy`. |
| Limitation de débit | Bucket4j en mémoire (Caffeine, 200 000 clients au plus) : 20/min par IP sur l'authentification, 300/min par IP en anonyme, 600/min par utilisateur authentifié ; 429 RFC 9457 et `Retry-After`. Notifications de paiement et supervision exclues. Partage par Redis si plusieurs instances. |
| Base de données | Toute clé étrangère indexée (V17, contrôlée par `DatabaseIndexesIT`), chargement par lots des collections (`default_batch_fetch_size`) et écritures groupées. |
| Intégration continue | GitHub Actions : suite complète et build de l'image à chaque push et pull request ; étiquette `vX.Y.Z` → image publiée sur GHCR. Déploiement manuel documenté. Dependabot. |
| Sauvegardes | `pg_dump` quotidien vérifié et empreinte SHA-256, 7 jours sur le serveur, copie S3 hors site 30 jours ; script de restauration ; procédure testée. |
| Tests de charge | k6 (`load-tests/`) sur l'image de production : seuils p95 et taux d'erreur. |

## Conséquences

- Une seule instance : simple et économique au lancement ; la montée en charge horizontale demande une base
  et un stockage managés et une limitation de débit partagée.
- Les fichiers de déploiement sont versionnés avec le code : on déploie les fichiers de l'étiquette.
- Voir [le guide de déploiement](../deployment.md) et [l'audit de sécurité](../security-audit.md).
