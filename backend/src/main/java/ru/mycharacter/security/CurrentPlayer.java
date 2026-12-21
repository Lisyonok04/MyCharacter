package ru.mycharacter.security;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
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
    private final JdbcTemplate db;
    private final PlayerStatsInitializer stats;

    private Jwt identity() {
        var jwt = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "В токене отсутствует идентификатор аккаунта");
        }
        return jwt;
    }

    private Optional<PlayerEntity> find(Jwt jwt) {
        return players.findByOidcIssuerAndOidcSubject(jwt.getClaimAsString("iss"), jwt.getSubject())
                .map(player -> {
                    if (db.queryForObject("select exists(select 1 from mc.active_sanctions where player_id=? and type <> 'SHADOW')",
                            Boolean.class, player.getId())) {
                        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Игровой профиль заблокирован");
                    }
                    return player;
                });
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
    public Long getOrCreateId() {
        Jwt jwt = identity();
        return find(jwt).map(PlayerEntity::getId).orElseGet(() -> {
            String name = jwt.getClaimAsString("character_name");
            if (name == null || name.isBlank() || name.length() > 64) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некорректное имя персонажа в профиле");
            }
            // При одновременном входе из двух вкладок характеристики создаёт только первая.
            int inserted = players.insertIfAbsent(jwt.getClaimAsString("iss"), jwt.getSubject(), name.strip());
            Long id = find(jwt).orElseThrow().getId();
            if (inserted == 1) {
                stats.ensureBaseStats(id);
            }
            return id;
        });
    }
}
