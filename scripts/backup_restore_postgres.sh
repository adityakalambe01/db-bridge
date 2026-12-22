#!/usr/bin/env sh
set -eu

# Backup, verify, or restore the DB Bridge metadata PostgreSQL database.
# Usage:
#   ./scripts/backup_restore_postgres.sh backup [output-file]
#   ./scripts/backup_restore_postgres.sh verify <dump-file>
#   ./scripts/backup_restore_postgres.sh restore <dump-file>

ACTION="${1:-}"
DUMP_FILE="${2:-dbbridge-metadata.dump}"
DB_USER="${POSTGRES_USER:-dbbridge}"
DB_NAME="${POSTGRES_DB:-dbbridge}"

case "${ACTION}" in
  backup)
    TMP_FILE="${DUMP_FILE}.tmp.$$"
    trap 'rm -f "${TMP_FILE}"' EXIT
    docker compose exec -T postgres pg_dump -Fc -U "${DB_USER}" "${DB_NAME}" > "${TMP_FILE}"
    test -s "${TMP_FILE}"
    mv "${TMP_FILE}" "${DUMP_FILE}"
    trap - EXIT
    echo "Backup written to ${DUMP_FILE}"
    ;;
  verify)
    test -f "${DUMP_FILE}"
    docker compose exec -T postgres pg_restore --list < "${DUMP_FILE}" >/dev/null
    echo "Verified readable PostgreSQL archive: ${DUMP_FILE}"
    ;;
  restore)
    test -f "${DUMP_FILE}"
    docker compose exec -T postgres pg_restore --clean --if-exists \
      --single-transaction --exit-on-error \
      -U "${DB_USER}" -d "${DB_NAME}" < "${DUMP_FILE}"
    echo "Restored ${DUMP_FILE} into ${DB_NAME}"
    ;;
  *)
    echo "Usage: $0 {backup [file]|verify <file>|restore <file>}" >&2
    exit 1
    ;;
esac
