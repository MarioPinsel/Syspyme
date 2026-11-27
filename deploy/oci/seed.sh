#!/usr/bin/env bash
# Load the demo company and Smart City deliveries inside the instance.
# Usage: ./seed.sh [--reset]
set -euo pipefail
cd "$(dirname "$0")"
set -a; . ./.env; set +a
cd ../../Backend/scripts

docker run --rm --network syspyme-oci_default \
  -e DB_HOST=db -e DB_PORT=5432 -e DB_USER=syspyme -e DB_PASSWORD \
  -e DB_NAME=syspyme_core -e DB_SSL=false \
  -e SEED_BASE_URL=http://backend-spring:8080 \
  -v "$PWD":/seed -w /seed node:22-alpine \
  node seed-demo.mjs "$@"
