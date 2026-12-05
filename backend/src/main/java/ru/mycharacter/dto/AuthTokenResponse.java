package ru.mycharacter.dto;

/** Токен для заголовка Authorization: Bearer + данные аккаунта для экрана входа. */
public record AuthTokenResponse(
        String token,
        Long playerId,
        String nickname
) {
}
