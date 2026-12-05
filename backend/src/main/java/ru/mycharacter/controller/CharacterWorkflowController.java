package ru.mycharacter.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mycharacter.api.models.CharacterProfileResponse;
import ru.mycharacter.dto.BranchCatalogItemDto;
import ru.mycharacter.dto.QuestItemDto;
import ru.mycharacter.security.AuthTokenService;
import ru.mycharacter.service.CharacterService;
import ru.mycharacter.service.QuestService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/character")
@RequiredArgsConstructor
public class CharacterWorkflowController {

    private final CharacterService characterService;
    private final QuestService questService;
    private final AuthTokenService authTokenService;

    /**
     * Профиль текущего игрока по токену из Authorization: Bearer.
     * Литеральный путь /me выбирается раньше, чем /{id} из сгенерированного CharacterApi.
     */
    @GetMapping("/me")
    public ResponseEntity<CharacterProfileResponse> getMyCharacter(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization
    ) {
        Long playerId = authTokenService.resolvePlayerId(authorization);
        return ResponseEntity.ok(characterService.getCharacterProfile(playerId));
    }

    @GetMapping("/branches")
    public ResponseEntity<List<BranchCatalogItemDto>> getAvailableBranches(
            @RequestParam(name = "playerId", required = false, defaultValue = "1") Long playerId
    ) {
        return ResponseEntity.ok(characterService.getAvailableBranches(playerId));
    }

    @GetMapping("/{id}/quests")
    public ResponseEntity<List<QuestItemDto>> getCharacterQuests(@PathVariable("id") Long id) {
        return ResponseEntity.ok(questService.getQuestsForPlayer(id));
    }
}