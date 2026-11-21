#!/usr/bin/env bash
# Executed once by the gvenzl/oracle-free image when the database is created
# (/container-entrypoint-initdb.d). The db/ directory is mounted at /opt/cinerent/db.
set -euo pipefail
export SYS_PASSWORD="${ORACLE_PASSWORD}"
export DB_CONNECT="localhost:1521/FREEPDB1"
/opt/cinerent/db/install.sh
