#!/usr/bin/env bash
# Upgrade of an existing CineRent database to the current version of the scripts.
#   SYS_PASSWORD=... db/upgrade.sh iteration3
#   docker compose exec oracle /opt/cinerent/db/upgrade.sh iteration3   (inside the container ORACLE_PASSWORD is used)
# The schema owner is locked after installation, so it is unlocked for the time of the upgrade.
set -euo pipefail
cd "$(dirname "$0")"

DB_CONNECT="${DB_CONNECT:-localhost:1521/FREEPDB1}"
SYS_PASSWORD="${SYS_PASSWORD:-${ORACLE_PASSWORD:-}}"
: "${SYS_PASSWORD:?SYS_PASSWORD is required}"
OWNER_PWD="${CINERENT_OWNER_PASSWORD:-Owner_Cinerent_2026}"
MIGRATION="${1:?name of the migration, e.g. iteration3}"

owner_lock() {
  sqlplus -s -L "sys/${SYS_PASSWORD}@//${DB_CONNECT} as sysdba" <<SQL
WHENEVER SQLERROR EXIT SQL.SQLCODE
ALTER USER cinerent ACCOUNT $1;
EXIT
SQL
}

owner_lock UNLOCK
trap 'owner_lock LOCK' EXIT
echo ">> migrations/${MIGRATION}.sql (CINERENT)"
sqlplus -s -L "cinerent/${OWNER_PWD}@//${DB_CONNECT}" @"migrations/${MIGRATION}.sql" < /dev/null
echo "CineRent database upgraded: ${MIGRATION}"
