#!/bin/sh
set -e

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
    CREATE DATABASE "email-sender-db";
    GRANT ALL PRIVILEGES ON DATABASE "email-sender-db" TO "$POSTGRES_USER";
EOSQL
