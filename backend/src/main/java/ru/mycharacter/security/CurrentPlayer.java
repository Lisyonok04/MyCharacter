package ru.mycharacter.security;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mycharacter.entity.PlayerEntity;
import ru.mycharacter.repository.PlayerRepository;
import ru.mycharacter.service.PlayerStatsInitializer;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CurrentPlayer {
    private final PlayerRepository players;
    private final PlayerStatsInitializer stats;

    public Jwt identity() {
        var jwt = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "В токене отсутствует идентификатор аккаунта");
        }
        return jwt;
    }

    private Optional<PlayerEntity> find(Jwt jwt) {
        return players.findByOidcIssuerAndOidcSubject(jwt.getClaimAsString("iss"), jwt.getSubject());
    }

    public Long requireId(Long requested) {
        Long id = find(identity()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "PLAYER_NOT_CREATED")).getId();
        if (requested != null && !id.equals(requested)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет доступа к этому персонажу");
        }
        return id;
    }

    @Transactional
    public Long create(String issuer, String subject, String nickname, String characterName) {
        return players.findByOidcIssuerAndOidcSubject(issuer, subject).map(PlayerEntity::getId).orElseGet(() -> {
            PlayerEntity player = new PlayerEntity();
            player.setOidcIssuer(issuer);
            player.setOidcSubject(subject);
            player.setNickname(nickname.strip());
            player.setCharacterName(characterName.strip());
            player.setLevel(1);
            player.setTotalXp(0);
            player.setCurrentStreak(0);
            players.saveAndFlush(player);
            stats.ensureBaseStats(player.getId());
            return player.getId();
        });
    }
}
