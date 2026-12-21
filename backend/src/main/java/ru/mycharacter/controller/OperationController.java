package ru.mycharacter.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import ru.mycharacter.command.CommandGateway;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class OperationController {
    private final CommandGateway gateway;

    @Operation(summary = "Получить результат своей команды",
            description = "202 — в очереди, 200 — результат действия, при отказе возвращается код ошибки действия.")
    @ApiResponse(responseCode = "202", description = "В очереди")
    @ApiResponse(responseCode = "200", description = "Команда выполнена")
    @GetMapping("/api/v1/operations/{id}")
    public ResponseEntity<?> result(@PathVariable UUID id) {
        return gateway.result(id);
    }
}
