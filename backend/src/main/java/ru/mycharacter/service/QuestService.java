package ru.mycharacter.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mycharacter.dto.CompleteQuestResponse;
import ru.mycharacter.dto.QuestItemDto;
import ru.mycharacter.dto.QuestStatRewardDto;
import ru.mycharacter.entity.PlayerBranchEntity;
import ru.mycharacter.entity.PlayerEntity;
import ru.mycharacter.entity.PlayerStatEntity;
import ru.mycharacter.entity.QuestCompletionEntity;
import ru.mycharacter.entity.QuestEntity;
import ru.mycharacter.entity.QuestStatEntity;
import ru.mycharacter.helper.BranchMappingHelper;
import ru.mycharacter.helper.CharacterFormulaHelper;
import ru.mycharacter.repository.PlayerBranchRepository;
import ru.mycharacter.repository.PlayerRepository;
import ru.mycharacter.repository.PlayerStatRepository;
import ru.mycharacter.repository.QuestCompletionRepository;
import ru.mycharacter.repository.QuestRepository;
import ru.mycharacter.repository.QuestStatRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuestService {

    private static final Long DEFAULT_PLAYER_ID = 1L;

    private final PlayerRepository playerRepository;
    private final PlayerBranchRepository playerBranchRepository;
    private final PlayerStatRepository playerStatRepository;
    private final QuestRepository questRepository;
    private final QuestStatRepository questStatRepository;
    private final QuestCompletionRepository questCompletionRepository;

    @Transactional(readOnly = true)
    public List<QuestItemDto> getQuestsForPlayer(Long playerId) {
        if (!playerRepository.existsById(playerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found");
        }

        List<Long> branchIds = playerBranchRepository.findByPlayerId(playerId)
                .stream()
                .map(pb -> pb.getBranch().getId())
                .toList();

        List<QuestEntity> quests = branchIds.isEmpty()
                ? questRepository.findAllByOrderByIdAsc()
                : questRepository.findByBranchIdInOrderByIdAsc(branchIds);

        Set<Long> completedTodayIds = questCompletionRepository
                .findByPlayerIdAndCompletionDate(playerId, LocalDate.now())
                .stream()
                .map(QuestCompletionEntity::getQuestId)
                .collect(Collectors.toSet());

        // Prefetch stats for all quests to avoid N+1
        Map<Long, List<QuestStatRewardDto>> questStatsByQuestId = quests.stream()
                .collect(Collectors.toMap(
                        QuestEntity::getId,
                        q -> questStatRepository.findByQuestId(q.getId()).stream()
                                .map(qs -> new QuestStatRewardDto(
                                        qs.getStatCode(),
                                        qs.getStatName(),
                                        qs.getStatPointsReward()
                                ))
                                .toList(),
                        (existing, replacement) -> existing
                ));

        return quests.stream()
                .map(quest -> {
                    String branchCode = quest.getBranch().getCode();
                    return new QuestItemDto(
                            quest.getId(),
                            quest.getBranch().getId(),
                            branchCode,
                            quest.getBranch().getName(),
                            BranchMappingHelper.getIcon(branchCode),
                            quest.getTitle(),
                            quest.getDescription(),
                            quest.getDifficulty(),
                            quest.getBaseXp(),
                            completedTodayIds.contains(quest.getId()),
                            questStatsByQuestId.getOrDefault(quest.getId(), List.of())
                    );
                })
                .toList();
    }

    @Transactional
    public CompleteQuestResponse completeQuest(Long questId, Long playerId) {
        Long resolvedPlayerId = playerId != null ? playerId : DEFAULT_PLAYER_ID;
        PlayerEntity player = playerRepository.findById(resolvedPlayerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found"));

        QuestEntity quest = questRepository.findById(questId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quest not found"));

        LocalDate today = LocalDate.now();
        if (questCompletionRepository.existsByPlayerIdAndQuestIdAndCompletionDate(resolvedPlayerId, questId, today)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Задание уже выполнено сегодня");
        }

        int xpAwarded = quest.getBaseXp();

        QuestCompletionEntity completion = new QuestCompletionEntity();
        completion.setPlayerId(resolvedPlayerId);
        completion.setQuestId(questId);
        completion.setCompletionDate(today);
        completion.setXpAwarded(xpAwarded);
        questCompletionRepository.save(completion);

        int newXp = player.getTotalXp() + xpAwarded;
        int newLevel = player.getLevel();
        while (newXp >= CharacterFormulaHelper.calculateNextLevelXp(newLevel)) {
            newXp -= CharacterFormulaHelper.calculateNextLevelXp(newLevel);
            newLevel++;
        }
        player.setTotalXp(newXp);
        player.setLevel(newLevel);

        LocalDate lastActive = player.getLastActiveDate();
        if (lastActive == null) {
            player.setCurrentStreak(Math.max(1, player.getCurrentStreak()));
        } else if (lastActive.equals(today.minusDays(1))) {
            player.setCurrentStreak(player.getCurrentStreak() + 1);
        } else if (lastActive.isBefore(today.minusDays(1))) {
            player.setCurrentStreak(1);
        }
        player.setLastActiveDate(today);
        playerRepository.save(player);

        PlayerBranchEntity playerBranch = playerBranchRepository
                .findByPlayerIdAndBranchId(resolvedPlayerId, quest.getBranch().getId())
                .orElse(null);
        if (playerBranch != null) {
            int branchXp = playerBranch.getBranchXp() + xpAwarded;
            int branchLevel = playerBranch.getBranchLevel();
            while (branchXp >= CharacterFormulaHelper.calculateNextLevelXp(branchLevel)) {
                branchXp -= CharacterFormulaHelper.calculateNextLevelXp(branchLevel);
                branchLevel++;
            }
            playerBranch.setBranchXp(branchXp);
            playerBranch.setBranchLevel(branchLevel);
            playerBranchRepository.save(playerBranch);
        }

        List<QuestStatEntity> questStats = questStatRepository.findByQuestId(questId);
        for (QuestStatEntity qs : questStats) {
            PlayerStatEntity stat = playerStatRepository
                    .findByPlayerIdAndStatCode(resolvedPlayerId, qs.getStatCode())
                    .orElseGet(() -> {
                        PlayerStatEntity created = new PlayerStatEntity();
                        created.setPlayerId(resolvedPlayerId);
                        created.setStatCode(qs.getStatCode());
                        created.setStatName(qs.getStatName());
                        created.setCurrentValue(1);
                        created.setCurrentXp(0);
                        return created;
                    });
            stat.setCurrentValue(stat.getCurrentValue() + qs.getStatPointsReward());
            int statXpGain = Math.max(1, (int) Math.round(xpAwarded * qs.getXpMultiplier().doubleValue()));
            stat.setCurrentXp(stat.getCurrentXp() + statXpGain);
            playerStatRepository.save(stat);
        }

        return new CompleteQuestResponse(
                questId,
                xpAwarded,
                player.getLevel(),
                player.getTotalXp(),
                CharacterFormulaHelper.calculateNextLevelXp(player.getLevel()),
                player.getCurrentStreak()
        );
    }
}
