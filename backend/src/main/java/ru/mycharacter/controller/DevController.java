package ru.mycharacter.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mycharacter.dto.DevResetResponse;
import ru.mycharacter.service.DevResetService;

/** Служебный эндпоинт для презентаций: вернуть демо-базу к чистому состоянию. */
@Profile("demo-tools")
@RestController
@RequestMapping("/api/v1/dev")
@RequiredArgsConstructor
public class DevController {

    private final DevResetService devResetService;

    @PostMapping("/reset")
    public ResponseEntity<DevResetResponse> reset() {
        return ResponseEntity.ok(devResetService.reset());
    }
}
