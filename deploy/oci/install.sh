#!/usr/bin/env bash
# Deploy Syspyme (Spring) on the OCI instance.
# Run from deploy/oci after copying the sources to the instance.
set -euo pipefail
cd "$(dirname "$0")"

if [ ! -f .env ]; then
  db_password=$(openssl rand -hex 16)
  jwt_secret=$(openssl rand -hex 32)
  cat > .env <<EOF
DB_PASSWORD=${db_password}
JWT_SECRET=${jwt_secret}
EOF
  chmod 600 .env
  echo "Created .env with generated secrets"
fi

docker compose up -d --no-build
docker compose ps
