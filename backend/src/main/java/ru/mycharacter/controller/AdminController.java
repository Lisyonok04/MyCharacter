package ru.mycharacter.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import ru.mycharacter.service.AdminAudit;
import ru.mycharacter.service.AnticheatClient;
import ru.mycharacter.service.AnticheatPolicy;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {
    private final JdbcTemplate db;
    private final AnticheatPolicy policy;
    private final AnticheatClient anticheat;
    private final AdminAudit audit;

    @GetMapping("/health")
    public Map<String, Boolean> health() {
        return Map.of("anticheat", anticheat.healthy());
    }

    @GetMapping
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> overview() {
        var data = new LinkedHashMap<String, Object>();
        data.put("branches", db.queryForList("""
                select id, code, name, coalesce(description,'') description, is_active
                from mc.development_branches order by id
                """));
        data.put("quests", db.queryForList("""
                select id, branch_id, parent_quest_id, title, coalesce(description,'') description,
                       difficulty, base_xp, is_daily from mc.quests where not archived order by id
                """));
        data.put("rewards", db.queryForList("""
                select quest_id, stat_code, stat_points_reward from mc.quest_stats
                join mc.quests on quests.id = quest_id where not archived
                """));
        data.put("players", db.queryForList("""
                select p.id, coalesce(nickname, character_name) nickname, character_name, coalesce(email,'') email, level, total_xp, current_streak,
                       excluded_from_leaderboard, s.type, s.reason, s.comment, s.created_at as banned_at, s.expires_at
                from mc.players p left join mc.active_sanctions s on s.player_id=p.id order by p.id
                """));
        data.put("stats", db.queryForList("select player_id, stat_code, current_value from mc.player_stats"));
        data.put("selections", db.queryForList("select player_id, branch_id from mc.player_branches p join mc.development_branches b on b.id=p.branch_id where selected and is_active"));
        data.put("anticheatLogs", db.queryForList("""
                select l.*, coalesce(p.nickname, p.character_name) player_nickname from mc.anticheat_logs l join mc.players p on p.id=l.player_id
                where verdict='SUSPICIOUS' or l.id in (select id from mc.anticheat_logs order by id desc limit 50)
                order by (verdict='SUSPICIOUS') desc, l.id desc
                """));
        data.put("config", policy.settings());
        data.put("auditLogs", db.queryForList("""
                select id, created_at, actor, details, type from mc.admin_audit order by id desc limit 30
                """));
        data.put("activity", db.queryForList("""
                select to_char(day, 'DD.MM') as day, count(c.id) as quests, count(distinct player_id) as players
                from generate_series(cast(? as date) - 6, cast(? as date), interval '1 day') day
                left join mc.quest_completions c on c.completion_date=day group by day order by day
                """, LocalDate.now(), LocalDate.now()));
        return data;
    }

    @PutMapping("/config")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void configure(@Valid @RequestBody AnticheatPolicy.Settings settings) {
        policy.save(settings);
        audit.log("info", "Античит: " + settings.dailyXpHardCap() + " XP, интервал "
                + settings.minClickIntervalMs() + " мс, порог риска " + settings.autoFlagRiskScore());
    }
}
