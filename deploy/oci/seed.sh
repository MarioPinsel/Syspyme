#!/usr/bin/env bash
# Carga la empresa demo, el administrador, productos, cliente y domicilios Smart City.
# Uso: ./seed.sh [--reset]
set -euo pipefail
cd "$(dirname "$0")"

reset_env=()
for arg in "$@"; do
  case "$arg" in
    --reset) reset_env+=(-e SEED_RESET=true) ;;
  esac
done

docker compose run --rm "${reset_env[@]}" -e SPRING_PROFILES_ACTIVE=seed backend-spring
