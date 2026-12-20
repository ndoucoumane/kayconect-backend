#!/bin/sh
# Sauvegarde PostgreSQL : dump compressé (format custom), conservé localement KAYCONNECT_BACKUP_LOCAL_DAYS
# jours, puis copié dans un bucket S3 hors site (conservation : règle de cycle de vie du bucket ou
# KAYCONNECT_BACKUP_REMOTE_DAYS jours). Le dump est vérifié (pg_restore --list) avant d'être conservé.
set -eu

: "${PGHOST:?}" "${PGDATABASE:?}" "${PGUSER:?}" "${PGPASSWORD:?}"
BACKUP_DIR="${KAYCONNECT_BACKUP_DIR:-/backups}"
LOCAL_DAYS="${KAYCONNECT_BACKUP_LOCAL_DAYS:-7}"
REMOTE_DAYS="${KAYCONNECT_BACKUP_REMOTE_DAYS:-30}"

mkdir -p "$BACKUP_DIR"
stamp="$(date -u +%Y%m%dT%H%M%SZ)"
file="$BACKUP_DIR/kayconnect-$stamp.dump"

pg_dump --format=custom --compress=9 --no-owner --file="$file.partial"
pg_restore --list "$file.partial" > /dev/null
mv "$file.partial" "$file"
sha256sum "$file" > "$file.sha256"
echo "backup: $file ($(du -h "$file" | cut -f1))"

find "$BACKUP_DIR" -name 'kayconnect-*.dump*' -mtime +"$LOCAL_DAYS" -delete

if [ -n "${KAYCONNECT_BACKUP_S3_ENDPOINT:-}" ]; then
    mc alias set offsite "$KAYCONNECT_BACKUP_S3_ENDPOINT" "$KAYCONNECT_BACKUP_S3_ACCESS_KEY" \
        "$KAYCONNECT_BACKUP_S3_SECRET_KEY" > /dev/null
    mc cp --quiet "$file" "$file.sha256" "offsite/$KAYCONNECT_BACKUP_S3_BUCKET/postgres/"
    mc rm --quiet --recursive --force --older-than "${REMOTE_DAYS}d" "offsite/$KAYCONNECT_BACKUP_S3_BUCKET/postgres/" || true
    echo "backup: copied offsite to $KAYCONNECT_BACKUP_S3_BUCKET/postgres/"
fi
