#!/usr/bin/env sh
set -eu

BACKUP_DIR="${BACKUP_DIR:-/var/backups/tanksight}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-7}"
CONTAINER_NAME="${POSTGRES_CONTAINER:-tanksight-postgres-1}"
PG_USER="${POSTGRES_SUPERUSER:-tanksight_admin}"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"

mkdir -p "${BACKUP_DIR}"
chmod 700 "${BACKUP_DIR}"

for db in identity_db network_db telemetry_db alerting_db complaints_db; do
  OUT_FILE="${BACKUP_DIR}/${db}_${STAMP}.dump"
  docker exec "${CONTAINER_NAME}" pg_dump -U "${PG_USER}" -d "${db}" -Fc > "${OUT_FILE}"
  chmod 600 "${OUT_FILE}"
done

find "${BACKUP_DIR}" -type f -name '*.dump' -mtime +"${RETENTION_DAYS}" -delete
printf 'Backup completed at %s in %s\n' "${STAMP}" "${BACKUP_DIR}"
