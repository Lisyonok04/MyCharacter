package ru.mycharacter.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.mycharacter.entity.QuestCompletionEntity;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public interface QuestCompletionRepository extends JpaRepository<QuestCompletionEntity, Long> {

    List<QuestCompletionEntity> findByPlayerIdAndCompletionDate(Long playerId, LocalDate completionDate);

    @Query("select distinct c.questId from QuestCompletionEntity c where c.playerId = :playerId")
    Set<Long> completedIds(Long playerId);

    boolean existsByPlayerIdAndQuestIdAndCompletionDate(Long playerId, Long questId, LocalDate completionDate);
}