#!/bin/sh
# Crea el usuario de la aplicación (DB_APP_USER). El propietario (DB_MIGRATION_USER) es
# POSTGRES_USER, que crea la imagen oficial; Flyway migra con él y concede los permisos.
set -eu
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<EOSQL
CREATE ROLE ${DB_APP_USER} LOGIN PASSWORD '${DB_APP_PASSWORD}';
GRANT CONNECT ON DATABASE ${POSTGRES_DB} TO ${DB_APP_USER};
EOSQL
