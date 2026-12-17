#!/bin/sh
# Restauration d'une sauvegarde dans une base PostgreSQL (par défaut PGDATABASE).
# Usage : restore.sh <fichier.dump> [base_cible]
# La base cible doit exister et être vide (ou recréée) ; l'application doit être arrêtée pendant la restauration.
set -eu

file="${1:?Usage: restore.sh <fichier.dump> [base_cible]}"
target="${2:-$PGDATABASE}"

if [ -f "$file.sha256" ]; then
    sha256sum -c "$file.sha256"
fi
pg_restore --exit-on-error --no-owner --single-transaction --dbname="$target" "$file"
echo "restore: $file -> $target ($(psql -d "$target" -tAc 'select count(*) from flyway_schema_history') migrations)"
