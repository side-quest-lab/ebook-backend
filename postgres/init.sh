#!/bin/bash
set -e

DB="${POSTGRES_DB:-$POSTGRES_USER}"

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$DB" <<-EOSQL
    DO \$\$
    BEGIN
        IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = '$KC_DB_USERNAME') THEN
            CREATE USER $KC_DB_USERNAME WITH PASSWORD '$KC_DB_PASSWORD';
        END IF;
    END
    \$\$;
EOSQL

if ! psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$DB" -tc "SELECT 1 FROM pg_database WHERE datname = '$KC_DATABASE'" | grep -q 1; then
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$DB" -c "CREATE DATABASE $KC_DATABASE OWNER $KC_DB_USERNAME"
fi

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$DB" -c "GRANT ALL PRIVILEGES ON DATABASE $KC_DATABASE TO $KC_DB_USERNAME"

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$DB" <<-EOSQL
    DO \$\$
    BEGIN
        IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = '$SPRING_R2DBC_USERNAME') THEN
            CREATE USER $SPRING_R2DBC_USERNAME WITH PASSWORD '$SPRING_R2DBC_PASSWORD';
        END IF;
    END
    \$\$;
EOSQL

if ! psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$DB" -tc "SELECT 1 FROM pg_database WHERE datname = '$SPRING_R2DBC_DB'" | grep -q 1; then
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$DB" -c "CREATE DATABASE $SPRING_R2DBC_DB OWNER $SPRING_R2DBC_USERNAME"
fi

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$DB" -c "GRANT ALL PRIVILEGES ON DATABASE $SPRING_R2DBC_DB TO $SPRING_R2DBC_USERNAME"
