-- Only provision the identity returned by Keycloak when creating our demo account.
-- Re-running the demo leaves an existing player's XP and choices untouched.
\set subject `cat /subject`
BEGIN;
WITH new_player AS (
    INSERT INTO mc.players (nickname, character_name, oidc_issuer, oidc_subject)
    VALUES ('Demo-' || left(:'subject', 8), 'Путник', 'https://localhost:8443/realms/mycharacter', :'subject')
    ON CONFLICT (oidc_issuer, oidc_subject) DO NOTHING
    RETURNING id
), stats AS (
    INSERT INTO mc.player_stats (player_id, stat_code, stat_name)
    SELECT id, code, name FROM new_player CROSS JOIN (VALUES
        ('STR', 'Сила и выносливость'), ('INT', 'Интеллект и эрудиция'), ('WIL', 'Сила воли и дисциплина')
    ) AS stat(code, name)
)
INSERT INTO mc.player_branches (player_id, branch_id)
SELECT p.id, b.id FROM new_player p CROSS JOIN mc.development_branches b
WHERE b.code IN ('FITNESS', 'LANGUAGES', 'IT') AND b.is_active;
COMMIT;
