#!/bin/sh
# Executado pelo container do PostgreSQL só na criação do volume (docker-entrypoint-initdb.d).
# Cria o papel com que a aplicação conecta: sem superusuário e sem BYPASSRLS, para a RLS valer.
set -eu
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v papel="$DB_APP_USER" -v senha="$DB_APP_PASSWORD" <<'EOSQL'
CREATE ROLE :"papel" LOGIN PASSWORD :'senha' NOSUPERUSER NOBYPASSRLS NOCREATEDB NOCREATEROLE;
EOSQL
