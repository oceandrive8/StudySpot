#!/bin/bash
# Runs once, on the first start of the postgres container (empty volume).
# Creates one database and one owner user per service. Passwords come from .env,
# so no secret is stored in Git.
set -euo pipefail

create_db() {
  local db="$1" user="$2" password="$3"
  echo "Creating database ${db} owned by ${user}"
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<-SQL
    CREATE USER ${user} WITH PASSWORD '${password}';
    CREATE DATABASE ${db} OWNER ${user};
SQL
}

create_db identity_db    identity_user    "${IDENTITY_DB_PASSWORD}"
create_db reservation_db reservation_user "${RESERVATION_DB_PASSWORD}"
create_db room_db        room_user        "${ROOM_DB_PASSWORD}"
create_db penalty_db     penalty_user     "${PENALTY_DB_PASSWORD}"
