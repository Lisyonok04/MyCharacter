package ru.mycharacter.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.mycharacter.entity.PlayerStatEntity;
import ru.mycharacter.repository.PlayerStatRepository;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Базовые характеристики нового игрока. Совпадают с сидом 002-seed-demo-data.sql,
 * чтобы профиль нового аккаунта совпадал с демо по набору статов.
 */
@Service
@RequiredArgsConstructor
public class PlayerStatsInitializer {

    private record BaseStat(String code, String name) {
    }

    private static final List<BaseStat> BASE_STATS = List.of(
            new BaseStat("STR", "Сила и выносливость"),
            new BaseStat("INT", "Интеллект и эрудиция"),
            new BaseStat("WIL", "Сила воли и дисциплина")
    );

    private final PlayerStatRepository playerStatRepository;

    /** Создаёт недостающие базовые характеристики с нулевым прогрессом. */
    public void ensureBaseStats(Long playerId) {
        Set<String> existing = playerStatRepository.findByPlayerId(playerId).stream()
                .map(PlayerStatEntity::getStatCode)
                .collect(Collectors.toSet());

        for (BaseStat stat : BASE_STATS) {
            if (existing.contains(stat.code())) {
                continue;
            }
            PlayerStatEntity entity = new PlayerStatEntity();
            entity.setPlayerId(playerId);
            entity.setStatCode(stat.code());
            entity.setStatName(stat.name());
            entity.setCurrentValue(1);
            entity.setCurrentXp(0);
            playerStatRepository.save(entity);
        }
    }
}
