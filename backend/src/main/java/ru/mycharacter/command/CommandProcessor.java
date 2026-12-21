package ru.mycharacter.command;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import ru.mycharacter.dto.CategorySelectionRequest;
import ru.mycharacter.repository.PlayerRepository;
import ru.mycharacter.security.CurrentPlayer;
import ru.mycharacter.service.CategoryService;
import ru.mycharacter.service.CharacterService;
import ru.mycharacter.service.DevResetService;
import ru.mycharacter.service.QuestService;
import ru.mycharacter.service.TaskService;

import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CommandProcessor {
    private final TransactionTemplate transaction;
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final CurrentPlayer current;
    private final PlayerRepository players;
    private final CharacterService profiles;
    private final CategoryService categories;
    private final QuestService quests;
    private final TaskService tasks;
    private final DevResetService demo;
    private final Environment environment;

    public void process(UUID id) {
        try {
            transaction.executeWithoutResult(tx -> {
                // Commit the game changes and response together, before the listener ACK.
                var entries = db.query("""
                        select issuer, subject, payload,
                          created_at < now() - interval '10 minutes' or created_at::date <> current_date as expired
                        from mc.commands where id=? and status is null for update
                        """, (rs, i) -> new Entry(rs.getString(1), rs.getString(2),
                                rs.getString(3), rs.getBoolean(4)), id);
                if (entries.isEmpty()) return;
                var entry = entries.getFirst();
                if (entry.expired()) {
                    fail(id, 408, "Истекло время ожидания команды");
                    return;
                }
                try {
                    var command = json.readValue(entry.payload(), Command.class);
                    finish(id, 200, json.writeValueAsString(execute(entry, command)));
                } catch (TaskService.BlockedAction blocked) {
                    // Commit the incident and the terminal result together, without awarding XP.
                    fail(id, 429, blocked.getReason());
                } catch (JsonProcessingException e) {
                    throw new IllegalStateException(e);
                }
            });
        } catch (ResponseStatusException rejected) {
            fail(id, rejected.getStatusCode().value(), rejected.getReason());
        } catch (DataIntegrityViolationException conflict) {
            fail(id, 409, "Конфликт данных: запись уже существует");
        }
    }

    private record Entry(String issuer, String subject, String payload, boolean expired) {}

    private Object execute(Entry owner, Command command) {
        if (command.playerId() != null) {
            players.lockById(command.playerId());
            current.find(owner.issuer(), owner.subject())
                    .filter(player -> player.getId().equals(command.playerId()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к персонажу"));
        }
        return switch (command.type()) {
            case CREATE -> profiles.getCharacterProfile(current.getOrCreateId(owner.issuer(), owner.subject(), command.characterName()));
            case SELECT -> categories.selectCategories(
                    new CategorySelectionRequest(command.playerId(), command.branches()));
            case TASK -> tasks.completeTask(command.questId(), command.playerId());
            case QUEST -> quests.completeQuest(command.questId(), command.playerId());
            case RESET -> {
                if (!environment.matchesProfiles("demo-tools")) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Демо-сброс отключён");
                }
                yield demo.reset();
            }
        };
    }

    void fail(UUID id, int status, String reason) {
        try {
            finish(id, status, json.writeValueAsString(Map.of("status", status,
                    "message", reason == null ? "Действие отклонено" : reason)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private void finish(UUID id, int status, String result) {
        db.update("""
                update mc.commands set status=?, result=?, finished_at=now()
                where id=? and status is null
                """, status, result, id);
    }
}
