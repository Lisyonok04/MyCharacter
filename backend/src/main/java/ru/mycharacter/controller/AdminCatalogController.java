package ru.mycharacter.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.mycharacter.service.AdminAudit;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Transactional
@ResponseStatus(HttpStatus.NO_CONTENT)
public class AdminCatalogController {
    private final JdbcTemplate db;
    private final AdminAudit audit;
    private static final Map<String, String> STATS = Map.of(
            "STR", "Сила и выносливость", "INT", "Интеллект и эрудиция", "WIL", "Сила воли и дисциплина");

    public record Branch(@NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{0,31}") String code,
                         @NotBlank @Size(max = 64) String name, @Size(max = 5000) String description) {}

    @PostMapping("/branches")
    public void createBranch(@Valid @RequestBody Branch b) {
        db.update("insert into mc.development_branches(code,name,description) values (?,?,?)",
                b.code, b.name.strip(), b.description);
        audit.log("success", "Добавлена сфера " + b.code + " — " + b.name);
    }

    @PutMapping("/branches/{id}")
    public void updateBranch(@PathVariable long id, @Valid @RequestBody Branch b) {
        requireRow(db.update("update mc.development_branches set code=?, name=?, description=? where id=?",
                b.code, b.name.strip(), b.description, id));
        audit.log("info", "Изменена сфера #" + id + " — " + b.name);
    }

    @PutMapping("/branches/{id}/active")
    public void setActive(@PathVariable long id, @RequestParam boolean active) {
        requireRow(db.update("update mc.development_branches set is_active=? where id=?", active, id));
        audit.log("info", "Сфера #" + id + (active ? " активирована" : " скрыта"));
    }

    public record Quest(@Positive long branch_id, Long parent_quest_id, @NotBlank @Size(max = 255) String title,
                        @Size(max = 5000) String description, @Min(1) @Max(5) int difficulty,
                        @Min(5) @Max(500) int base_xp, @NotNull Boolean is_daily,
                        @NotNull @Size(min = 3, max = 3)
                        Map<@Pattern(regexp = "STR|INT|WIL") String, @NotNull @Min(0) @Max(20) Integer> stats) {}

    @PostMapping("/quests")
    public void createQuest(@Valid @RequestBody Quest q) {
        validateParent(null, q);
        Long id = db.queryForObject("""
                insert into mc.quests(branch_id,parent_quest_id,title,description,difficulty,base_xp,is_daily)
                values (?,?,?,?,?,?,?) returning id
                """, Long.class, q.branch_id, q.parent_quest_id, q.title.strip(), q.description,
                q.difficulty, q.base_xp, q.is_daily);
        saveRewards(id, q.stats);
        audit.log("success", "Создан квест #" + id + " — " + q.title);
    }

    @PutMapping("/quests/{id}")
    public void updateQuest(@PathVariable long id, @Valid @RequestBody Quest q) {
        validateParent(id, q);
        requireRow(db.update("""
                update mc.quests set branch_id=?, parent_quest_id=?, title=?, description=?, difficulty=?,
                base_xp=?, is_daily=? where id=? and not archived
                """, q.branch_id, q.parent_quest_id, q.title.strip(), q.description, q.difficulty,
                q.base_xp, q.is_daily, id));
        saveRewards(id, q.stats);
        audit.log("info", "Изменён квест #" + id + " — " + q.title + " (" + q.base_xp + " XP)");
    }

    private void validateParent(Long id, Quest q) {
        // Serialize tree edits so concurrent changes cannot create a cycle.
        db.execute("lock table mc.quests in share row exclusive mode");
        if (q.parent_quest_id == null) return;
        boolean valid = db.queryForObject("""
                with recursive ancestors as (
                    select id, parent_quest_id from mc.quests where id=? and not archived
                    union
                    select q.id, q.parent_quest_id from mc.quests q join ancestors a on a.parent_quest_id=q.id
                )
                select count(*) > 0 and count(*) filter (where id=?)=0 from ancestors
                """, Boolean.class, q.parent_quest_id, id);
        if (!valid) throw new IllegalArgumentException("Недоступный родитель или цикл в дереве квестов");
    }

    private void saveRewards(long id, Map<String, Integer> stats) {
        stats.forEach((code, points) -> {
            if (points == 0) {
                db.update("delete from mc.quest_stats where quest_id=? and stat_code=?", id, code);
            } else {
                db.update("""
                        insert into mc.quest_stats(quest_id,stat_code,stat_name,stat_points_reward) values (?,?,?,?)
                        on conflict (quest_id,stat_code) do update set stat_points_reward=excluded.stat_points_reward
                        """, id, code, STATS.get(code), points);
            }
        });
    }

    @DeleteMapping("/quests/{id}")
    public void deleteQuest(@PathVariable long id) {
        // Preserve completion history and moderation records.
        requireRow(db.update("update mc.quests set archived=true where id=? and not archived", id));
        db.update("update mc.quests set parent_quest_id=null where parent_quest_id=?", id);
        audit.log("danger", "Удалён квест #" + id);
    }

    private static void requireRow(int count) {
        if (count == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Запись не найдена");
    }
}
