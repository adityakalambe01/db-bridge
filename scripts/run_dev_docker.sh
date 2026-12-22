#!/usr/bin/env bash
set -euo pipefail

# Run DB Bridge in development/test mode using Docker-managed databases only.
# Usage:
#   ./scripts/run_dev_docker.sh [up|down|reset|logs]

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
ACTION="${1:-up}"

cd "${ROOT_DIR}"

if ! command -v docker >/dev/null 2>&1; then
  echo "Error: docker is not installed or not in PATH." >&2
  exit 1
fi

if [[ ! -f .env ]]; then
  echo "No .env found. Creating .env from .env.example..."
  cp .env.example .env
fi

export TEST_MODE=true
export NEXT_PUBLIC_TEST_MODE=true
export COMPOSE_PROFILES=test

case "${ACTION}" in
  up)
    echo "Starting DB Bridge in DEVELOPMENT/TEST mode (with Docker test databases)..."
    docker compose up -d --build
    API_PORT_VAL="${API_PORT:-8080}"
    FRONTEND_PORT_VAL="${FRONTEND_PORT:-3000}"
    echo ""
    echo "DB Bridge dev stack is starting:"
    echo "  Frontend : http://localhost:${FRONTEND_PORT_VAL}"
    echo "  Backend  : http://localhost:${API_PORT_VAL}"
    echo "  Logs     : ./scripts/run_dev_docker.sh logs"
    ;;
  down)
    echo "Stopping DB Bridge dev stack..."
    docker compose down
    ;;
  reset)
    echo "Stopping DB Bridge dev stack and removing volumes..."
    docker compose down -v
    ;;
  logs)
    docker compose logs -f
    ;;
  *)
    echo "Usage: $0 [up|down|reset|logs]" >&2
    exit 1
    ;;
esac
