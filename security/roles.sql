\set ON_ERROR_STOP on
\set password `cat /run/secrets/db_app`
\set worker_password `cat /run/secrets/db_worker`
BEGIN;
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname='mc_app') THEN
        CREATE ROLE mc_app LOGIN;
    END IF;
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname='mc_worker') THEN
        CREATE ROLE mc_worker LOGIN;
    END IF;
END $$;
ALTER ROLE mc_worker PASSWORD :'worker_password';
ALTER ROLE mc_app PASSWORD :'password';
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA mc TO mc_app;
GRANT SELECT ON ALL TABLES IN SCHEMA mc TO mc_app;
REVOKE SELECT ON mc.players FROM mc_app;
GRANT SELECT (id,nickname,email,character_name,level,total_xp,current_streak,last_active_date,excluded_from_leaderboard,
              oidc_issuer,oidc_subject) ON mc.players TO mc_app;
GRANT INSERT (nickname,email,character_name,level,total_xp,current_streak,last_active_date,excluded_from_leaderboard,
              oidc_issuer,oidc_subject) ON mc.players TO mc_app;
REVOKE UPDATE (nickname,email,character_name,oidc_issuer,oidc_subject) ON mc.players FROM mc_app;
GRANT UPDATE (level,total_xp,current_streak,last_active_date,excluded_from_leaderboard) ON mc.players TO mc_app;
GRANT INSERT, UPDATE ON mc.player_stats, mc.player_branches, mc.quest_completions TO mc_app;
GRANT USAGE ON SEQUENCE mc.players_id_seq, mc.player_stats_id_seq,
    mc.player_branches_id_seq, mc.quest_completions_id_seq TO mc_app;
GRANT INSERT, UPDATE ON mc.quests, mc.development_branches, mc.anticheat_logs TO mc_app;
GRANT INSERT, UPDATE, DELETE ON mc.quest_stats, mc.sanctions TO mc_app;
GRANT UPDATE ON mc.anticheat_config TO mc_app;
GRANT INSERT ON mc.admin_audit, mc.incident_rewards TO mc_app;
GRANT USAGE ON SEQUENCE mc.quests_id_seq, mc.quest_stats_id_seq, mc.development_branches_id_seq,
    mc.anticheat_logs_id_seq, mc.admin_audit_id_seq TO mc_app;
GRANT INSERT, DELETE, UPDATE (published_at, status, result, finished_at) ON mc.commands TO mc_app;

GRANT USAGE ON SCHEMA mc TO mc_worker;
GRANT SELECT ON ALL TABLES IN SCHEMA mc TO mc_worker;
REVOKE SELECT ON mc.players, mc.admin_audit, mc.sanctions FROM mc_worker;
GRANT SELECT (id,nickname,email,character_name,level,total_xp,current_streak,last_active_date,
              excluded_from_leaderboard,oidc_issuer,oidc_subject) ON mc.players TO mc_worker;
GRANT INSERT (character_name,oidc_issuer,oidc_subject), UPDATE (level,total_xp,current_streak,
              last_active_date,excluded_from_leaderboard) ON mc.players TO mc_worker;
GRANT INSERT, UPDATE ON mc.player_stats, mc.player_branches, mc.quest_completions TO mc_worker;
GRANT INSERT ON mc.anticheat_logs, mc.incident_rewards TO mc_worker;
GRANT UPDATE (status, result, finished_at) ON mc.commands TO mc_worker;
GRANT USAGE ON SEQUENCE mc.players_id_seq, mc.player_stats_id_seq, mc.player_branches_id_seq,
    mc.quest_completions_id_seq, mc.anticheat_logs_id_seq TO mc_worker;
COMMIT;
