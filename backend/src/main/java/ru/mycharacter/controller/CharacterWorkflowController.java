package ru.mycharacter.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mycharacter.api.models.CharacterProfileResponse;
import ru.mycharacter.dto.BranchCatalogItemDto;
import ru.mycharacter.dto.QuestItemDto;
import ru.mycharacter.security.CurrentPlayer;
import ru.mycharacter.service.CharacterService;
import ru.mycharacter.service.QuestService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/character")
@RequiredArgsConstructor
public class CharacterWorkflowController {

    private final CurrentPlayer currentPlayer;
    private final CharacterService characterService;
    private final QuestService questService;

    @GetMapping("/me")
    public ResponseEntity<CharacterProfileResponse> getMyCharacter() {
        return ResponseEntity.ok(characterService.getCharacterProfile(currentPlayer.requireId(null)));
    }

    public record NewPlayer(@NotBlank @Size(max = 64) String nickname,
                            @NotBlank @Size(max = 64) String characterName) {}

    @PostMapping("/me")
    public ResponseEntity<CharacterProfileResponse> createPlayer(@Valid @RequestBody NewPlayer request) {
        Long id = currentPlayer.create(request.nickname(), request.characterName());
        return ResponseEntity.ok(characterService.getCharacterProfile(id));
    }

    @GetMapping("/branches")
    public ResponseEntity<List<BranchCatalogItemDto>> getAvailableBranches(
            @RequestParam(name = "playerId", required = false) Long playerId
    ) {
        return ResponseEntity.ok(characterService.getAvailableBranches(currentPlayer.requireId(playerId)));
    }

    @GetMapping("/{id}/quests")
    public ResponseEntity<List<QuestItemDto>> getCharacterQuests(@PathVariable("id") Long id) {
        return ResponseEntity.ok(questService.getQuestsForPlayer(currentPlayer.requireId(id)));
    }
}
