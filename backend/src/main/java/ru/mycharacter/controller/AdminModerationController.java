package ru.mycharacter.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.mycharacter.dto.CategorySelectionRequest;
import ru.mycharacter.helper.CharacterFormulaHelper;
import ru.mycharacter.repository.PlayerRepository;
import ru.mycharacter.service.AdminAudit;
import ru.mycharacter.service.CategoryService;
import ru.mycharacter.service.PlayerStatsInitializer;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Transactional
@ResponseStatus(HttpStatus.NO_CONTENT)
public class AdminModerationController {
    private final JdbcTemplate db;
    private final PlayerRepository players;
    private final CategoryService categories;
    private final PlayerStatsInitializer initializer;
    private final AdminAudit audit;

    public record Profile(@NotNull Integer originalXp, @Min(1) @Max(50000) int level, @Min(0) @Max(1000000000) int total_xp,
                          @Min(0) @Max(100000) int current_streak, @NotNull Boolean excluded_from_leaderboard,
                          @NotNull @Size(max = 3) List<@NotNull Long> selected_branches,
                          @NotNull @Size(min = 3, max = 3)
                          Map<@Pattern(regexp = "STR|INT|WIL") String, @NotNull @Min(1) @Max(1000000) Integer> stats) {}

    @PutMapping("/players/{id}")
    public void edit(@PathVariable long id, @Valid @RequestBody Profile profile) {
        var player = players.lockById(id).orElseThrow(AdminModerationController::notFound);
        if (!player.getTotalXp().equals(profile.originalXp)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Опыт игрока изменился. Откройте профиль заново");
        }
        if (profile.selected_branches.isEmpty()) {
            db.update("update mc.player_branches set selected=false where player_id=?", id);
        } else {
            categories.selectCategories(new CategorySelectionRequest(id, profile.selected_branches));
        }
        player.setLevel(profile.level);
        player.setTotalXp(profile.total_xp);
        if (player.getCurrentStreak() != profile.current_streak) {
            player.setCurrentStreak(profile.current_streak);
            player.setLastActiveDate(profile.current_streak == 0 ? null : java.time.LocalDate.now());
        }
        player.setExcludedFromLeaderboard(profile.excluded_from_leaderboard);
        initializer.ensureBaseStats(id);
        profile.stats.forEach((code, value) -> db.update("""
                update mc.player_stats set current_value=? where player_id=? and stat_code=?
                """, value, id, code));
        audit.log("info", "Изменён профиль " + player.getCharacterName() + " #" + id + " (XP: " + profile.total_xp
                + ", уровень: " + profile.level + ", серия: " + profile.current_streak + ")");
    }

    public enum BanType {
        DAY(1), WEEK(7), MONTH(30), PERMANENT(null), SHADOW(null);
        final Integer days;
        BanType(Integer days) { this.days = days; }
    }

    public record Sanction(@NotNull BanType type, @NotBlank @Size(max = 200) String reason,
                           @Size(max = 2000) String comment) {}

    @PutMapping("/players/{id}/sanction")
    public void sanction(@PathVariable long id, @Valid @RequestBody Sanction ban) {
        var player = players.lockById(id).orElseThrow(AdminModerationController::notFound);
        db.update("""
                insert into mc.sanctions(player_id,type,reason,comment,expires_at)
                values (?,?,?,?,now() + cast(? as integer) * interval '1 day')
                on conflict (player_id) do update set type=excluded.type, reason=excluded.reason,
                comment=excluded.comment, created_at=now(), expires_at=excluded.expires_at
                """, id, ban.type.name(), ban.reason, ban.comment, ban.type.days);
        audit.log("danger", "Санкция " + ban.type + " для " + player.getCharacterName() + " #" + id + " — " + ban.reason
                + (ban.comment == null ? "" : " " + ban.comment));
    }

    @DeleteMapping("/players/{id}/sanction")
    public void lift(@PathVariable long id) {
        if (db.update("delete from mc.sanctions where player_id=?", id) == 0) throw notFound();
        audit.log("success", "Снята санкция с игрока #" + id);
    }

    public enum Verdict { APPROVED, REJECTED }
    private record Incident(long player, long branch, Long completion, int xp) {}

    @PutMapping("/incidents/{id}")
    public void review(@PathVariable long id, @RequestParam Verdict verdict) {
        var incident = db.query("""
                update mc.anticheat_logs set verdict=? where id=? and verdict='SUSPICIOUS'
                returning player_id, branch_id, completion_id, xp_awarded
                """, (rs, i) -> new Incident(rs.getLong(1), rs.getLong(2), rs.getObject(3, Long.class), rs.getInt(4)),
                verdict.name(), id).stream().findFirst().orElseThrow(() ->
                new ResponseStatusException(HttpStatus.CONFLICT, "Событие уже обработано или удалено"));
        boolean reject = verdict == Verdict.REJECTED;
        if (reject && incident.xp > 0) reverseReward(incident);
        audit.log(reject ? "warning" : "info", "Событие #" + id + " игрока #" + incident.player
                + (reject ? " отклонено, отменено " + incident.xp + " XP" : " одобрено"));
    }

    private void reverseReward(Incident incident) {
        var player = players.lockById(incident.player).orElseThrow(AdminModerationController::notFound);
        player.setTotalXp(Math.max(0, player.getTotalXp() - incident.xp));
        player.setLevel(CharacterFormulaHelper.calculateLevel(player.getTotalXp()));
        db.update("update mc.quest_completions set xp_awarded=0 where id=?", incident.completion);
        db.update("""
                update mc.player_stats s set current_xp=greatest(0,s.current_xp-r.xp),
                       current_value=greatest(1,s.current_value-r.points)
                from mc.incident_rewards r where s.player_id=? and r.completion_id=? and s.stat_code=r.stat_code
                """, incident.player, incident.completion);
        int branchXp = db.queryForObject("""
                select greatest(0,branch_xp-?) from mc.player_branches where player_id=? and branch_id=? for update
                """, Integer.class, incident.xp, incident.player, incident.branch);
        db.update("update mc.player_branches set branch_xp=?,branch_level=? where player_id=? and branch_id=?",
                branchXp, CharacterFormulaHelper.calculateLevel(branchXp), incident.player, incident.branch);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Игрок или санкция не найдены");
    }
}
