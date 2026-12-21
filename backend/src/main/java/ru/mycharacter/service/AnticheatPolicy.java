package ru.mycharacter.service;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import ru.mycharacter.entity.QuestCompletionEntity;
import ru.mycharacter.entity.QuestEntity;
import ru.mycharacter.dto.StatChangeDto;

import java.util.List;

@Service
public class AnticheatPolicy {
    private final JdbcTemplate db;
    private final int defaultInterval;

    public AnticheatPolicy(JdbcTemplate db, @Value("${ANTI_CHEAT_MIN_INTERVAL_MS:3000}") int defaultInterval) {
        this.db = db;
        this.defaultInterval = defaultInterval;
    }

    public record Settings(@Min(50) @Max(2000) int dailyXpHardCap,
                           @Min(100) @Max(10000) int minClickIntervalMs,
                           @Min(30) @Max(95) int autoFlagRiskScore) {}

    public Settings settings() {
        return db.queryForObject("""
                select daily_cap, coalesce(min_interval_ms, ?), risk_threshold from mc.anticheat_config
                """, (rs, i) -> new Settings(rs.getInt(1), rs.getInt(2), rs.getInt(3)), defaultInterval);
    }

    public void save(Settings settings) {
        db.update("update mc.anticheat_config set daily_cap=?, min_interval_ms=?, risk_threshold=?",
                settings.dailyXpHardCap, settings.minClickIntervalMs, settings.autoFlagRiskScore);
    }

    public void checkReward(QuestEntity quest, QuestCompletionEntity completion, List<StatChangeDto> rewards) {
        var config = settings();
        long dailyXp = db.queryForObject("""
                select sum(xp_awarded) from mc.quest_completions where player_id=? and completion_date=?
                """, Long.class, completion.getPlayerId(), completion.getCompletionDate());
        int risk = (int) Math.min(100, dailyXp * 100 / config.dailyXpHardCap);
        if (risk >= config.autoFlagRiskScore) {
            db.update("""
                    insert into mc.anticheat_logs(player_id, branch_id, quest_title, completion_id, xp_awarded, risk_score, reason)
                    values (?,?,?,?,?,?,?)
                    """, completion.getPlayerId(), quest.getBranch().getId(), quest.getTitle(), completion.getId(),
                    completion.getXpAwarded(), risk, "Суточный опыт: " + dailyXp + " из " + config.dailyXpHardCap + " XP");
            for (var reward : rewards) {
                db.update("insert into mc.incident_rewards(completion_id, stat_code, points, xp) values (?,?,?,?)",
                        completion.getId(), reward.statCode(), reward.addedValue(), reward.addedXp());
            }
        }
    }

    public void recordBlock(Long playerId, QuestEntity quest) {
        db.update("""
                insert into mc.anticheat_logs(player_id, branch_id, quest_title, xp_awarded, risk_score, reason)
                values (?,?,?,0,100,'Превышена частота действий. Античит заблокировал начисление XP')
                """, playerId, quest.getBranch().getId(), quest.getTitle());
    }
}
