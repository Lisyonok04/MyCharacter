package ru.mycharacter.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.mycharacter.command.Command;
import ru.mycharacter.command.CommandGateway.Pending;
import ru.mycharacter.command.CommandGateway;

/** Служебный эндпоинт для презентаций: вернуть демо-базу к чистому состоянию. */
@Profile("demo-tools")
@RestController
@RequestMapping("/api/v1/dev")
@RequiredArgsConstructor
public class DevController {
    private final CommandGateway gateway;

    @ResponseStatus(HttpStatus.ACCEPTED)
    @PostMapping("/reset")
    public ResponseEntity<Pending> reset() {
        return gateway.submit(Command.reset());
    }
}
