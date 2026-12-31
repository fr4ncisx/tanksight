#!/bin/sh
set -eu

create_service_db() {
  db_name="$1"
  db_user="$2"
  db_pass="$3"
  extensions="$4"

  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
    -v db_user="$db_user" -v db_pass="$db_pass" <<-EOSQL
    SELECT format('CREATE ROLE %I LOGIN PASSWORD %L', :'db_user', :'db_pass')
    WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'db_user')\gexec
EOSQL

  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
    -v db_name="$db_name" -v db_user="$db_user" <<-EOSQL
    SELECT format('CREATE DATABASE %I OWNER %I', :'db_name', :'db_user')
    WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = :'db_name')\gexec
    REVOKE ALL ON DATABASE "$db_name" FROM PUBLIC;
    GRANT ALL PRIVILEGES ON DATABASE "$db_name" TO "$db_user";
EOSQL

  for ext in $extensions; do
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$db_name" \
      -c "CREATE EXTENSION IF NOT EXISTS \"$ext\";"
  done
}

create_service_db "identity_db" "$IDENTITY_DB_USER" "$IDENTITY_DB_PASSWORD" ""
create_service_db "network_db" "$NETWORK_DB_USER" "$NETWORK_DB_PASSWORD" "postgis"
create_service_db "telemetry_db" "$TELEMETRY_DB_USER" "$TELEMETRY_DB_PASSWORD" "timescaledb"
create_service_db "alerting_db" "$ALERTING_DB_USER" "$ALERTING_DB_PASSWORD" ""
create_service_db "complaints_db" "$COMPLAINTS_DB_USER" "$COMPLAINTS_DB_PASSWORD" ""
