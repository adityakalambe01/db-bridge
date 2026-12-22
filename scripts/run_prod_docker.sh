#!/usr/bin/env bash
set -euo pipefail

# Run DB Bridge in production mode (TEST_MODE=false, no Docker test databases).
# Usage:
#   ./scripts/run_prod_docker.sh [up|down|logs|validate] [--local]
#
# Modes:
#   default  : uses docker-compose.yml + docker-compose.prod.yml (strict prod overlay)
#   --local  : uses docker-compose.yml only (for local HTTP prod-mode testing)

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
ACTION="up"
LOCAL_MODE=false

for arg in "$@"; do
  case "${arg}" in
    up|down|logs|validate) ACTION="${arg}" ;;
    --local) LOCAL_MODE=true ;;
    *)
      echo "Usage: $0 [up|down|logs|validate] [--local]" >&2
      exit 1
      ;;
  esac
done

cd "${ROOT_DIR}"

if ! command -v docker >/dev/null 2>&1; then
  echo "Error: docker is not installed or not in PATH." >&2
  exit 1
fi

if [[ ! -f .env ]]; then
  echo "Error: .env file not found. Copy .env.example to .env and configure strong secrets." >&2
  exit 1
fi

set -a
# shellcheck disable=SC1091
source .env
set +a

export TEST_MODE=false
export NEXT_PUBLIC_TEST_MODE=false
export COMPOSE_PROFILES=""

require_var() {
  local name="$1"
  if [[ -z "${!name:-}" ]]; then
    echo "Error: required variable ${name} is not set in .env" >&2
    exit 1
  fi
}

validate_env() {
  require_var POSTGRES_DB
  require_var POSTGRES_USER
  require_var POSTGRES_PASSWORD
  require_var DBBRIDGE_CREDENTIAL_KEY
  require_var DBBRIDGE_BOOTSTRAP_PASSWORD
  if [[ "${LOCAL_MODE}" == false ]]; then
    require_var PUBLIC_API_BASE_URL
  fi
  if [[ "${#POSTGRES_PASSWORD}" -lt 12 ]]; then
    echo "Error: POSTGRES_PASSWORD must be at least 12 characters." >&2
    exit 1
  fi
  if [[ "${#DBBRIDGE_CREDENTIAL_KEY}" -lt 32 ]]; then
    echo "Error: DBBRIDGE_CREDENTIAL_KEY must be at least 32 characters." >&2
    exit 1
  fi
  if [[ "${#DBBRIDGE_BOOTSTRAP_PASSWORD}" -lt 16 ]]; then
    echo "Error: DBBRIDGE_BOOTSTRAP_PASSWORD must be at least 16 characters." >&2
    exit 1
  fi
}

if [[ "${LOCAL_MODE}" == true ]]; then
  COMPOSE_CMD=(docker compose -f docker-compose.yml)
  MODE_LABEL="LOCAL PRODUCTION (HTTP)"
else
  COMPOSE_CMD=(docker compose -f docker-compose.yml -f docker-compose.prod.yml)
  MODE_LABEL="STRICT PRODUCTION (overlay)"
fi

case "${ACTION}" in
  validate)
    validate_env
    "${COMPOSE_CMD[@]}" config --quiet
    echo "OK: ${MODE_LABEL} environment and Compose config validated."
    ;;
  up)
    validate_env
    echo "Starting DB Bridge in ${MODE_LABEL} mode (Docker test databases disabled)..."
    "${COMPOSE_CMD[@]}" up -d --build
    API_PORT_VAL="${API_PORT:-8080}"
    FRONTEND_PORT_VAL="${FRONTEND_PORT:-3000}"
    echo ""
    echo "DB Bridge production stack is starting:"
    echo "  Frontend : http://localhost:${FRONTEND_PORT_VAL}"
    echo "  Backend  : http://localhost:${API_PORT_VAL}"
    echo "  Logs     : $0 logs$( [[ "${LOCAL_MODE}" == true ]] && echo " --local" )"
    ;;
  down)
    echo "Stopping DB Bridge ${MODE_LABEL} stack..."
    "${COMPOSE_CMD[@]}" down
    ;;
  logs)
    "${COMPOSE_CMD[@]}" logs -f
    ;;
esac
