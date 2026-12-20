# Déploiement de KayConnect Backend

Production sur un serveur Linux unique avec Docker Compose ([ADR 0018](adr/0018-production-readiness.md)) :
Caddy (HTTPS automatique) → API Spring Boot, PostgreSQL 16, MinIO (fichiers), sauvegardes quotidiennes.
Seul Caddy est exposé ; la base, le stockage et la supervision restent sur le réseau interne Docker.

## 1. Prérequis

- Serveur Linux 64 bits (Ubuntu 24.04 LTS conseillé) : 2 vCPU et 4 Go de RAM minimum, 40 Go de disque.
- Docker Engine 27+ et le plugin Docker Compose v2.
- Pare-feu : seuls 22 (SSH par clé), 80 et 443 (TCP et UDP pour HTTP/3) ouverts.
- DNS : `KAYCONNECT_API_DOMAIN` (ex. `api.kayconnect.com`) et `KAYCONNECT_PUBLIC_DOMAIN` (ex. `kayconnect.com`,
  domaine des URLs `/p/...` encodées dans les QR Codes et puces NFC) pointent vers le serveur.
- Un relais SMTP transactionnel, un bucket S3 hors site pour les sauvegardes et une adresse
  d'exploitation (`KAYCONNECT_OPS_EMAIL`).

## 2. Première installation

```bash
git clone https://github.com/ndoucoumane/kayconect-backend.git /opt/kayconnect && cd /opt/kayconnect
git checkout v1.0.0                     # fichiers de déploiement de la version déployée
cp .env.prod.example .env.prod && chmod 600 .env.prod
# Renseigner chaque valeur vide ; secrets : openssl rand -base64 48
docker login ghcr.io                     # si l'image est privée (jeton GitHub « read:packages »)
docker compose -f docker-compose.prod.yml --env-file .env.prod pull
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d
```

Au démarrage : le bucket des fichiers est créé (`minio-init`), Flyway applique les migrations, puis Caddy
obtient les certificats Let's Encrypt dès que l'API est prête. L'application refuse de démarrer si une
variable obligatoire manque (secrets JWT et visiteurs de 32 caractères minimum).

Créer le premier administrateur (compte inscrit et vérifié au préalable) :

```bash
docker compose -f docker-compose.prod.yml --env-file .env.prod exec postgres \
  psql -U kayconnect -c "update users set platform_role = 'SUPER_ADMIN' where email = 'admin@kayconnect.com'"
```

Les administrateurs suivants sont nommés depuis l'API (`PUT /api/v1/platform/users/{id}/platform-role`).

## 3. Vérifications

```bash
curl -fsS https://api.kayconnect.com/api/v1/public/plans > /dev/null && echo API OK
docker compose -f docker-compose.prod.yml --env-file .env.prod ps          # tous « healthy » / « running »
docker compose -f docker-compose.prod.yml --env-file .env.prod exec app \
  wget -qO- http://127.0.0.1:8081/actuator/health/readiness             # {"status":"UP"}
```

## 4. Mise à jour

Chaque étiquette `vX.Y.Z` publie l'image `ghcr.io/ndoucoumane/kayconect-backend:X.Y.Z` après la suite
complète des tests (workflow « Release »).

```bash
cd /opt/kayconnect && git fetch --tags && git checkout vX.Y.Z
docker compose -f docker-compose.prod.yml --env-file .env.prod exec backup backup.sh   # sauvegarde avant migration
sed -i 's/^KAYCONNECT_VERSION=.*/KAYCONNECT_VERSION=X.Y.Z/' .env.prod
docker compose -f docker-compose.prod.yml --env-file .env.prod pull app
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d
```

L'arrêt est gracieux (requêtes en cours terminées). Les migrations Flyway ne s'appliquent qu'en avant.

### Retour arrière

- Version sans migration : remettre l'ancien `KAYCONNECT_VERSION` et relancer `up -d`.
- Version avec migration : arrêter l'application, restaurer la sauvegarde prise avant la mise à jour
  (§ 5), puis relancer l'ancienne version.

## 5. Sauvegardes et restauration

Le service `backup` effectue chaque jour (`KAYCONNECT_BACKUP_CRON`, 02:30 UTC par défaut) un `pg_dump`
compressé, vérifié (`pg_restore --list`) et accompagné de son empreinte SHA-256 ; conservé 7 jours dans le
volume `backups`, copié dans `KAYCONNECT_BACKUP_S3_BUCKET` (préfixe `postgres/`) et conservé 30 jours.

```bash
C="docker compose -f docker-compose.prod.yml --env-file .env.prod"
$C exec backup sh -c '. /etc/backup.env && backup.sh'      # sauvegarde immédiate
$C exec backup ls -l /backups                               # sauvegardes locales
```

Restauration (application arrêtée) :

```bash
$C stop app
$C exec backup sh -c '. /etc/backup.env && psql -d postgres -c "drop database kayconnect" -c "create database kayconnect"'
$C exec backup sh -c '. /etc/backup.env && restore.sh /backups/kayconnect-AAAAMMJJTHHMMSSZ.dump'
$C start app
```

Depuis la copie hors site : `mc cp offsite/<bucket>/postgres/<fichier>.dump* /backups/` dans le conteneur
`backup`, puis restaurer de même. La procédure est testée à chaque version (sauvegarde, restauration dans
une base vierge, comparaison des volumes) et devrait l'être chaque trimestre en production.

Les fichiers (photos, logos, factures PDF) sont dans le volume `minio-data` : le répliquer avec
`mc mirror` vers le stockage hors site, ou utiliser directement un stockage S3 managé
(`KAYCONNECT_STORAGE_ENDPOINT`).

## 6. Supervision

- Santé : `/actuator/health/liveness` et `/actuator/health/readiness` sur le port interne 8081 ;
  Caddy n'envoie du trafic qu'à une instance prête.
- Métriques Prometheus : `http://app:8081/actuator/prometheus` (requêtes HTTP, JVM, pool de connexions,
  base). Port jamais exposé par Caddy : y raccorder un Prometheus du même réseau Docker.
- Journaux : JSON ECS sur la sortie standard (`docker compose logs -f app`), rotation 5 × 20 Mo.
- Fonctionnel : journal des notifications (`/api/v1/platform/notifications?status=ABANDONED`),
  statistiques globales, vérification du journal d'audit (`/api/v1/platform/audit-events/verification`,
  conserver `lastHash` hors du serveur).

## 7. Sécurité d'exploitation

- `.env.prod` : droits 600, jamais commité ; sauvegarder les secrets dans un coffre.
- Rotation du secret JWT : toutes les sessions sont invalidées (reconnexion des utilisateurs).
- Mises à jour : Dependabot propose chaque semaine les mises à jour des dépendances, images et actions ;
  appliquer les mises à jour de sécurité du système (`unattended-upgrades`).
- Documentation API désactivée en production (`KAYCONNECT_API_DOCS_ENABLED=false`).

## 8. Montée en charge

Le test de charge ([load-tests](../load-tests/README.md)) mesure environ 200 requêtes/s avec un p95 de
11 ms sur une instance. Pour plusieurs instances : base managée, stockage S3 managé, et limitation de débit
partagée (Bucket4j sur Redis) au lieu de la limitation en mémoire. Les tâches planifiées (agrégation,
rappels, expirations, reprises de notifications) sont déjà protégées par des verrous PostgreSQL.
