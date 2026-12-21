\set ON_ERROR_STOP on
\set password `cat /run/secrets/keycloak_db`
BEGIN;
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname='kc_app') THEN
        CREATE ROLE kc_app LOGIN;
    END IF;
END $$;
ALTER ROLE kc_app PASSWORD :'password';
GRANT USAGE, CREATE ON SCHEMA public TO kc_app;
COMMIT;
