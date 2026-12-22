#!/usr/bin/env sh
set -eu

# Generates deterministic SHA-256 checksums for built release artifacts into
# release-artifacts/SHA256SUMS. Skips missing build directories cleanly when
# invoked on a partial build.

OUT_DIR="${1:-release-artifacts}"
mkdir -p "${OUT_DIR}"
SUM_FILE="${OUT_DIR}/SHA256SUMS"
: > "${SUM_FILE}"

record_files() {
  for target in "$@"; do
    if [ -f "${target}" ]; then
      sha256sum "${target}" >> "${SUM_FILE}"
    fi
  done
}

record_files \
  backend/target/dbbridge-api-*.jar \
  engine/target/dbbridge-engine-*.jar \
  cli/target/*.jar \
  docker-compose.yml \
  docker-compose.prod.yml \
  scripts/backup_restore_postgres.sh

if [ -d desktop/dist ] && [ -f desktop/scripts/generate-release-manifest.js ]; then
  node desktop/scripts/generate-release-manifest.js desktop/dist desktop/package.json \
    > "${OUT_DIR}/desktop-release-manifest.json"
fi

sort -k2 "${SUM_FILE}" -o "${SUM_FILE}"
echo "Wrote ${SUM_FILE} ($(wc -l < "${SUM_FILE}") entries)"
