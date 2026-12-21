package ru.mycharacter.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.mycharacter.command.Command;
import ru.mycharacter.command.CommandGateway.Pending;
import ru.mycharacter.command.CommandGateway;
import ru.mycharacter.dto.CompleteQuestRequest;
import ru.mycharacter.security.CurrentPlayer;

@RestController
@RequestMapping("/api/v1/quests")
@RequiredArgsConstructor
public class QuestController {
    private final CommandGateway gateway;
    private final CurrentPlayer currentPlayer;

    @ResponseStatus(HttpStatus.ACCEPTED)
    @PostMapping("/{questId}/complete")
    public ResponseEntity<Pending> completeQuest(
            @PathVariable("questId") Long questId,
            @RequestParam(name = "playerId", required = false) Long playerIdParam,
            @RequestBody(required = false) CompleteQuestRequest request
    ) {
        Long playerId = currentPlayer.requireId(playerIdParam);
        if (request != null && request.playerId() != null && !playerId.equals(request.playerId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Нет доступа к этому персонажу");
        }
        return gateway.submit(Command.complete(Command.Type.QUEST, playerId, questId));
    }
}
