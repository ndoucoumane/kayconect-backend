#!/bin/sh
# Planifie la sauvegarde quotidienne. crond ne transmet pas l'environnement du conteneur à ses tâches :
# il est enregistré dans un fichier lisible par root seul et chargé par la tâche.
set -eu
umask 077
export -p | grep -E "export (PG|KAYCONNECT_BACKUP_)" > /etc/backup.env
echo "${KAYCONNECT_BACKUP_CRON:-30 2 * * *} . /etc/backup.env && /usr/local/bin/backup.sh >> /proc/1/fd/1 2>&1" \
    > /etc/crontabs/root
exec crond -f -l 8
