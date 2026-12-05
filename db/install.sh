#!/usr/bin/env bash
# =============================================================================
# CineRent – db/install.sh
# Installs the database: users and roles, schema, security, packages, triggers,
# views, jobs, accounts, iteration-1 fixes and (optionally) demo data.
#
# Environment:
#   DB_CONNECT            host:port/service of the PDB   (default localhost:1521/FREEPDB1)
#   SYS_PASSWORD          password of SYS                (required)
#   CINERENT_OWNER_PASSWORD, CINERENT_APP_PASSWORD, CINERENT_REPORTS_PASSWORD
#   DEMO_DATA             Y to load 09_demo_data.sql     (default Y)
#   UTPLSQL_DIR           directory of an unpacked utPLSQL release; when set,
#                         utPLSQL is installed and db/tests are compiled
#   LOCK_OWNER            Y to lock the schema owner at the end (default Y, ZBD 4.5);
#                         N when the tests run as CINERENT afterwards (CI)
# =============================================================================
set -euo pipefail
cd "$(dirname "$0")"

DB_CONNECT="${DB_CONNECT:-localhost:1521/FREEPDB1}"
: "${SYS_PASSWORD:?SYS_PASSWORD is required}"
OWNER_PWD="${CINERENT_OWNER_PASSWORD:-Owner_Cinerent_2026}"
APP_PWD="${CINERENT_APP_PASSWORD:-App_Cinerent_2026}"
REPORTS_PWD="${CINERENT_REPORTS_PASSWORD:-Reports_Cinerent_2026}"
DEMO_DATA="${DEMO_DATA:-Y}"
LOCK_OWNER="${LOCK_OWNER:-Y}"

run_sys() {
  echo ">> $1 (SYS)"
  sqlplus -s -L "sys/${SYS_PASSWORD}@//${DB_CONNECT} as sysdba" @"$@" < /dev/null
}
run_owner() {
  echo ">> $1 (CINERENT)"
  sqlplus -s -L "cinerent/${OWNER_PWD}@//${DB_CONNECT}" @"$1" < /dev/null
}

run_sys   00_users_roles.sql "${OWNER_PWD}" "${APP_PWD}" "${REPORTS_PWD}"
run_owner 01_schema.sql
run_owner 02_security.sql
run_owner 03_packages/_install.sql
run_owner 04_triggers.sql
run_owner 05_views.sql
run_owner 06_jobs.sql
run_owner 07_accounts.sql
run_owner 08_fixes_iteration1.sql
if [[ "${DEMO_DATA}" == "Y" ]]; then
  run_owner 09_demo_data.sql
fi

if [[ -n "${UTPLSQL_DIR:-}" ]]; then
  echo ">> utPLSQL"
  (cd "${UTPLSQL_DIR}/source" && sqlplus -s -L "sys/${SYS_PASSWORD}@//${DB_CONNECT} as sysdba" \
      @install_headless.sql ut3 ut3 users < /dev/null)
  run_owner tests/_install.sql
fi

# ZBD 4.5: the owner stays locked day to day; scheduler jobs it owns still run.
# For maintenance: ALTER USER cinerent ACCOUNT UNLOCK (as SYS), then lock it again.
if [[ "${LOCK_OWNER}" == "Y" ]]; then
  echo ">> lock schema owner CINERENT"
  sqlplus -s -L "sys/${SYS_PASSWORD}@//${DB_CONNECT} as sysdba" <<'SQL'
WHENEVER SQLERROR EXIT SQL.SQLCODE
ALTER USER cinerent ACCOUNT LOCK;
EXIT
SQL
fi

echo "CineRent database installed in ${DB_CONNECT}"
