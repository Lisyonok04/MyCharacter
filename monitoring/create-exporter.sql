-- Run on both existing and new databases. Never repurpose an unrelated login.
\getenv exporter_password POSTGRES_EXPORTER_PASSWORD
BEGIN;
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'mc_exporter') THEN
        CREATE ROLE mc_exporter LOGIN;
        GRANT pg_monitor TO mc_exporter;
    ELSIF EXISTS (
        SELECT FROM pg_roles WHERE rolname = 'mc_exporter'
        AND (rolsuper OR rolcreaterole OR rolcreatedb OR NOT pg_has_role(oid, 'pg_monitor', 'MEMBER'))
    ) THEN
        RAISE EXCEPTION 'Role mc_exporter is already in use';
    END IF;
END $$;
ALTER ROLE mc_exporter PASSWORD :'exporter_password';
COMMIT;
