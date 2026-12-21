#!/usr/bin/env bash
set -euo pipefail

TARGET_DIR="${1:-cli/target}"
OUT_FILE="${TARGET_DIR}/SHA256SUMS"

if [[ ! -d "${TARGET_DIR}" ]]; then
  echo "error: target directory not found: ${TARGET_DIR}" >&2
  exit 1
fi

shopt -s nullglob
JARS=("${TARGET_DIR}"/*.jar)
if [[ ${#JARS[@]} -eq 0 ]]; then
  echo "error: no JAR artifacts found in ${TARGET_DIR}" >&2
  exit 1
fi

sha256sum "${JARS[@]}" > "${OUT_FILE}"
echo "Wrote ${OUT_FILE}"
cat "${OUT_FILE}"
