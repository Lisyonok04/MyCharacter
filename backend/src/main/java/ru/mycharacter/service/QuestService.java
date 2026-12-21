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
import ru.mycharacter.entity.QuestCompletionEntity;
import ru.mycharacter.entity.QuestEntity;
import ru.mycharacter.entity.QuestStatEntity;
import ru.mycharacter.helper.BranchMappingHelper;
import ru.mycharacter.repository.PlayerBranchRepository;
import ru.mycharacter.repository.PlayerRepository;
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

    private final TaskService taskService;

    private final PlayerRepository playerRepository;
    private final PlayerBranchRepository playerBranchRepository;
    private final QuestRepository questRepository;
    private final QuestStatRepository questStatRepository;
    private final QuestCompletionRepository questCompletionRepository;

    @Transactional(readOnly = true)
    public List<QuestItemDto> getQuestsForPlayer(Long playerId) {
        if (!playerRepository.existsById(playerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found");
        }

        List<Long> branchIds = playerBranchRepository.findByPlayerIdAndSelectedTrue(playerId)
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

        Map<Long, List<QuestStatEntity>> statsByQuest = questStatRepository
                .findByQuestIdIn(quests.stream().map(QuestEntity::getId).toList())
                .stream().collect(Collectors.groupingBy(QuestStatEntity::getQuestId));

        var completed = questCompletionRepository.completedIds(playerId);
        return quests.stream()
                .filter(q -> TaskService.available(q, completed))
                .map(quest -> {
                    var stats = statsByQuest.getOrDefault(quest.getId(), List.of());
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
                            TaskService.rewardXp(quest, stats),
                            completedTodayIds.contains(quest.getId()),
                            stats.stream().map(qs -> new QuestStatRewardDto(qs.getStatCode(),
                                    qs.getStatName(), qs.getStatPointsReward())).toList()
                    );
                })
                .toList();
    }

    public CompleteQuestResponse completeQuest(Long questId, Long playerId) {
        var result = taskService.completeTask(questId, playerId);
        return new CompleteQuestResponse(questId, result.xpAwarded(), result.level(),
                result.totalXp(), result.nextLevelXp(), result.currentStreak());
    }
}
