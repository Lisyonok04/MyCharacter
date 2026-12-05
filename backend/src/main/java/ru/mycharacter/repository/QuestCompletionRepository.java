package ru.mycharacter.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mycharacter.entity.QuestCompletionEntity;

import java.time.LocalDate;
import java.util.List;

public interface QuestCompletionRepository extends JpaRepository<QuestCompletionEntity, Long> {

    List<QuestCompletionEntity> findByPlayerIdAndCompletionDate(Long playerId, LocalDate completionDate);

    boolean existsByPlayerIdAndQuestIdAndCompletionDate(Long playerId, Long questId, LocalDate completionDate);
}