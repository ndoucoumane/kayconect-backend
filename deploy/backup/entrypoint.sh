#!/bin/sh
# Planifie la sauvegarde quotidienne. crond ne transmet pas l'environnement du conteneur à ses tâches :
# il est enregistré dans un fichier lisible par root seul et chargé par la tâche. Le même fichier définit
# le distant rclone « offsite » (copie hors site), aussi utilisable à la main pour une restauration.
set -eu
umask 077
export -p | grep -E "export (PG|ELYSCARD_BACKUP_)" > /etc/backup.env
cat >> /etc/backup.env <<'ENV'
export RCLONE_CONFIG=/dev/null RCLONE_CONFIG_OFFSITE_TYPE=s3 RCLONE_CONFIG_OFFSITE_PROVIDER=Other RCLONE_CONFIG_OFFSITE_NO_CHECK_BUCKET=true
export RCLONE_CONFIG_OFFSITE_ENDPOINT="${ELYSCARD_BACKUP_S3_ENDPOINT:-}"
export RCLONE_CONFIG_OFFSITE_REGION="${ELYSCARD_BACKUP_S3_REGION:-}"
export RCLONE_CONFIG_OFFSITE_ACCESS_KEY_ID="${ELYSCARD_BACKUP_S3_ACCESS_KEY:-}"
export RCLONE_CONFIG_OFFSITE_SECRET_ACCESS_KEY="${ELYSCARD_BACKUP_S3_SECRET_KEY:-}"
ENV
echo "${ELYSCARD_BACKUP_CRON:-30 2 * * *} . /etc/backup.env && /usr/local/bin/backup.sh >> /proc/1/fd/1 2>&1" \
    > /etc/crontabs/root
exec crond -f -l 8
