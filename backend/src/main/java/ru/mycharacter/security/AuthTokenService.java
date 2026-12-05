package ru.mycharacter.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * Подпись и проверка токенов вида {@code <payload b64url>.<подпись HMAC-SHA256>},
 * где payload = "{playerId}:{unix ms до истечения}".
 * Состояние в памяти не хранится, поэтому токен переживает перезапуск контейнера,
 * а подделать его можно только зная AUTH_TOKEN_SECRET.
 */
@Service
public class AuthTokenService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final byte[] secret;
    private final long ttlMillis;

    public AuthTokenService(
            @Value("${auth.token-secret}") String tokenSecret,
            @Value("${auth.token-ttl-minutes:10080}") long ttlMinutes
    ) {
        if (tokenSecret == null || tokenSecret.isBlank()) {
            throw new IllegalStateException("auth.token-secret не задан (см. AUTH_TOKEN_SECRET в .env)");
        }
        this.secret = tokenSecret.getBytes(StandardCharsets.UTF_8);
        this.ttlMillis = Math.max(ttlMinutes, 1) * 60_000L;
    }

    public String issue(Long playerId) {
        String payload = playerId + ":" + (System.currentTimeMillis() + ttlMillis);
        byte[] payloadBytes = payload.getBytes(StandardCharsets.UTF_8);
        return URL_ENCODER.encodeToString(payloadBytes) + "." + URL_ENCODER.encodeToString(sign(payload));
    }

    /**
     * Достаёт playerId из заголовка {@code Authorization: Bearer <token>}.
     * 401 — если токена нет, он повреждён, подписан другим ключом или просрочен.
     */
    public Long resolvePlayerId(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            throw unauthorized("Нужен заголовок Authorization: Bearer <token>");
        }
        String token = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        int dot = token.lastIndexOf('.');
        if (dot <= 0 || dot == token.length() - 1) {
            throw unauthorized("Токен не распознан");
        }

        String payload;
        byte[] providedSignature;
        try {
            payload = new String(URL_DECODER.decode(token.substring(0, dot)), StandardCharsets.UTF_8);
            providedSignature = URL_DECODER.decode(token.substring(dot + 1));
        } catch (IllegalArgumentException ex) {
            throw unauthorized("Токен не распознан");
        }

        if (!MessageDigest.isEqual(sign(payload), providedSignature)) {
            throw unauthorized("Токен недействителен");
        }

        int separator = payload.indexOf(':');
        if (separator <= 0) {
            throw unauthorized("Токен не распознан");
        }
        try {
            Long playerId = Long.valueOf(payload.substring(0, separator));
            long expiresAt = Long.parseLong(payload.substring(separator + 1));
            if (expiresAt < System.currentTimeMillis()) {
                throw unauthorized("Срок действия токена истёк, войдите заново");
            }
            return playerId;
        } catch (NumberFormatException ex) {
            throw unauthorized("Токен не распознан");
        }
    }

    private byte[] sign(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("Не удалось подписать токен", ex);
        }
    }

    private ResponseStatusException unauthorized(String reason) {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, reason);
    }
}
