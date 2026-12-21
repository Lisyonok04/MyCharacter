package ru.mycharacter.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.mycharacter.command.Command;
import ru.mycharacter.command.CommandGateway.Pending;
import ru.mycharacter.command.CommandGateway;
import ru.mycharacter.dto.CategoryListResponse;
import ru.mycharacter.dto.CategorySelectionRequest;
import ru.mycharacter.security.CurrentPlayer;
import ru.mycharacter.service.CategoryService;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CategoryController {
    private final CommandGateway gateway;
    private final CurrentPlayer currentPlayer;
    private final CategoryService categoryService;

    @GetMapping("/categories")
    public ResponseEntity<CategoryListResponse> getAvailableCategories(
            @RequestParam(required = false) Long playerId
    ) {
        return ResponseEntity.ok(categoryService.getAvailableCategories(currentPlayer.requireId(playerId)));
    }

    @ResponseStatus(HttpStatus.ACCEPTED)
    @PostMapping("/character/categories")
    public ResponseEntity<Pending> selectCategories(
            @Valid @RequestBody CategorySelectionRequest request
    ) {
        return gateway.submit(Command.select(currentPlayer.requireId(request.playerId()), request.branchIds()));
    }
}
