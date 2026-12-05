package ru.mycharacter.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mycharacter.dto.DevResetResponse;
import ru.mycharacter.repository.PlayerBranchRepository;
import ru.mycharacter.repository.PlayerRepository;
import ru.mycharacter.repository.PlayerStatRepository;
import ru.mycharacter.repository.QuestCompletionRepository;

/**
 * Сброс демо-состояния для презентаций: удаляет закрытые квесты и выбранные ветки,
 * обнуляет уровни/XP/стрики и откатывает характеристики к стартовым.
 * Сами аккаунты, их пароли и справочники (ветки, квесты) не трогаются.
 */
@Service
@RequiredArgsConstructor
public class DevResetService {

    private final QuestCompletionRepository questCompletionRepository;
    private final PlayerBranchRepository playerBranchRepository;
    private final PlayerRepository playerRepository;
    private final PlayerStatRepository playerStatRepository;
    private final PlayerStatsInitializer playerStatsInitializer;

    @Transactional
    public DevResetResponse reset() {
        long questCompletionsDeleted = questCompletionRepository.count();
        long playerBranchesDeleted = playerBranchRepository.count();

        questCompletionRepository.deleteAllInBatch();
        playerBranchRepository.deleteAllInBatch();

        int playersReset = playerRepository.resetAllProgress();
        playerStatRepository.resetAllProgress();

        // Если у аккаунта когда-то не было части статов — после сброса они должны быть.
        playerRepository.findAll()
                .forEach(player -> playerStatsInitializer.ensureBaseStats(player.getId()));

        return new DevResetResponse(playersReset, questCompletionsDeleted, playerBranchesDeleted);
    }
}
