# Sauvegardes PostgreSQL : pg_dump (même version majeure que la base) et rclone pour la copie hors site
# (S3). Le client mc de MinIO n'est plus utilisé : MinIO ne publie plus d'images Docker publiques.
FROM postgres:16-alpine
RUN apk add --no-cache rclone
COPY backup.sh restore.sh entrypoint.sh /usr/local/bin/
RUN chmod +x /usr/local/bin/backup.sh /usr/local/bin/restore.sh /usr/local/bin/entrypoint.sh
# Tâche quotidienne (UTC) ; « docker compose exec backup sh -c '. /etc/backup.env && backup.sh' » pour une sauvegarde immédiate.
ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]
