#!/usr/bin/env sh
set -eu

# Exercises scripts/backup_restore_postgres.sh branches (backup, verify,
# restore, and error handling) using a temporary fake docker binary so the
# script contract is verified even without a live Docker daemon.

TMP_DIR="$(mktemp -d)"
trap 'rm -rf "${TMP_DIR}"' EXIT

FAKE_BIN="${TMP_DIR}/bin"
mkdir -p "${FAKE_BIN}"
cat > "${FAKE_BIN}/docker" <<'EOF'
#!/usr/bin/env sh
set -eu
if [ "$1" = "compose" ] && [ "$2" = "exec" ] && [ "$3" = "-T" ] && [ "$4" = "postgres" ]; then
  shift 4
  cmd="$1"
  case "${cmd}" in
    pg_dump)
      printf 'PGDMP-TEST-ARCHIVE\n'
      ;;
    pg_restore)
      case "$*" in
        *--list*)
          cat >/dev/null
          ;;
        *--single-transaction*--exit-on-error*)
          cat >/dev/null
          ;;
        *)
          echo "missing transactional flags on pg_restore: $*" >&2
          exit 1
          ;;
      esac
      ;;
    *)
      echo "unexpected postgres command: ${cmd}" >&2
      exit 1
      ;;
  esac
  exit 0
fi
echo "unexpected docker args: $*" >&2
exit 1
EOF
chmod +x "${FAKE_BIN}/docker"

DUMP="${TMP_DIR}/metadata.dump"
PATH="${FAKE_BIN}:${PATH}" sh scripts/backup_restore_postgres.sh backup "${DUMP}"
test -s "${DUMP}"
PATH="${FAKE_BIN}:${PATH}" sh scripts/backup_restore_postgres.sh verify "${DUMP}"
PATH="${FAKE_BIN}:${PATH}" sh scripts/backup_restore_postgres.sh restore "${DUMP}"

if PATH="${FAKE_BIN}:${PATH}" sh scripts/backup_restore_postgres.sh verify "${TMP_DIR}/missing.dump" 2>/dev/null; then
  echo "FAIL: expected verify to fail on missing dump" >&2
  exit 1
fi
if PATH="${FAKE_BIN}:${PATH}" sh scripts/backup_restore_postgres.sh invalid "${DUMP}" 2>/dev/null; then
  echo "FAIL: expected invalid action to fail" >&2
  exit 1
fi

echo "PASS: backup_restore_postgres.sh contract verified"
