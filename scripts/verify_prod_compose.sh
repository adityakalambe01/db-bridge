#!/usr/bin/env sh
set -eu

# Verifies static production hardening invariants for docker-compose.prod.yml
# and Dockerfiles without requiring running containers.

require_match() {
  file="$1"
  pattern="$2"
  label="$3"
  if ! grep -qE "${pattern}" "${file}"; then
    echo "FAIL: ${label} (missing pattern '${pattern}' in ${file})" >&2
    exit 1
  fi
}

require_match "docker-compose.prod.yml" "POSTGRES_PASSWORD:\\?Set" "Required POSTGRES_PASSWORD"
require_match "docker-compose.prod.yml" "DBBRIDGE_CREDENTIAL_KEY:\\?Set" "Required DBBRIDGE_CREDENTIAL_KEY"
require_match "docker-compose.prod.yml" "DBBRIDGE_BOOTSTRAP_PASSWORD:\\?Set" "Required DBBRIDGE_BOOTSTRAP_PASSWORD"
require_match "docker-compose.prod.yml" "DBBRIDGE_BOOTSTRAP_MODE:[[:space:]]*production" "Production bootstrap mode"
require_match "docker-compose.prod.yml" "DBBRIDGE_REQUIRE_HTTPS:[[:space:]]*\"true\"" "HTTPS required in prod"
require_match "docker-compose.prod.yml" "read_only:[[:space:]]*true" "Read-only root filesystem"
require_match "docker-compose.prod.yml" "no-new-privileges:true" "no-new-privileges enabled"
require_match "docker-compose.prod.yml" "internal:[[:space:]]*true" "Internal metadata network"

require_match "backend/Dockerfile" "^USER[[:space:]]+dbbridge" "Backend runs as non-root user"
require_match "backend/Dockerfile" "^HEALTHCHECK" "Backend defines HEALTHCHECK"
require_match "backend/Dockerfile" "MaxRAMPercentage" "Backend sets JVM heap limit"

require_match "frontend/Dockerfile" "^USER[[:space:]]+node" "Frontend runs as non-root user"
require_match "frontend/Dockerfile" "^HEALTHCHECK" "Frontend defines HEALTHCHECK"

if grep -qE "change-me|replace-with-a-strong-random-key" "docker-compose.prod.yml"; then
  echo "FAIL: docker-compose.prod.yml must not contain placeholder secrets" >&2
  exit 1
fi

echo "PASS: production Compose and Dockerfile hardening invariants verified"
