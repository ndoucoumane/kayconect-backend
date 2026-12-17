# Sauvegardes PostgreSQL : pg_dump (même version majeure que la base) et client S3 MinIO pour la copie
# hors site.
FROM quay.io/minio/minio:RELEASE.2025-09-07T16-13-09Z AS mc

FROM postgres:16-alpine
COPY --from=mc /usr/bin/mc /usr/local/bin/mc
COPY backup.sh restore.sh entrypoint.sh /usr/local/bin/
RUN chmod +x /usr/local/bin/backup.sh /usr/local/bin/restore.sh /usr/local/bin/entrypoint.sh
# Tâche quotidienne (UTC) ; « docker compose exec backup backup.sh » pour une sauvegarde immédiate.
ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]
