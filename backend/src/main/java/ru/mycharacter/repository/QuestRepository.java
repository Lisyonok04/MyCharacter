package ru.mycharacter.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mycharacter.entity.QuestEntity;

import java.util.Collection;
import java.util.List;

public interface QuestRepository extends JpaRepository<QuestEntity, Long> {
    @EntityGraph(attributePaths = {"branch"})
    List<QuestEntity> findByBranchIdInOrderByIdAsc(Collection<Long> branchIds);

    @EntityGraph(attributePaths = {"branch"})
    List<QuestEntity> findAllByOrderByIdAsc();
}
