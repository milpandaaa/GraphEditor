#!/bin/bash
set -euo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<'EOSQL'
CREATE USER user_adm WITH PASSWORD 'AdmPasswd123!';
CREATE USER user_migr WITH PASSWORD 'MigrPasswd123!';
CREATE USER user_app WITH PASSWORD 'AppPasswd123!';

CREATE DATABASE risk_m_db
    WITH
    OWNER = user_adm
    ENCODING = 'UTF8'
    LC_COLLATE = 'ru_RU.UTF-8'
    LC_CTYPE = 'ru_RU.UTF-8'
    TEMPLATE = template0;

REVOKE ALL ON DATABASE risk_m_db FROM PUBLIC;
GRANT CONNECT ON DATABASE risk_m_db TO user_adm, user_migr, user_app;
EOSQL

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname risk_m_db <<'EOSQL'
CREATE EXTENSION IF NOT EXISTS postgis;
SELECT PostGIS_Full_Version();

CREATE SCHEMA risk_m AUTHORIZATION user_adm;
GRANT USAGE ON SCHEMA risk_m TO user_migr, user_app;

ALTER DEFAULT PRIVILEGES FOR ROLE user_adm IN SCHEMA risk_m
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO user_migr;
ALTER DEFAULT PRIVILEGES FOR ROLE user_adm IN SCHEMA risk_m
    GRANT USAGE, SELECT ON SEQUENCES TO user_migr;
ALTER DEFAULT PRIVILEGES FOR ROLE user_adm IN SCHEMA risk_m
    GRANT EXECUTE ON FUNCTIONS TO user_migr;
ALTER DEFAULT PRIVILEGES FOR ROLE user_adm IN SCHEMA risk_m
    GRANT SELECT ON TABLES TO user_app;
ALTER DEFAULT PRIVILEGES FOR ROLE user_adm IN SCHEMA risk_m
    GRANT SELECT ON SEQUENCES TO user_app;

CREATE SCHEMA r_p AUTHORIZATION user_adm;
GRANT USAGE ON SCHEMA r_p TO user_migr, user_app;

ALTER DEFAULT PRIVILEGES FOR ROLE user_adm IN SCHEMA r_p
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO user_migr;
ALTER DEFAULT PRIVILEGES FOR ROLE user_adm IN SCHEMA r_p
    GRANT USAGE, SELECT ON SEQUENCES TO user_migr;
ALTER DEFAULT PRIVILEGES FOR ROLE user_adm IN SCHEMA r_p
    GRANT EXECUTE ON FUNCTIONS TO user_migr;
ALTER DEFAULT PRIVILEGES FOR ROLE user_adm IN SCHEMA r_p
    GRANT SELECT ON TABLES TO user_app;
ALTER DEFAULT PRIVILEGES FOR ROLE user_adm IN SCHEMA r_p
    GRANT SELECT ON SEQUENCES TO user_app;

GRANT USAGE ON SCHEMA public TO user_adm, user_migr, user_app;

ALTER ROLE user_adm IN DATABASE risk_m_db SET search_path TO risk_m, r_p, public;
ALTER ROLE user_migr IN DATABASE risk_m_db SET search_path TO risk_m, r_p, public;
ALTER ROLE user_app IN DATABASE risk_m_db SET search_path TO risk_m, r_p, public;
EOSQL
