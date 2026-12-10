package ru.mycharacter.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mycharacter.dto.SkillTreeResponse;
import ru.mycharacter.security.CurrentPlayer;
import ru.mycharacter.service.SkillService;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SkillController {

    private final CurrentPlayer currentPlayer;
    private final SkillService skillService;

    @GetMapping("/skills")
    public ResponseEntity<SkillTreeResponse> getSkillTree(@RequestParam(required = false) Long playerId) {
        return ResponseEntity.ok(skillService.getSkillTree(currentPlayer.requireId(playerId)));
    }
}
