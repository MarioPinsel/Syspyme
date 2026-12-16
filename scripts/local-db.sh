#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PGDATA="${PGDATA:-$HOME/.local/share/syspyme/pgdata}"
PGPORT="${PGPORT:-5432}"
PG_SOCKET_DIR="${PG_SOCKET_DIR:-/tmp/opencode}"

if [ -f "$ROOT_DIR/BackendSpring/.env" ]; then
  while IFS='=' read -r key value; do
    case "$key" in
      DB_*)
        value="${value%\"}"; value="${value#\"}"
        export "$key=$value"
        ;;
    esac
  done < <(grep -E '^[A-Z_]+=' "$ROOT_DIR/BackendSpring/.env")
fi

DB_USER="${DB_USER:-syspyme}"
DB_PASSWORD="${DB_PASSWORD:-syspyme}"
DB_NAME="${DB_NAME:-syspyme_core}"
DB_ADMIN_DB="${DB_ADMIN_DB:-postgres}"

init_cluster() {
  if [ -f "$PGDATA/PG_VERSION" ]; then
    echo "Cluster ya inicializado en $PGDATA"
    return
  fi
  mkdir -p "$PGDATA" "$PG_SOCKET_DIR"
  initdb -D "$PGDATA" -U postgres --auth=trust --encoding=UTF8 --locale=en_US.utf8
}

start_cluster() {
  mkdir -p "$PG_SOCKET_DIR"
  if pg_ctl -D "$PGDATA" status >/dev/null 2>&1; then
    echo "PostgreSQL ya está corriendo en el puerto $PGPORT"
    return
  fi
  pg_ctl -D "$PGDATA" -l "$PGDATA/postgres.log" \
    -o "-p $PGPORT -c listen_addresses=127.0.0.1 -c unix_socket_directories=$PG_SOCKET_DIR" \
    start
}

stop_cluster() {
  pg_ctl -D "$PGDATA" stop -m fast
}

status_cluster() {
  pg_ctl -D "$PGDATA" status || true
  pg_isready -h 127.0.0.1 -p "$PGPORT" || true
}

init_database() {
  if ! pg_isready -h 127.0.0.1 -p "$PGPORT" >/dev/null 2>&1; then
    echo "PostgreSQL no está corriendo. Ejecuta: $0 start"
    exit 1
  fi
  psql -h 127.0.0.1 -p "$PGPORT" -U postgres -d "$DB_ADMIN_DB" -v ON_ERROR_STOP=1 \
    -v db_user="$DB_USER" -v db_password="$DB_PASSWORD" <<'SQL'
SELECT format('CREATE ROLE %I LOGIN PASSWORD %L CREATEDB', :'db_user', :'db_password')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = :'db_user')\gexec
SELECT format('ALTER ROLE %I WITH LOGIN PASSWORD %L CREATEDB', :'db_user', :'db_password')\gexec
SQL
  if ! psql -h 127.0.0.1 -p "$PGPORT" -U postgres -d "$DB_ADMIN_DB" -tAc \
    "SELECT 1 FROM pg_database WHERE datname = '$DB_NAME'" | grep -q 1; then
    createdb -h 127.0.0.1 -p "$PGPORT" -U postgres -O "$DB_USER" "$DB_NAME"
    echo "Base de datos $DB_NAME creada"
  else
    echo "Base de datos $DB_NAME ya existe"
  fi
}

case "${1:-}" in
  init) init_cluster; start_cluster; init_database ;;
  start) start_cluster ;;
  stop) stop_cluster ;;
  status) status_cluster ;;
  *) echo "Uso: $0 {init|start|stop|status}"; exit 1 ;;
esac
