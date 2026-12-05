package ru.mycharacter.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mycharacter.dto.AuthRequest;
import ru.mycharacter.dto.AuthTokenResponse;
import ru.mycharacter.dto.RegisterRequest;
import ru.mycharacter.entity.PlayerEntity;
import ru.mycharacter.repository.PlayerRepository;
import ru.mycharacter.security.AuthTokenService;
import ru.mycharacter.security.PasswordHasher;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    /** Имя персонажа по умолчанию: его пока не выбирает фронтенд, но поле NOT NULL. */
    private static final String DEFAULT_CHARACTER_NAME = "Путник";

    private final PlayerRepository playerRepository;
    private final PlayerStatsInitializer playerStatsInitializer;
    private final PasswordHasher passwordHasher;
    private final AuthTokenService authTokenService;

    @Transactional
    public AuthTokenResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        String nickname = request.nickname().trim();

        if (playerRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Аккаунт с такой почтой уже есть");
        }
        if (playerRepository.existsByNicknameIgnoreCase(nickname)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Такой никнейм уже занят");
        }

        PlayerEntity player = new PlayerEntity();
        player.setNickname(nickname);
        player.setEmail(email);
        player.setCharacterName(DEFAULT_CHARACTER_NAME);
        player.setLevel(1);
        player.setTotalXp(0);
        player.setCurrentStreak(0);
        player.setPasswordHash(passwordHasher.hash(request.password()));
        playerRepository.save(player);

        playerStatsInitializer.ensureBaseStats(player.getId());

        return token(player);
    }

    @Transactional
    public AuthTokenResponse login(AuthRequest request) {
        String email = normalizeEmail(request.email());
        PlayerEntity player = playerRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Неверная почта или пароль"));

        // У демо-аккаунтов из миграций хэша нет — для них подходит любой пароль
        // (об этом прямо написано на экране входа). У обычных аккаунтов пароль проверяется.
        if (player.getPasswordHash() != null
                && !passwordHasher.matches(request.password(), player.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Неверная почта или пароль");
        }

        return token(player);
    }

    private AuthTokenResponse token(PlayerEntity player) {
        return new AuthTokenResponse(
                authTokenService.issue(player.getId()),
                player.getId(),
                player.getNickname()
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
